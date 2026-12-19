package io.mnemo.app.ui.importq

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.llm.ParsedQuestion
import io.mnemo.app.data.llm.QuestionImporter
import io.mnemo.app.ocr.OcrEngine
import io.mnemo.app.util.importer.DocumentImporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ImportUiState(
    val text: String = "",
    val busy: Boolean = false,
    val chunkDone: Int = 0,
    val chunkTotal: Int = 0,
    val error: String? = null,
    val items: List<ParsedQuestion> = emptyList(),
    val imported: Boolean = false,
    val summary: String? = null,
)

class QuestionImportViewModel(private val container: AppContainer) : ViewModel() {

    private val importer = QuestionImporter(container)
    private val ocr = OcrEngine()

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    fun setText(v: String) {
        _state.value = _state.value.copy(text = v)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    /** docx / pdf / md / txt 直接读文本，之后走同一套解析。 */
    fun loadFile(context: Context, uri: Uri, name: String?, mime: String?) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            val r = DocumentImporter.import(context, uri, name, mime, ocr)
            _state.value = r.fold(
                onSuccess = { t ->
                    val merged = if (_state.value.text.isBlank()) t else _state.value.text.trimEnd() + "\n\n" + t
                    _state.value.copy(text = merged, busy = false)
                },
                onFailure = { _state.value.copy(busy = false, error = it.message ?: "读取失败") },
            )
        }
    }

    fun parse() {
        val s = _state.value
        if (s.busy || s.text.isBlank()) return
        _state.value = s.copy(busy = true, error = null, items = emptyList(), summary = null)
        viewModelScope.launch {
            val r = importer.parse(s.text) { done, total ->
                _state.value = _state.value.copy(chunkDone = done, chunkTotal = total)
            }
            r.onSuccess { list ->
                if (list.isNotEmpty()) importer.resolveTargets(list)
            }
            _state.value = r.fold(
                onSuccess = { list ->
                    _state.value.copy(busy = false, items = list)
                },
                onFailure = { _state.value.copy(busy = false, error = it.message ?: "解析失败") },
            )
        }
    }

    /** 一键把本次解析出的所有题目的知识点标签设成同一个（覆盖）。 */
    fun setAllTags(tag: String) {
        val t = tag.trim()
        if (t.isEmpty()) return
        _state.value.items.forEach { it.knowledgeTags = listOf(t) }
        _state.value = _state.value.copy(items = _state.value.items.toList())
    }

    fun remove(index: Int) {
        val list = _state.value.items.toMutableList()
        if (index in list.indices) list.removeAt(index)
        _state.value = _state.value.copy(items = list)
    }

    fun commit(onDone: () -> Unit) {
        val s = _state.value
        if (s.busy || s.items.isEmpty()) return
        _state.value = s.copy(busy = true)
        viewModelScope.launch {
            val r = runCatching { importer.commit(s.items) }
            _state.value = r.fold(
                onSuccess = { rep ->
                    _state.value.copy(
                        busy = false,
                        items = emptyList(),
                        text = "",
                        imported = true,
                        summary = "新增 ${rep.quizzesAdded} 道题：挂到已有知识点 ${rep.reuse} 道，新建知识点 ${rep.notesCreated} 个",
                    )
                },
                onFailure = { _state.value.copy(busy = false, error = it.message ?: "写入失败") },
            )
            if (r.isSuccess) onDone()
        }
    }

    override fun onCleared() {
        ocr.close()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(QuestionImportViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return QuestionImportViewModel(container) as T
        }
    }
}
