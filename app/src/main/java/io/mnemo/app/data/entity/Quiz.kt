package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.mnemo.app.data.QuizType

/**
 * 由模型针对某条知识点生成的练习题。
 * MCQ 用 options + answerIndex；FILL/BOOL 用 answerText。
 * timesServed/timesCorrect 驱动题池洗牌，避免同一题反复出现。
 */
@Entity(
    tableName = "quizzes",
    foreignKeys = [ForeignKey(
        entity = Note::class,
        parentColumns = ["id"],
        childColumns = ["noteId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("noteId"), Index(value = ["noteId", "disabled"])],
)
data class Quiz(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val type: QuizType,
    val stem: String,
    val options: List<String> = emptyList(),
    val answerIndex: Int = -1,
    val answerText: String = "",
    val explanation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val timesServed: Int = 0,
    val timesCorrect: Int = 0,
    val lastServedAt: Long = 0,
    val disabled: Boolean = false,
)
