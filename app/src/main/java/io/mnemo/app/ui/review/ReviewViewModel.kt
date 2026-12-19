package io.mnemo.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.AutoBackup
import io.mnemo.app.data.Rating
import io.mnemo.app.data.ReviewSessionStore
import io.mnemo.app.util.Dates
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.grade.AnswerGrader
import io.mnemo.app.data.grade.GradeReport
import io.mnemo.app.data.grade.Verdict
import io.mnemo.app.data.memory.Scheduler
import io.mnemo.app.data.repo.DailyQueue
import io.mnemo.app.data.repo.QueueItem
import io.mnemo.app.receiver.StreakWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 一张卡的三个阶段，互斥显示：
 * - [RECALL] 只给标题，自己回忆，两个按钮「还记得 / 忘记了」
 * - [CHECK] 只给正文，核对刚才想得对不对，看完点下一步
 * - [QUIZ] 只给题目（正文不再同屏），作答、判分、走下一张
 */
enum class ReviewPhase { RECALL, CHECK, QUIZ }

data class ReviewUiState(
    val loaded: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val index: Int = 0,
    val phase: ReviewPhase = ReviewPhase.RECALL,
    val quiz: Quiz? = null,
    val quizLoading: Boolean = false,
    val fillInput: String = "",
    val choice: Int = -1,
    val boolPick: Boolean? = null,
    val report: GradeReport? = null,
    val answered: Int = 0,
    val correct: Int = 0,
    val finished: Boolean = false,
    val lastFeedback: String? = null,
    val coinsEarned: Int = 0,
    val streak: Int = 0,
    val quote: String? = null,
    /** 这条反复错（lapses ≥ 8），提示拆分 */
    val leechWarning: Boolean = false,
    /** 今日计划总数与已完成数（持久化，退出重进接着走） */
    val planTotal: Int = 0,
    val doneCount: Int = 0,
    /** 冲刺模式：全量练习，不写调度、不打卡，也不受今日计划约束 */
    val sprintMode: Boolean = false,
    /** 第一步答过「还记得」：核对阶段才显示「忘记了」 */
    val recalledYes: Boolean = false,
    /** 核对阶段改成「忘记了」，等待撤销 */
    val checkForgot: Boolean = false,
) {
    val current: QueueItem? get() = queue.getOrNull(index)
    val total: Int get() = queue.size
    val progress: Float
        get() = if (sprintMode) {
            if (total <= 0) 0f else index.toFloat() / total
        } else {
            if (planTotal <= 0) 0f else doneCount.toFloat() / planTotal
        }
    val position: Int
        get() = if (sprintMode) {
            (index + 1).coerceAtMost(total.coerceAtLeast(1))
        } else {
            (doneCount + 1).coerceAtMost(planTotal.coerceAtLeast(1))
        }
    val submitted: Boolean get() = report != null
}

class ReviewViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    private var shownAt: Long = System.currentTimeMillis()

    /** 回忆阶段的自评：true=还记得。它参与最终评分，但不单独定分。 */
    private var remembered: Boolean? = null

    /** 今天这张卡已经重排过几次。答错的当天再考，最多 2 次，防止死循环。 */
    private val requeued = HashMap<Long, Int>()

    private val session = ReviewSessionStore(container.context)

    private val doneSet = HashSet<String>()

    /** 冲刺模式标记。冲刺全程不写库（除本地内存统计外不改任何状态）。 */
    private var sprintMode = false

    /** 冲刺下不更新题池统计，靠本地游标轮转题目。 */
    private val sprintCursor = HashMap<Long, Int>()

    init {
        viewModelScope.launch {
            val cfg = container.settingsStore.settings.first()
            val tag = cfg.filterTag.ifBlank { null }
            val sprint = cfg.sprintUntil > System.currentTimeMillis()
            sprintMode = sprint
            shownAt = System.currentTimeMillis()

            if (sprint) {
                // 冲刺：该类别（或全部）所有知识点，不管到期与否；不读也不写持久化计划
                val queue = DailyQueue.buildSprint(container, tag)
                _state.value = ReviewUiState(
                    loaded = true,
                    queue = queue,
                    finished = queue.isEmpty(),
                    planTotal = queue.size,
                    doneCount = 0,
                    sprintMode = true,
                    leechWarning = queue.firstOrNull()?.let { it.lapses >= LEECH_LAPSES } ?: false,
                )
                return@launch
            }

            // 今日队列：计划按「日期 + 筛选条件」快照，条件变了旧计划作废
            val today = Dates.todayKey()
            val scope = "${cfg.wrongOnly}|${cfg.filterTag}"
            val snap = session.snapshot()
            val plan = if (snap.date == today && snap.scope == scope && snap.plan.isNotEmpty()) {
                snap.plan
            } else {
                val fresh = DailyQueue.build(
                    container = container,
                    reviewCap = cfg.reviewCap,
                    newCap = cfg.newCap,
                    wrongOnly = cfg.wrongOnly,
                    tag = tag,
                ).map { it.noteId }
                session.startPlan(fresh, scope)
                fresh
            }
            if (snap.date == today && snap.scope == scope) doneSet.addAll(snap.done.map { it.toString() })
            val remaining = plan.filter { it.toString() !in doneSet }
            val notes = container.noteDao.notesByIds(remaining).associateBy { it.id }
            val queue = remaining.mapNotNull { id ->
                notes[id]?.let { n ->
                    val st = container.cardStateDao.get(id)
                    QueueItem(
                        n.id, n.title, n.body, n.tags,
                        isNew = (st?.reps ?: 0) == 0,
                        errScore = st?.errScore ?: 0.0,
                        lapses = st?.lapses ?: 0,
                    )
                }
            }
            _state.value = ReviewUiState(
                loaded = true,
                queue = queue,
                finished = queue.isEmpty(),
                planTotal = plan.size,
                doneCount = plan.size - remaining.size,
                leechWarning = queue.firstOrNull()?.let { it.lapses >= LEECH_LAPSES } ?: false,
            )
        }
    }

    /** 阶段一：先自评，再放正文。 */
    fun answerRecall(rememberedIt: Boolean) {
        if (_state.value.phase != ReviewPhase.RECALL) return
        remembered = rememberedIt
        _state.value = _state.value.copy(
            phase = ReviewPhase.CHECK,
            recalledYes = rememberedIt,
            checkForgot = false,
        )
    }

    /** 核对正文时发现其实没想起来：把自评翻成「忘记了」。 */
    fun markForgotInCheck() {
        val s = _state.value
        if (s.phase != ReviewPhase.CHECK || !s.recalledYes) return
        remembered = false
        _state.value = s.copy(checkForgot = true)
    }

    /** 撤销上一步的「忘记了」，恢复成「还记得」。 */
    fun undoForgotInCheck() {
        val s = _state.value
        if (s.phase != ReviewPhase.CHECK || !s.checkForgot) return
        remembered = true
        _state.value = s.copy(checkForgot = false)
    }

    /**
     * 阶段二 → 三：取题池里最该出的一道。
     * 没题就不进阶段三，直接按自评结算——正文刚看过，此时再让人空着等没意义。
     */
    fun goToQuiz() {
        val s = _state.value
        if (s.phase != ReviewPhase.CHECK) return
        val item = s.current ?: return
        _state.value = s.copy(phase = ReviewPhase.QUIZ, quizLoading = true)
        viewModelScope.launch {
            val quiz = if (sprintMode) {
                // 冲刺不动题池统计，本地轮转
                val list = container.quizDao.listFor(item.noteId)
                if (list.isEmpty()) null else {
                    val i = (sprintCursor[item.noteId] ?: 0) % list.size
                    sprintCursor[item.noteId] = i + 1
                    list[i]
                }
            } else {
                container.quizDao.nextFor(item.noteId)?.also {
                    container.quizDao.markServed(it.id, System.currentTimeMillis())
                }
            }
            if (quiz == null) {
                finish(resolveRating(null), null)
            } else {
                _state.value = _state.value.copy(quiz = quiz, quizLoading = false)
            }
        }
    }

    fun setFillInput(v: String) {
        _state.value = _state.value.copy(fillInput = v)
    }

    fun setChoice(i: Int) {
        _state.value = _state.value.copy(choice = i)
    }

    fun setBool(v: Boolean) {
        _state.value = _state.value.copy(boolPick = v)
    }

    fun submit() {
        val s = _state.value
        val quiz = s.quiz ?: return
        if (s.submitted) return
        val report = when (quiz.type) {
            QuizType.FILL -> AnswerGrader.gradeFill(s.fillInput, quiz.answerText)
            QuizType.MCQ -> if (s.choice < 0) GradeReport(Verdict.SKIPPED)
            else AnswerGrader.gradeChoice(s.choice, quiz.answerIndex)
            QuizType.BOOL -> {
                val pick = s.boolPick
                if (pick == null) GradeReport(Verdict.SKIPPED)
                else AnswerGrader.gradeBool(pick, quiz.answerText == "true")
            }
        }
        _state.value = s.copy(report = report)
    }

    /** 提交之后走下一张，按判分与自评合成评分。 */
    fun next() {
        val s = _state.value
        if (s.phase != ReviewPhase.QUIZ) return
        // 有题必须已判分；无题（没进到题或题池空）直接走
        if (s.quiz != null && s.report == null) return
        finish(resolveRating(s.report), s.quiz)
    }

    /**
     * 评分合成：
     * - 答错 → AGAIN（自评记得也白搭）
     * - 答对 + 自评忘了 → HARD（确实有印象但没底）
     * - 答对 + 自评记得 → CLOSE 记 HARD，否则 GOOD
     * - 无题（未进阶段三）→ 自评忘了 AGAIN，记得 GOOD
     */
    private fun resolveRating(report: GradeReport?): Rating {
        val rememberedIt = remembered == true
        if (report == null) return if (rememberedIt) Rating.GOOD else Rating.AGAIN
        if (!report.accepted) return Rating.AGAIN
        if (!rememberedIt) return Rating.HARD
        return if (report.verdict == Verdict.CLOSE) Rating.HARD else Rating.GOOD
    }

    private fun finish(rating: Rating, quiz: Quiz?) {
        val s = _state.value
        val item = s.current ?: return
        val latency = System.currentTimeMillis() - shownAt
        viewModelScope.launch {
            val correct: Boolean
            var intervalDays = 0.0
            var extraReps = 0

            if (sprintMode) {
                // 冲刺只做练习：不写 card_state / review_log / 题池统计 / 打卡 / 会话计划
                correct = if (quiz != null) s.report?.accepted == true else remembered == true
            } else {
                // 难度自适应：只有题目够数据（这条卡已复习 ≥4 次）才让它影响长期目标留存
                val reps = container.cardStateDao.get(item.noteId)?.reps ?: 0
                val target = if (quiz != null && reps >= ADAPT_MIN_REPS && rating != Rating.AGAIN) {
                    Scheduler.targetForQuiz(quiz.timesCorrect, quiz.timesServed)
                } else {
                    null
                }
                val outcome = container.reviewRepository.grade(
                    noteId = item.noteId,
                    quizId = quiz?.id,
                    rating = rating,
                    latencyMs = latency,
                    targetOverride = target,
                )
                if (quiz != null && outcome.correct) container.quizDao.markCorrect(quiz.id)
                correct = outcome.correct
                intervalDays = outcome.intervalDays
                extraReps = outcome.extraReps
            }

            // 答错的当天再排一次到队尾（间隔重复里的 relearning steps）
            val retried = requeued[item.noteId] ?: 0
            val requeue = rating == Rating.AGAIN && retried < MAX_REQUEUE
            if (requeue) requeued[item.noteId] = retried + 1
            val queue = if (requeue) s.queue + item.copy(isNew = false) else s.queue

            if (!sprintMode && doneSet.add(item.noteId.toString())) session.markDone(item.noteId)
            val nextIndex = s.index + 1
            val done = nextIndex >= queue.size
            remembered = null
            _state.value = _state.value.copy(
                queue = queue,
                leechWarning = queue.getOrNull(nextIndex)?.let { it.lapses >= LEECH_LAPSES } ?: false,
                index = nextIndex,
                phase = ReviewPhase.RECALL,
                quiz = null,
                quizLoading = false,
                report = null,
                fillInput = "",
                choice = -1,
                boolPick = null,
                answered = s.answered + 1,
                doneCount = if (sprintMode) s.doneCount else doneSet.size,
                correct = s.correct + if (correct) 1 else 0,
                finished = done,
                lastFeedback = if (sprintMode) {
                    if (correct) "记对了" else "记错了"
                } else {
                    feedbackFor(correct, intervalDays, extraReps)
                },
                recalledYes = false,
                checkForgot = false,
            )
            if (done && !sprintMode) {
                val r = container.checkInRepository.checkInToday()
                _state.value = _state.value.copy(
                    coinsEarned = r.coinsAwarded,
                    streak = r.streak,
                    quote = r.quote,
                )
                StreakWidget.refresh(container.context)
                AutoBackup.runIfEnabled(container.context, container)
            }
            shownAt = System.currentTimeMillis()
        }
    }

    fun dismissFeedback() {
        _state.value = _state.value.copy(lastFeedback = null)
    }

    private fun feedbackFor(correct: Boolean, intervalDays: Double, extraReps: Int): String {
        val base = if (correct) "记对了" else "记错了"
        val timing = when {
            extraReps > 0 -> "过几小时再来一次"
            intervalDays < 1 -> "今天内还会再出现"
            intervalDays < 2 -> "明天再见"
            else -> "${intervalDays.toInt()} 天后再见"
        }
        return "$base · $timing"
    }

    companion object {
        private const val MAX_REQUEUE = 2
        private const val LEECH_LAPSES = 8
        private const val ADAPT_MIN_REPS = 4
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ReviewViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return ReviewViewModel(container) as T
        }
    }
}
