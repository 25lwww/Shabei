package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.mnemo.app.data.CoinReason

/** 金币流水，余额由 sum(delta) 得出，不另存冗余字段。 */
@Entity(tableName = "coin_ledger")
data class CoinLedger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long = System.currentTimeMillis(),
    val delta: Int,
    val reason: CoinReason,
    val note: String = "",
)
