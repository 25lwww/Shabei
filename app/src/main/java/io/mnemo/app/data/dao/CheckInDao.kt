package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.mnemo.app.data.entity.CheckIn
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckInDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(checkIn: CheckIn): Long

    @Query("SELECT * FROM check_ins WHERE date = :date")
    suspend fun getByDate(date: String): CheckIn?

    @Query("SELECT * FROM check_ins ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<CheckIn>>

    @Query("SELECT date FROM check_ins WHERE date <= :date ORDER BY date DESC LIMIT :limit")
    suspend fun recentDates(date: String, limit: Int): List<String>

    @Query("SELECT COUNT(*) FROM check_ins")
    fun observeTotal(): Flow<Int>

    @Query("SELECT * FROM check_ins")
    suspend fun allOnce(): List<CheckIn>

    @Query("DELETE FROM check_ins")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM check_ins WHERE backfill = 1")
    suspend fun countBackfill(): Int
}
