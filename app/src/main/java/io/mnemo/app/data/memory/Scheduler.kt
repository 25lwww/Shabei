package io.mnemo.app.data.memory

import io.mnemo.app.data.Rating
import io.mnemo.app.data.entity.CardState

data class GradeResult(
    val stability: Double,
    val difficulty: Double,
    val intervalDays: Double,
    val dueAt: Long,
)

/**
 * 纯 FSRS 演化的装配层：只做数学，不碰错误加权与落库。
 *
 * 首次评分走 S0/D0，之后按 elapsed 分三支：lapse（AGAIN）/ intra-day 短期 / 正常 recall。
 * 评分到间隔的映射用固定目标召回（AGAIN .80 / HARD .85 / GOOD .90 / EASY .95），
 * 不做用户可调——自用场景下调参只会变成调参游戏。
 */
object Scheduler {

    private val w = FsrsModel.DEFAULT_PARAMS

    private val targets = doubleArrayOf(0.80, 0.85, 0.90, 0.95)

    /**
     * @param targetOverride 题目级难度带来的目标留存覆盖（0.85–0.94）。
     *   只在非 AGAIN 时生效：重来必须按最短间隔走。
     */
    fun grade(
        card: CardState,
        rating: Rating,
        now: Long,
        targetOverride: Double? = null,
    ): GradeResult {
        val g = rating.ordinal + 1
        val first = card.reps == 0
        val elapsedDays = if (card.lastReviewAt <= 0) 0.0
        else ((now - card.lastReviewAt).coerceAtLeast(0L)) / DAY_MS

        val s0 = FsrsModel.sanitizeStability(card.stability)
        val d0 = card.difficulty.coerceIn(1.0, 10.0)

        val s: Double
        val d: Double
        if (first) {
            s = FsrsModel.initStability(w, g)
            d = FsrsModel.initDifficulty(w, g.toDouble())
        } else {
            val r = FsrsModel.recall(w, s0, elapsedDays)
            s = when {
                g == 1 -> FsrsModel.forgetStability(w, s0, d0, r)
                elapsedDays < 1.0 -> FsrsModel.shortTermStability(w, s0, g.toDouble())
                else -> FsrsModel.recallStability(w, s0, d0, r, g)
            }
            d = FsrsModel.nextDifficulty(w, d0, g.toDouble())
        }

        val target = if (rating != Rating.AGAIN && targetOverride != null) {
            targetOverride.coerceIn(0.80, 0.96)
        } else {
            targets[g - 1]
        }
        val interval = FsrsModel.nextIntervalDays(w, s, target, FsrsModel.MAX_INTERVAL_DAYS)
        return GradeResult(
            stability = s,
            difficulty = d,
            intervalDays = interval,
            dueAt = now + (interval * DAY_MS).toLong(),
        )
    }

    const val DAY_MS = 86_400_000.0

    /** 供界面预估展示："按这个评分，下次大约 N 天后"。 */
    fun previewInterval(card: CardState, rating: Rating, now: Long): Double =
        grade(card, rating, now).intervalDays

    /**
     * 题目难度 → 目标留存。准确率越低，目标留存越高（间隔越短、复习越密）。
     * 用题目自己的对错记录，**不掺 errScore**——那个已经由 [ErrorWeight] 管短期收缩，
     * 两边用同一信号会变成同一条罚两次。
     */
    fun targetForQuiz(timesCorrect: Int, timesServed: Int): Double {
        val acc = (timesCorrect + 1.0) / (timesServed + 2.0)
        return (0.94 - 0.09 * acc).coerceIn(0.85, 0.94)
    }
}
