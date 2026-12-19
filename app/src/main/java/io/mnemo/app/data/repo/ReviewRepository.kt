package io.mnemo.app.data.repo

import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.Rating
import io.mnemo.app.data.entity.CardState
import io.mnemo.app.data.entity.ReviewLog
import io.mnemo.app.data.memory.ErrorWeight
import io.mnemo.app.data.memory.Scheduler

data class ReviewOutcome(
    val noteId: Long,
    val correct: Boolean,
    val intervalDays: Double,
    val dueAt: Long,
    val errScore: Double,
    val extraReps: Int,
)

/**
 * 一次评分的唯一落库口。FSRS 算曲线、ErrorWeight 压权重，两者都在事务内完成，
 * 保证 card_state 与 review_log 不会只写一半。
 */
class ReviewRepository(private val container: AppContainer) {

    suspend fun grade(
        noteId: Long,
        quizId: Long?,
        rating: Rating,
        latencyMs: Long,
        now: Long = System.currentTimeMillis(),
        targetOverride: Double? = null,
    ): ReviewOutcome = container.database.withTransaction {
        val prev = container.cardStateDao.get(noteId) ?: CardState(noteId = noteId)
        val base = Scheduler.grade(prev, rating, now, targetOverride)
        val applied = ErrorWeight.apply(prev, rating, base, now)
        val wrong = ErrorWeight.isWrong(rating)

        container.cardStateDao.upsert(
            prev.copy(
                stability = base.stability,
                difficulty = base.difficulty,
                dueAt = applied.dueAt,
                lastReviewAt = now,
                reps = prev.reps + 1,
                lapses = prev.lapses + if (rating == Rating.AGAIN) 1 else 0,
                errScore = applied.errScore,
                extraReps = applied.extraReps,
                consecutiveCorrect = applied.consecutiveCorrect,
            ),
        )
        val elapsedDays = if (prev.lastReviewAt <= 0) 0.0
        else ((now - prev.lastReviewAt).coerceAtLeast(0L)) / Scheduler.DAY_MS
        container.reviewLogDao.insert(
            ReviewLog(
                noteId = noteId,
                quizId = quizId,
                at = now,
                rating = rating,
                correct = !wrong,
                latencyMs = latencyMs,
                scheduledDays = base.intervalDays,
                elapsedDays = elapsedDays,
            ),
        )
        ReviewOutcome(
            noteId = noteId,
            correct = !wrong,
            intervalDays = base.intervalDays,
            dueAt = applied.dueAt,
            errScore = applied.errScore,
            extraReps = applied.extraReps,
        )
    }

    suspend fun suspendNote(noteId: Long, suspended: Boolean) =
        container.cardStateDao.setSuspended(noteId, suspended)
}
