package io.mnemo.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.mnemo.app.MnemoApp
import io.mnemo.app.overlay.CapsuleOverlay
import io.mnemo.app.util.Dates
import io.mnemo.app.util.Notifications
import io.mnemo.app.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 每日提醒的落点：查一下今天剩几张，发通知，顺手排明天的闹钟。
 * 胶囊开着且给了悬浮窗权限时，同时弹一次三秒的胶囊。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MnemoApp ?: return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val container = app.container
                val now = System.currentTimeMillis()
                val due = container.cardStateDao.countDue(now)
                val dates = container.checkInDao.recentDates(Dates.todayKey(), 120)
                val streak = Dates.streak(dates)

                Notifications.showReminder(context, due, streak)

                val settings = app.container.settingsStore.settings.first()
                if (settings.capsuleEnabled && CapsuleOverlay.canDraw(context)) {
                    CapsuleOverlay.show(
                        context,
                        if (due > 0) "该复习了 · $due 张" else "今天还没打卡",
                        if (streak > 0) "连续 $streak 天" else "现在开始也来得及",
                    )
                }
                ReminderScheduler.scheduleNext(context)
            } finally {
                pending.finish()
            }
        }
    }
}
