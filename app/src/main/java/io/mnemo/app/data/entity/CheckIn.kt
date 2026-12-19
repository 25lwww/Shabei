package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 一天一行，date 为本地日期 yyyy-MM-dd。 */
@Entity(tableName = "check_ins")
data class CheckIn(
    @PrimaryKey val date: String,
    val at: Long = System.currentTimeMillis(),
    val coins: Int = 0,
    val backfill: Boolean = false,
    val streakAfter: Int = 0,
)
