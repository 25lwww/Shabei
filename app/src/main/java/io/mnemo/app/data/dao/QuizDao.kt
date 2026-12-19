package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.mnemo.app.data.entity.Quiz
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {
    @Insert
    suspend fun insertAll(quizzes: List<Quiz>): List<Long>

    @Update
    suspend fun update(quiz: Quiz)

    @Query("SELECT * FROM quizzes WHERE noteId = :noteId AND disabled = 0")
    fun observeByNote(noteId: Long): Flow<List<Quiz>>

    /** 题池洗牌：最少被抽中的先出，同样少则最久没出的先出。 */
    @Query(
        """
        SELECT * FROM quizzes
        WHERE noteId = :noteId AND disabled = 0
        ORDER BY (CAST(timesCorrect AS REAL) + 1.0) / (CAST(timesServed AS REAL) + 2.0) ASC,
                 timesServed ASC, lastServedAt ASC
        LIMIT 1
        """,
    )
    suspend fun nextFor(noteId: Long): Quiz?

    @Query("SELECT * FROM quizzes WHERE noteId = :noteId AND disabled = 0 ORDER BY id ASC")
    suspend fun listFor(noteId: Long): List<Quiz>

    @Query("SELECT COUNT(*) FROM quizzes WHERE noteId = :noteId AND disabled = 0")
    suspend fun countFor(noteId: Long): Int

    @Query("UPDATE quizzes SET timesServed = timesServed + 1, lastServedAt = :now WHERE id = :id")
    suspend fun markServed(id: Long, now: Long)

    @Query("UPDATE quizzes SET timesCorrect = timesCorrect + 1 WHERE id = :id")
    suspend fun markCorrect(id: Long)

    @Query("UPDATE quizzes SET disabled = 1 WHERE noteId = :noteId")
    suspend fun disableAllFor(noteId: Long)

    @Query("SELECT * FROM quizzes")
    suspend fun allOnce(): List<Quiz>

    @Delete
    suspend fun delete(quiz: Quiz)

    @Query("SELECT * FROM quizzes WHERE noteId = :noteId AND disabled = 0 ORDER BY id ASC")
    fun observeActiveFor(noteId: Long): Flow<List<Quiz>>

    @Query("SELECT COUNT(*) FROM quizzes WHERE stem = '' OR (type = 'FILL' AND answerText = '')")
    suspend fun countEmpty(): Int

    @Query("DELETE FROM quizzes WHERE stem = '' OR (type = 'FILL' AND answerText = '')")
    suspend fun deleteEmpty(): Int

    @Query("SELECT noteId FROM quizzes WHERE stem = '' GROUP BY noteId")
    suspend fun affectedNoteIds(): List<Long>

    /** 同一知识点下题干完全相同的重复题，保留 id 最小的一条。 */
    @Query(
        """
        DELETE FROM quizzes WHERE id NOT IN (
            SELECT MIN(id) FROM quizzes GROUP BY noteId, stem
        )
        """,
    )
    suspend fun deleteDuplicates(): Int

    @Query("SELECT COUNT(*) FROM quizzes WHERE id NOT IN (SELECT MIN(id) FROM quizzes GROUP BY noteId, stem)")
    suspend fun countDuplicates(): Int
}
