package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.mnemo.app.data.Rating

/** 每次作答一行，是权重与统计的唯一事实来源。 */
@Entity(
    tableName = "review_logs",
    foreignKeys = [ForeignKey(
        entity = Note::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("noteId"), Index("at")],
)
data class ReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val quizId: Long? = null,
    val at: Long = System.currentTimeMillis(),
    val rating: Rating,
    val correct: Boolean,
    val latencyMs: Long = 0,
    val scheduledDays: Double = 0.0,
    val elapsedDays: Double = 0.0,
)
