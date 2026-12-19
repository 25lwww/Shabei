package io.mnemo.app.ui.notes

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.NoteSource
import io.mnemo.app.data.entity.Note
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.mnemo.app.ocr.OcrEngine
import io.mnemo.app.util.ImageCompress
import io.mnemo.app.util.importer.DocumentImporter
import io.mnemo.app.worker.QuizWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class EditorUiState(
    val loaded: Boolean = false,
    val noteId: Long = 0,
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val tagDraft: String = "",
    val imageUri: String? = null,
    val ocrBusy: Boolean = false,
    val message: String? = null,
    val saved: Boolean = false,
    val canSave: Boolean = false,
)

class NoteEditorViewModel(
    private val app: Application,
    private val container: AppContainer,
    private val noteId: Long,
) : ViewModel() {

    private val ocr = OcrEngine()

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = if (noteId > 0) container.noteDao.getById(noteId) else null
            _state.value = EditorUiState(
                loaded = true,
                noteId = existing?.id ?: 0,
                title = existing?.title.orEmpty(),
                body = existing?.body.orEmpty(),
                tags = existing?.tags.orEmpty(),
                imageUri = existing?.imageUri,
                canSave = existing != null || false,
            )
        }
    }

    fun setTitle(v: String) = update { it.copy(title = v) }

    fun setBody(v: String) = update { it.copy(body = v) }

    fun setTagDraft(v: String) = update { it.copy(tagDraft = v) }

    /** 逗号、顿号、空格、井号都当分隔符。 */
    fun commitTags() {
        val s = _state.value
        val add = s.tagDraft.split(',', '，', '、', ' ', '#', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (add.isEmpty()) return update { it.copy(tagDraft = "") }
        update { it.copy(tags = (it.tags + add).distinct(), tagDraft = "") }
    }

    fun removeTag(t: String) = update { it.copy(tags = it.tags - t) }

    fun consumeMessage() = update { it.copy(message = null) }

    fun save() {
        val s = _state.value
        if (s.body.isBlank()) {
            update { it.copy(message = "正文不能是空的") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (s.noteId > 0) {
                val old = container.noteDao.getById(s.noteId) ?: return@launch
                container.noteDao.update(
                    old.copy(
                        title = s.title.trim(),
                        body = s.body,
                        tags = s.tags,
                        imageUri = s.imageUri,
                        source = if (s.imageUri != null) NoteSource.OCR else old.source,
                        updatedAt = now,
                    ),
                )
                // 正文变过，旧题可能带着错答案：重排一次出题任务，成功后旧题整批禁用
                if (old.body != s.body) enqueueQuiz(s.noteId)
            } else {
                val newId = container.noteDao.insert(
                    Note(
                        title = s.title.trim(),
                        body = s.body,
                        tags = s.tags,
                        imageUri = s.imageUri,
                        source = if (s.imageUri != null) NoteSource.OCR else NoteSource.MANUAL,
                    ),
                )
                enqueueQuiz(newId)
            }
            withContext(Dispatchers.Main) { update { it.copy(saved = true) } }
        }
    }

    /**
     * 识别选中的图，把文字**追加**到正文末尾（不覆盖已有草稿）。
     * 识别结果先进草稿让人改，不直接入库。
     */
    fun runOcr(context: Context, uri: Uri) {
        if (_state.value.ocrBusy) return
        update { it.copy(ocrBusy = true, imageUri = uri.toString()) }
        viewModelScope.launch {
            // 先压到长边 1600 并摆正 EXIF，再送识别：原图动辄几 MB，识别收益为零
            val target = ImageCompress.shrink(context, uri)?.first ?: uri
            val result = ocr.recognize(context, target)
            update { s ->
                result.fold(
                    onSuccess = { text -> s.copy(body = merge(s.body, text), ocrBusy = false, message = "识别完成，先改错字再保存") },
                    onFailure = { e -> s.copy(ocrBusy = false, message = e.message ?: "识别失败") },
                )
            }
        }
    }

    /**
     * 导入 docx / pdf / md / txt。docx 里的 Word 公式按 OMML 结构转成 $…$，
     * 这是图片 OCR 拿不到的那种精度。结果同样只进草稿。
     */
    fun importDocument(context: Context, uri: Uri, name: String?, mime: String?) {
        if (_state.value.ocrBusy) return
        update { it.copy(ocrBusy = true, message = "读取文件中…") }
        viewModelScope.launch {
            val result = DocumentImporter.import(context, uri, name, mime, ocr)
            update { s ->
                result.fold(
                    onSuccess = { text ->
                        s.copy(
                            body = merge(s.body, text),
                            ocrBusy = false,
                            message = "已导入，检查公式有没有转对再保存",
                        )
                    },
                    onFailure = { e -> s.copy(ocrBusy = false, message = e.message ?: "导入失败") },
                )
            }
        }
    }

    private fun merge(existing: String, incoming: String): String =
        if (existing.isBlank()) incoming else existing.trimEnd() + "\n\n" + incoming

    /** append 模式：保存只**追加**新题，已改好的旧题不会被覆盖。 */
    private fun enqueueQuiz(noteId: Long) {
        val request = OneTimeWorkRequestBuilder<QuizWorker>()
            .setInputData(
                workDataOf(QuizWorker.KEY_NOTE_ID to noteId, QuizWorker.KEY_APPEND to true),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork(
            QuizWorker.uniqueName(noteId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun update(f: (EditorUiState) -> EditorUiState) {
        val next = f(_state.value)
        _state.value = next.copy(canSave = next.body.isNotBlank())
    }

    override fun onCleared() {
        ocr.close()
        super.onCleared()
    }

    class Factory(
        private val app: Application,
        private val container: AppContainer,
        private val noteId: Long,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(NoteEditorViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return NoteEditorViewModel(app, container, noteId) as T
        }
    }
}
