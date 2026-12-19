package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.mnemo.app.data.entity.SettingEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingDao {
    @Upsert
    suspend fun put(entry: SettingEntry)

    @Query("SELECT value FROM settings WHERE key = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingEntry>>
}
