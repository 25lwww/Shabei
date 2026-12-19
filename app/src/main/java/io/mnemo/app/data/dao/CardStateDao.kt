package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.mnemo.app.data.entity.CardState
import kotlinx.coroutines.flow.Flow

@Dao
interface CardStateDao {
    @Upsert
    suspend fun upsert(state: CardState)

    @Query("SELECT * FROM card_states WHERE noteId = :noteId")
    suspend fun get(noteId: Long): CardState?

    @Query(
        """
        SELECT COUNT(*) FROM card_states
        WHERE suspended = 0 AND dueAt <= :now
        """,
    )
    fun observeDueCount(now: Long): Flow<Int>

    /**
     * 今日队列：错误权重压过到期排序。
     * priority = errScore * 2 - 逾期占比，逾期越久越靠前，但错题优先级更高。
     * 硬上限在仓库层截断，这里只排序。
     */
    @Query(
        """
        SELECT * FROM card_states
        WHERE suspended = 0 AND dueAt <= :now
        ORDER BY (errScore * 2.0 - (CAST(:now - dueAt AS REAL) / 86400000.0)) DESC
        LIMIT :limit
        """,
    )
    suspend fun pickDue(now: Long, limit: Int): List<CardState>

    @Query("UPDATE card_states SET suspended = :suspended WHERE noteId = :noteId")
    suspend fun setSuspended(noteId: Long, suspended: Boolean)

    @Query("SELECT * FROM card_states")
    suspend fun allOnce(): List<CardState>

    @Query("SELECT COUNT(*) FROM card_states WHERE suspended = 0 AND dueAt > :from AND dueAt <= :to")
    fun observeDueBetween(from: Long, to: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM card_states WHERE suspended = 0 AND dueAt <= :now")
    suspend fun countDue(now: Long): Int

    @Query(
        """
        SELECT * FROM card_states
        WHERE suspended = 0 AND errScore > 0
        ORDER BY errScore DESC LIMIT :limit
        """,
    )
    suspend fun worstErrors(limit: Int): List<CardState>

    @Query("SELECT stability FROM card_states WHERE suspended = 0")
    suspend fun allStability(): List<Double>

    @Query("SELECT dueAt FROM card_states WHERE suspended = 0 AND dueAt > :from AND dueAt <= :to")
    suspend fun dueTimestampsBetween(from: Long, to: Long): List<Long>

    @Query("DELETE FROM card_states WHERE noteId NOT IN (SELECT id FROM notes)")
    suspend fun deleteOrphans(): Int

    @Query("SELECT COUNT(*) FROM card_states WHERE noteId NOT IN (SELECT id FROM notes)")
    suspend fun countOrphans(): Int
}
