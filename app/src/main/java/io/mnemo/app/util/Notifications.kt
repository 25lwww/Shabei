package io.mnemo.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.mnemo.app.MainActivity
import io.mnemo.app.R

object Notifications {

    const val CHANNEL_REMIND = "remind"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_REMIND,
            "复习提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "到点提醒今天该复习了"
            enableLights(true)
            enableVibration(true)
        }
        mgr.createNotificationChannel(channel)
    }

    fun showReminder(context: Context, due: Int, streak: Int) {
        ensureChannel(context)
        if (NotificationManagerCompat.from(context).areNotificationsEnabled().not()) return

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val text = when {
            due > 0 && streak > 0 -> "还有 $due 张到期，$streak 天的连续别断在这里"
            due > 0 -> "还有 $due 张到期，十几分钟的事"
            else -> "今天还没打卡，现在开始也来得及"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REMIND)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (due > 0) "该复习了" else "今天还没打卡")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIFY_ID, notification) }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFY_ID) }
    }

    private const val NOTIFY_ID = 1001
}
