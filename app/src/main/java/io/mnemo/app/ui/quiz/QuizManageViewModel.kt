package io.mnemo.app.ui.quiz

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.llm.LlmClient
import io.mnemo.app.util.Latex
import io.mnemo.app.worker.QuizWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 某条知识点的题库管理：改动即时落库，「重新生成」走 Worker 并把旧题整批禁用。 */
class QuizManageViewModel(
    private val app: Application,
    private val container: AppContainer,
    private val noteId: Long,
) : ViewModel() {

    val quizzes: StateFlow<List<Quiz>> = container.quizDao.observeActiveFor(noteId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(3_000), emptyList())

    fun update(quiz: Quiz) = viewModelScope.launch { container.quizDao.update(quiz) }

    fun delete(quiz: Quiz) = viewModelScope.launch { container.quizDao.delete(quiz) }

    fun add(type: QuizType) = viewModelScope.launch {
        val blank = when (type) {
            QuizType.FILL -> Quiz(noteId = noteId, type = type, stem = "____", answerText = "")
            QuizType.MCQ -> Quiz(noteId = noteId, type = type, stem = "____", options = listOf("A", "B", "C"), answerIndex = 0)
            QuizType.BOOL -> Quiz(noteId = noteId, type = type, stem = "____", answerText = "true")
        }
        container.quizDao.insertAll(listOf(blank))
    }

    enum class Regen { IDLE, RUNNING, DONE, FAILED }

    private val _regen = MutableStateFlow(Regen.IDLE)
    val regen: StateFlow<Regen> = _regen.asStateFlow()

    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()
    private val _genError = MutableStateFlow<String?>(null)
    val genError: StateFlow<String?> = _genError.asStateFlow()

    /**
     * 按指定题型 + 用户提示词让模型补一道题。答案仍是纯文本（用户要照着敲）。
     * 提示词只做「补充要求」，题型与正文由这里给定，用户不用重复描述。
     */
    fun generateOne(type: QuizType, extraPrompt: String) = viewModelScope.launch {
        if (_generating.value) return@launch
        _generating.value = true
        _genError.value = null
        runCatching {
            val cfg = container.apiConfigStore.load()
            require(cfg.ready) { "还没配 API" }
            val note = container.noteDao.getById(noteId) ?: error("知识点不存在")
            val typeName = when (type) {
                QuizType.FILL -> "FILL（题干用 ___ 表示空位，answer 给纯文本）"
                QuizType.MCQ -> "MCQ（四选一，options 四个，answerIndex 指向正确项）"
                QuizType.BOOL -> "BOOL（判断题，answer 为 true 或 false）"
            }
            val system = """
只输出 JSON，不要围栏和解释。
题干里的公式必须用 ${'$'}…${'$'} 包住并写规范 LaTeX：
lim(x→0) → \lim_{x\to 0}；a/b → \frac{a}{b}；x^2 → x^{2}；√x → \sqrt{x}；sin x → \sin x。
向量写 \vec{B}，单位向量写 \hat{n}，不要写 B^{{→}} / n^{{^}}。
生成的 answer 用纯文本（不要 ${'$'}、不要反斜杠）。写完自查题干是否有成对的 ${'$'}。
            """.trimIndent()
            val user = buildString {
                append("知识点正文：\n---\n")
                append(note.body.take(2500))
                append("\n---\n\n题型：")
                append(typeName)
                append("\n")
                if (extraPrompt.isNotBlank()) {
                    append("额外要求：")
                    append(extraPrompt)
                    append("\n")
                }
                append("\n输出单个对象：{\"type\":\"")
                append(type.name)
                append("\",\"stem\":\"…\",")
                when (type) {
                    QuizType.MCQ -> append("\"options\":[\"A\",\"B\",\"C\",\"D\"],\"answerIndex\":0,")
                    QuizType.BOOL -> append("\"answer\":true,")
                    QuizType.FILL -> append("\"answer\":\"…\",")
                }
                append("\"explanation\":\"…\"}")
            }
            val raw = container.llmClient(cfg).complete(system, user, maxTokens = 600).getOrThrow()
            val obj = JSONObject(LlmClient.extractJson(raw))
            val stem = obj.optString("stem").trim()
            require(stem.isNotEmpty()) { "没解析出题干" }
            val quiz = when (type) {
                QuizType.MCQ -> {
                    val arr = obj.optJSONArray("options") ?: error("没有选项")
                    val opts = (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
                    require(opts.size >= 2) { "选项不足" }
                    val idx = obj.optInt("answerIndex", 0).coerceIn(0, opts.lastIndex)
                    Quiz(noteId = noteId, type = type, stem = stem, options = opts, answerIndex = idx,
                        explanation = obj.optString("explanation"))
                }
                QuizType.BOOL -> Quiz(noteId = noteId, type = type, stem = stem,
                    answerText = if (obj.optBoolean("answer")) "true" else "false",
                    explanation = obj.optString("explanation"))
                QuizType.FILL -> Quiz(noteId = noteId, type = type, stem = stem,
                    answerText = Latex.toPlain(obj.optString("answer").trim()),
                    explanation = obj.optString("explanation"))
            }
            container.quizDao.insertAll(listOf(quiz))
        }.onFailure { _genError.value = it.message ?: "生成失败" }
        _generating.value = false
    }

    fun clearGenError() {
        _genError.value = null
    }

    /**
     * 换题型：把同一道题改写为另一种形式，成功后旧题删除、新题插入。
     * 考点与答案要点保持不变，公式要求照旧（题干 LaTeX、填空答案纯文本）。
     */
    fun convert(quiz: Quiz, target: QuizType) = viewModelScope.launch {
        if (_generating.value) return@launch
        _generating.value = true
        _genError.value = null
        runCatching {
            val cfg = container.apiConfigStore.load()
            require(cfg.ready) { "还没配 API" }
            val note = container.noteDao.getById(quiz.noteId) ?: error("知识点不存在")

            val targetName = when (target) {
                QuizType.FILL -> "FILL（题干用 ___ 表示空位，答案给纯文本）"
                QuizType.MCQ -> "MCQ（四个选项，answerIndex 指向正确项）"
                QuizType.BOOL -> "BOOL（判断题，answer 为 true 或 false）"
            }
            val answerLine = when (quiz.type) {
                QuizType.MCQ -> quiz.options.getOrElse(quiz.answerIndex) { "?" }
                QuizType.BOOL -> if (quiz.answerText == "true") "对" else "错"
                QuizType.FILL -> quiz.answerText
            }
            val system = """
只输出 JSON，不要围栏和解释。
题干里的公式必须用 ${'$'}…${'$'} 包住并写规范 LaTeX：lim(x→0) → \lim_{x\to 0}；a/b → \frac{a}{b}；x^2 → x^{2}；√x → \sqrt{x}；sin x → \sin x。
目标题型为 FILL 时 answer 用纯文本（不要 ${'$'}、不要反斜杠）。
            """.trimIndent()
            val user = """
把下面这道题改写成另一种题型，考同一个知识点、同一个答案要点，不要改变正误结论。

目标题型：$targetName

原题型：${quiz.type.name}
题干：${quiz.stem}
答案：$answerLine
解析：${quiz.explanation}

知识点正文（供参考）：
---
${note.body.take(1200)}
---

输出单个对象，字段按目标题型给全。
            """.trimIndent()

            val raw = container.llmClient(cfg).complete(system, user, maxTokens = 700).getOrThrow()
            val obj = JSONObject(LlmClient.extractJson(raw))
            val stem = Latex.normalizeMath(obj.optString("stem").trim())
            require(stem.isNotEmpty()) { "没解析出新题干" }

            val replacement = when (target) {
                QuizType.MCQ -> {
                    val arr = obj.optJSONArray("options") ?: error("没有选项")
                    val opts = (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
                    require(opts.size >= 2) { "选项不足" }
                    Quiz(noteId = quiz.noteId, type = target, stem = stem, options = opts,
                        answerIndex = obj.optInt("answerIndex", 0).coerceIn(0, opts.lastIndex),
                        explanation = obj.optString("explanation").ifBlank { quiz.explanation })
                }
                QuizType.BOOL -> Quiz(noteId = quiz.noteId, type = target, stem = stem,
                    answerText = if (obj.optBoolean("answer")) "true" else "false",
                    explanation = obj.optString("explanation").ifBlank { quiz.explanation })
                QuizType.FILL -> Quiz(noteId = quiz.noteId, type = target, stem = stem,
                    answerText = Latex.toPlain(obj.optString("answer").trim()),
                    explanation = obj.optString("explanation").ifBlank { quiz.explanation })
            }
            // 新题统计重新开始：这是换了形态的另一道题
            container.database.withTransaction {
                container.quizDao.delete(quiz)
                container.quizDao.insertAll(listOf(replacement))
            }
        }.onFailure { _genError.value = it.message ?: "转换失败" }
        _generating.value = false
    }

    fun regenerate() {
        val request = OneTimeWorkRequestBuilder<QuizWorker>()
            .setInputData(workDataOf(QuizWorker.KEY_NOTE_ID to noteId))
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork(
            QuizWorker.uniqueName(noteId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
        _regen.value = Regen.RUNNING
        watch()
    }

    /**
     * 盯住这个唯一任务：成功/失败都给结论，超过 150 秒也算失败。
     * 用 withTimeoutOrNull 等结果，而不是 collect 里手动 cancel——
     * CoroutineScope.cancel 是扩展函数，藏在一堆嵌套 lambda 里容易踩空。
     */
    private fun watch() {
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            val info = withTimeoutOrNull(150_000) {
                WorkManager.getInstance(app)
                    .getWorkInfosForUniqueWorkFlow(QuizWorker.uniqueName(noteId))
                    .mapNotNull { it.firstOrNull() }
                    .first { it.state.isFinished }
            }
            _regen.value = when {
                info == null -> Regen.FAILED
                info.state == WorkInfo.State.SUCCEEDED -> Regen.DONE
                else -> Regen.FAILED
            }
        }
    }

    private var watchJob: Job? = null

    fun dismissRegen() {
        _regen.value = Regen.IDLE
    }

    class Factory(
        private val app: Application,
        private val container: AppContainer,
        private val noteId: Long,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(QuizManageViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return QuizManageViewModel(app, container, noteId) as T
        }
    }
}
