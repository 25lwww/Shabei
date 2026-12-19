package io.mnemo.app.data.memory

import io.mnemo.app.data.Rating
import io.mnemo.app.data.entity.CardState
import kotlin.math.exp

/**
 * 错误加权层：叠在 FSRS 之上、不改 FSRS 的 stability/difficulty 演化。
 *
 * 语义来自需求：答错的点要比遗忘曲线更频繁地出现，权重压过曲线；答熟了就退回纯曲线。
 *
 * - `errScore` 是 7 天半衰的加权错误累积，夹在 0..1
 * - 答错：err 加上升量、`extraReps` 追加 2（封顶 3）、间隔乘 `(1 − 0.6·err)`
 * - 答对：err 按 0.85 消退，连续答对到 3 次时 err 减半、强制次数清零（回落到曲线）
 * - `extraReps > 0` 时下次到期压到 4 小时内，保证"今天还得再见到它"
 */
object ErrorWeight {

    private const val HALF_LIFE_DAYS = 7.0
    private const val WRONG_BOOST = 0.6
    private const val RIGHT_DECAY = 0.85
    private const val MAX_EXTRA_REPS = 3
    private const val FORCED_REVIEW_WINDOW_MS = 4 * 3_600_000L
    private const val CLEAR_AFTER_STREAK = 3

    fun isWrong(rating: Rating): Boolean = rating == Rating.AGAIN || rating == Rating.HARD

    fun decay(err: Double, elapsedDays: Double): Double =
        (err.coerceIn(0.0, 1.0)) * exp(-ln2 * elapsedDays.coerceAtLeast(0.0) / HALF_LIFE_DAYS)

    /**
     * 把一次评分折算进卡片权重，并据此修正 [grade] 算出来的到期时间。
     * 返回新的 err / extraReps / consecutiveCorrect 与（可能被压短的）dueAt。
     */
    fun apply(
        card: CardState,
        rating: Rating,
        grade: GradeResult,
        now: Long,
    ): WeightedOutcome {
        val elapsedDays = if (card.lastReviewAt <= 0) 0.0
        else ((now - card.lastReviewAt).coerceAtLeast(0L)) / Scheduler.DAY_MS

        var err = decay(card.errScore, elapsedDays)

        return if (isWrong(rating)) {
            err = (err + WRONG_BOOST).coerceAtMost(1.0)
            val extra = (card.extraReps + 2).coerceAtMost(MAX_EXTRA_REPS)
            val shrink = (1.0 - 0.6 * err).coerceIn(0.3, 1.0)
            val due = minOf(now + (grade.intervalDays * shrink * Scheduler.DAY_MS).toLong(), now + FORCED_REVIEW_WINDOW_MS)
            WeightedOutcome(err, extra, 0, due)
        } else {
            val streak = card.consecutiveCorrect + 1
            if (streak >= CLEAR_AFTER_STREAK) {
                WeightedOutcome(err * 0.5, 0, 0, grade.dueAt)
            } else {
                val extra = card.extraReps
                val due = if (extra > 0) minOf(grade.dueAt, now + FORCED_REVIEW_WINDOW_MS) else grade.dueAt
                WeightedOutcome(err * RIGHT_DECAY, extra, streak, due)
            }
        }
    }

    data class WeightedOutcome(
        val errScore: Double,
        val extraReps: Int,
        val consecutiveCorrect: Int,
        val dueAt: Long,
    )

    private val ln2 = kotlin.math.ln(2.0)
}
