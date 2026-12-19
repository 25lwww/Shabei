package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 调度状态，一条知识点一行，与 FSRS 的 Card 状态同构，外加错误加权层。
 *
 * errScore 是 7 天半衰的加权错误累积（0..1）；extraReps 是错误追加的强制复习次数（封顶 3）。
 * 两者只影响排序与 dueAt 的收缩，不改 FSRS 的 stability/difficulty 演化。
 * consecutiveCorrect 达到 3 时 errScore 减半、extraReps 清零，回到纯曲线。
 */
@Entity(
    tableName = "card_states",
    indices = [Index("dueAt")],
    foreignKeys = [ForeignKey(
        entity = Note::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class CardState(
    @PrimaryKey val noteId: Long,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val dueAt: Long = 0,
    val lastReviewAt: Long = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val errScore: Double = 0.0,
    val extraReps: Int = 0,
    val consecutiveCorrect: Int = 0,
    val suspended: Boolean = false,
)
