package io.mnemo.app.ui.split

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.NoteSource
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.llm.LlmClient
import io.mnemo.app.data.llm.NoteSplitter
import io.mnemo.app.data.llm.SplitNote
import io.mnemo.app.data.llm.SplitQuestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SplitUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val items: List<SplitNote> = emptyList(),
    val importing: Boolean = false,
    val imported: Int = 0,
    val chunkDone: Int = 0,
    val chunkTotal: Int = 0,
) {
    val totalQuestions: Int get() = items.sumOf { it.questions.size }
}

class SplitPreviewViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SplitUiState())
    val state: StateFlow<SplitUiState> = _state.asStateFlow()

    init { run() }

    fun run() {
        _state.value = SplitUiState(loading = true)
        viewModelScope.launch {
            val config = container.apiConfigStore.load()
            if (!config.ready) {
                _state.value = SplitUiState(loading = false, error = "还没配 API（设置 → 模型）")
                return@launch
            }
            val mix = container.settingsStore.settings.first()
            val mixText = listOfNotNull(
                if (mix.quizFill > 0) "填空 ${mix.quizFill} 道" else null,
                if (mix.quizMcq > 0) "四选一 ${mix.quizMcq} 道" else null,
                if (mix.quizBool > 0) "判断 ${mix.quizBool} 道" else null,
            ).joinToString("、")
            val result = NoteSplitter(container.llmClient(config))
                .split(SplitBus.text, SplitBus.hintTags, mixText) { done, total ->
                _state.value = _state.value.copy(chunkDone = done, chunkTotal = total)
            }
            _state.value = result.fold(
                onSuccess = { SplitUiState(loading = false, items = it) },
                onFailure = { SplitUiState(loading = false, error = it.message ?: "拆分失败") },
            )
        }
    }

    fun setTitle(index: Int, v: String) = mutate(index) { it.copy(title = v) }

    fun setBody(index: Int, v: String) = mutate(index) { it.copy(body = v) }

    fun removeTag(index: Int, tag: String) = mutate(index) { it.copy(tags = it.tags - tag) }

    fun addTag(index: Int, tag: String) {
        val t = tag.trim()
        if (t.isEmpty()) return
        mutate(index) { it.copy(tags = (it.tags + t).distinct()) }
    }

    /** 一键把所有条目的标签设成同一个（覆盖，不合并）。 */
    fun setAllTags(tag: String) {
        val t = tag.trim()
        if (t.isEmpty()) return
        _state.value = _state.value.copy(items = _state.value.items.map { it.copy(tags = listOf(t)) })
    }

    fun removeNote(index: Int) {
        val list = _state.value.items.toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)
        _state.value = _state.value.copy(items = list)
    }

    fun setQuestionStem(index: Int, qIndex: Int, v: String) =
        mutateQuestion(index, qIndex) { it.copy(stem = v) }

    fun setQuestionAnswer(index: Int, qIndex: Int, v: String) =
        mutateQuestion(index, qIndex) { it.copy(answerText = v) }

    fun setQuestionExplanation(index: Int, qIndex: Int, v: String) =
        mutateQuestion(index, qIndex) { it.copy(explanation = v) }

    fun setQuestionAnswerIndex(index: Int, qIndex: Int, option: Int) =
        mutateQuestion(index, qIndex) { it.copy(answerIndex = option) }

    fun setOption(index: Int, qIndex: Int, optIndex: Int, v: String) =
        mutateQuestion(index, qIndex) { q ->
            val opts = q.options.toMutableList()
            if (optIndex !in opts.indices) return@mutateQuestion q
            opts[optIndex] = v
            q.copy(options = opts)
        }

    fun addOption(index: Int, qIndex: Int) =
        mutateQuestion(index, qIndex) { it.copy(options = it.options + "新选项") }

    fun removeOption(index: Int, qIndex: Int, optIndex: Int) =
        mutateQuestion(index, qIndex) { q ->
            val opts = q.options.toMutableList()
            if (optIndex !in opts.indices || opts.size <= 2) return@mutateQuestion q
            opts.removeAt(optIndex)
            val newAnswer = when {
                optIndex == q.answerIndex -> 0
                optIndex < q.answerIndex -> q.answerIndex - 1
                else -> q.answerIndex
            }
            q.copy(options = opts, answerIndex = newAnswer.coerceIn(0, opts.lastIndex))
        }

    fun addQuestion(index: Int, type: QuizType) = mutate(index) { note ->
        val q = when (type) {
            QuizType.FILL -> SplitQuestion(QuizType.FILL, "____", answerText = "")
            QuizType.MCQ -> SplitQuestion(QuizType.MCQ, "", options = listOf("A", "B", "C"), answerIndex = 0)
            QuizType.BOOL -> SplitQuestion(QuizType.BOOL, "", answerText = "true")
        }
        note.copy(questions = note.questions + q)
    }

    private fun mutateQuestion(index: Int, qIndex: Int, f: (SplitQuestion) -> SplitQuestion) =
        mutate(index) { note ->
            val qs = note.questions.toMutableList()
            val q = qs.getOrNull(qIndex) ?: return@mutate note
            qs[qIndex] = f(q)
            note.copy(questions = qs)
        }

    fun removeQuestion(index: Int, qIndex: Int) = mutate(index) { note ->
        val qs = note.questions.toMutableList()
        if (qIndex in qs.indices) qs.removeAt(qIndex)
        note.copy(questions = qs)
    }

    /** 逐条落库：正文为空的跳过，已有题的连着题一起写。 */
    fun importAll(onDone: () -> Unit) {
        if (_state.value.importing) return
        val items = _state.value.items.filter { it.body.isNotBlank() }
        if (items.isEmpty()) return
        _state.value = _state.value.copy(importing = true)
        viewModelScope.launch {
            var count = 0
            items.forEach { item ->
                val noteId = container.noteDao.insert(
                    Note(
                        title = item.title.trim(),
                        body = item.body.trim(),
                        tags = item.tags,
                        source = NoteSource.IMPORT,
                    ),
                )
                if (item.questions.isNotEmpty()) {
                    container.quizDao.insertAll(item.questions.map { it.toQuiz(noteId) })
                }
                count++
            }
            // 原笔记如果是整份材料，拆完就没用了，归档掉免得列表里重复
            val source = SplitBus.sourceNoteId
            if (source > 0L) {
                container.noteDao.setArchived(source, true, System.currentTimeMillis())
            }
            _state.value = _state.value.copy(importing = false, imported = count)
            onDone()
        }
    }

    private fun mutate(index: Int, f: (SplitNote) -> SplitNote) {
        val list = _state.value.items.toMutableList()
        val item = list.getOrNull(index) ?: return
        list[index] = f(item)
        _state.value = _state.value.copy(items = list)
    }

    private fun SplitQuestion.toQuiz(noteId: Long) = Quiz(
        noteId = noteId,
        type = type,
        stem = stem,
        options = options,
        answerIndex = answerIndex,
        answerText = answerText,
        explanation = explanation,
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(SplitPreviewViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return SplitPreviewViewModel(container) as T
        }
    }
}
