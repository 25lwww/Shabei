package io.mnemo.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.repo.DeletedNote
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.mnemo.app.data.repo.NoteDeleter
import io.mnemo.app.worker.QuizWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val allTags: List<String> = emptyList(),
    val activeTag: String? = null,
    val query: String = "",
    val sortMode: Int = 0,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(private val container: AppContainer) : ViewModel() {

    companion object {
        /** 隐性筛选值：内部常量，不会与用户真实标签撞名。 */
        const val STAR_TAG = "\u0000star"
        const val UNTAGGED = "\u0000untagged"
    }

    private val tag = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(0)

    init {
        viewModelScope.launch { sort.value = container.settingsStore.settings.first().noteSort }
    }

    fun setSort(v: Int) = viewModelScope.launch {
        sort.value = v
        container.settingsStore.setNoteSort(v)
    }

    private val allNotes = container.noteDao.observeActive()

    val state: StateFlow<NotesUiState> = combine(allNotes, tag, query, sort) { notes, t, q, order ->
        val filtered = notes
            .filter { n ->
                when (t) {
                    null -> true
                    STAR_TAG -> n.marked
                    UNTAGGED -> n.tags.isEmpty()
                    else -> n.tags.contains(t)
                }
            }
            .filter { n ->
                q.isBlank() ||
                    n.title.contains(q, true) ||
                    n.body.contains(q, true) ||
                    n.tags.any { it.contains(q, true) }
            }
            .let { list ->
                when (order) {
                    1 -> list.sortedBy { it.createdAt }
                    2 -> list.sortedBy { (it.title.ifBlank { it.body.take(12) }).lowercase() }
                    else -> list.sortedByDescending { it.createdAt }
                }
            }
        NotesUiState(
            notes = filtered,
            allTags = notes.flatMap { it.tags }.distinct().sorted(),
            activeTag = t,
            query = q,
            sortMode = order,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun setTag(t: String?) { tag.value = t }

    fun setQuery(q: String) { query.value = q }

    private val deleter = NoteDeleter(container)

    val markedCount = container.noteDao.observeMarkedCount()

    fun markedCountFlow() = container.noteDao.observeMarkedCount()

    /** 删掉并留快照，界面负责弹「撤销」。 */
    fun deleteWithUndo(note: Note, onDeleted: (DeletedNote) -> Unit) = viewModelScope.launch {
        deleter.captureAndDelete(note.id)?.let(onDeleted)
    }

    fun restore(snapshot: DeletedNote) = viewModelScope.launch { deleter.restore(snapshot) }

    fun setMarked(note: Note, marked: Boolean) = viewModelScope.launch {
        container.noteDao.setMarked(note.id, marked)
    }

    /** 把一个标签批量改成另一个；只动含该标签的知识点。 */
    fun renameTag(from: String, to: String, onDone: (Int) -> Unit) = viewModelScope.launch {
        val target = to.trim()
        if (target.isEmpty() || target == from) return@launch
        var changed = 0
        container.noteDao.allOnce().forEach { n ->
            if (from in n.tags) {
                val next = n.tags.map { if (it == from) target else it }.distinct()
                container.noteDao.update(n.copy(tags = next, updatedAt = System.currentTimeMillis()))
                changed++
            }
        }
        onDone(changed)
    }

    /** 批量追加出题：只更新标记过的，或全部。append 模式不覆盖旧题。 */
    fun refreshQuizzes(all: Boolean, onDone: (Int) -> Unit) = viewModelScope.launch {
        val ids = if (all) container.noteDao.allOnce().filter { !it.archived }.map { it.id }
        else container.noteDao.markedIds()
        ids.forEach { id ->
            val req = OneTimeWorkRequestBuilder<QuizWorker>()
                .setInputData(workDataOf(QuizWorker.KEY_NOTE_ID to id, QuizWorker.KEY_APPEND to true))
                .build()
            WorkManager.getInstance(container.context).enqueueUniqueWork(
                QuizWorker.uniqueName(id),
                ExistingWorkPolicy.REPLACE,
                req,
            )
        }
        onDone(ids.size)
    }

    class Factory(private val c: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = NotesViewModel(c) as T
    }
}
