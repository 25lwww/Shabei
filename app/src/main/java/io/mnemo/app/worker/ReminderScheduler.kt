package io.mnemo.app.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.mnemo.app.data.SettingsStore
import io.mnemo.app.receiver.ReminderReceiver
import io.mnemo.app.util.Dates
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * 每天一次的复习提醒。用 AlarmManager 而不是 WorkManager：后者在国产 ROM 上
 * 会被随手清掉，且没有稳定的"每天 20:00"语义。
 *
 * Android 12+ 精确闹钟要单独授权。没授权时退化成 setAndAllowWhileIdle——
 * 时间会漂，但不会被静默丢弃。
 */
object ReminderScheduler {

    private const val REQUEST_CODE = 2001

    suspend fun scheduleNext(context: Context) {
        val app = context.applicationContext
        val settings = SettingsStore(app).settings.first()
        val alarm = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(app)

        alarm.cancel(pending)
        if (!settings.reminderEnabled) return

        val triggerAt = nextTrigger(settings.reminderHour, settings.reminderMinute)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
        if (exact) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        app.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(app))
    }

    /** 今天这个点还没过就今天，过了就明天。 */
    internal fun nextTrigger(hour: Int, minute: Int, now: Long = System.currentTimeMillis()): Long {
        val today = Dates.millisToDate(now)
        var at = Dates.atHourMinute(hour, minute, today)
        if (at <= now) at = Dates.atHourMinute(hour, minute, today.plusDays(1))
        return at
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    const val ACTION_REMIND = "io.mnemo.app.action.REMIND"
}
