package io.mnemo.app.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 日期一律按设备时区的自然日算，跨时区不重算历史。 */
object Dates {

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun today(): LocalDate = LocalDate.now(zone())

    fun todayKey(): String = today().toString()

    fun dayStartMillis(date: LocalDate = today()): Long =
        date.atStartOfDay(zone()).toInstant().toEpochMilli()

    fun dayEndMillis(date: LocalDate = today()): Long =
        date.plusDays(1).atStartOfDay(zone()).toInstant().toEpochMilli()

    fun millisToDate(ms: Long): LocalDate =
        Instant.ofEpochMilli(ms).atZone(zone()).toLocalDate()

    fun atHourMinute(hour: Int, minute: Int, date: LocalDate = today()): Long =
        date.atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
            .atZone(zone()).toInstant().toEpochMilli()

    /**
     * 连续打卡天数：从 [dates] 里以 [today] 为起点往回数。
     * 今天没打不算断——昨天起算仍是连的（当日还没结束）；昨天也没有则归零。
     */
    fun streak(dates: Collection<String>, today: LocalDate = today()): Int {
        val set = dates.toHashSet()
        var cursor = if (set.contains(today.toString())) today else today.minusDays(1)
        var count = 0
        while (set.contains(cursor.toString())) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** 本周（周一起）已打卡天数，用于首页 7 格点阵。 */
    fun weekProgress(dates: Collection<String>, today: LocalDate = today()): Int {
        val monday = today.minusDays((today.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
        val set = dates.toHashSet()
        return (0..6).count { set.contains(monday.plusDays(it.toLong()).toString()) }
    }
}
