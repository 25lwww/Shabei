package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import io.mnemo.app.data.entity.ReviewLog
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewLogDao {
    @Insert
    suspend fun insert(log: ReviewLog): Long

    @Query("SELECT * FROM review_logs WHERE noteId = :noteId ORDER BY at DESC LIMIT :limit")
    fun observeForNote(noteId: Long, limit: Int): Flow<List<ReviewLog>>

    @Query("SELECT COUNT(*) FROM review_logs WHERE at BETWEEN :from AND :to")
    fun observeCountBetween(from: Long, to: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM review_logs WHERE correct = 0 AND at >= :since")
    suspend fun countWrongSince(since: Long): Int

    @Query("SELECT * FROM review_logs")
    suspend fun allOnce(): List<ReviewLog>

    @Query("SELECT at FROM review_logs WHERE at >= :since")
    suspend fun timestampsSince(since: Long): List<Long>

    @Query("SELECT correct FROM review_logs WHERE noteId = :noteId ORDER BY at DESC LIMIT 20")
    suspend fun recentResults(noteId: Long): List<Boolean>

    @Query("SELECT COUNT(*) FROM review_logs")
    suspend fun totalCount(): Int
}
