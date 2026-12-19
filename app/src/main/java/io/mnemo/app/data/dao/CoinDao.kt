package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import io.mnemo.app.data.entity.CoinLedger
import kotlinx.coroutines.flow.Flow

@Dao
interface CoinDao {
    @Insert
    suspend fun insert(entry: CoinLedger)

    @Query("SELECT COALESCE(SUM(delta), 0) FROM coin_ledger")
    fun observeBalance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM coin_ledger")
    suspend fun balance(): Int

    @Query("SELECT * FROM coin_ledger ORDER BY at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<CoinLedger>>

    @Query("SELECT * FROM coin_ledger")
    suspend fun allOnce(): List<CoinLedger>

    @Query("DELETE FROM coin_ledger")
    suspend fun deleteAll()
}
