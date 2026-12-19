package io.mnemo.app.receiver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.mnemo.app.MainActivity
import io.mnemo.app.MnemoApp
import io.mnemo.app.R
import io.mnemo.app.util.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 桌面小组件：连续天数 + 今日张数。这是流体云之外最实在的一块自留地——
 * 放桌面上，不占权限，也不用等系统。
 */
class StreakWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as? MnemoApp ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ids.forEach { id ->
                    manager.updateAppWidget(id, render(context.applicationContext, id))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {

        /**
         * 打卡或复习完调一次，让组件上的数字立刻跟上。
         * 不走 [onUpdate]：那条路依赖 goAsync 的广播身份，这里自起协程更直接。
         */
        fun refresh(context: Context) {
            val app = context.applicationContext as? MnemoApp ?: return
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, StreakWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                ids.forEach { id -> manager.updateAppWidget(id, render(app, id)) }
            }
        }

        private suspend fun render(context: Context, widgetId: Int): RemoteViews {
            val app = context.applicationContext as? MnemoApp ?: return RemoteViews(context.packageName, R.layout.widget_card)
            val container = app.container
            val now = System.currentTimeMillis()
            val due = container.cardStateDao.countDue(now)
            val streak = Dates.streak(container.checkInDao.recentDates(Dates.todayKey(), 120))
            return buildView(context, streak, due)
        }

        private fun buildView(context: Context, streak: Int, due: Int): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_card).apply {
                setTextViewText(R.id.widget_streak, streak.toString())
                setTextViewText(
                    R.id.widget_due,
                    when {
                        due > 0 -> "今天 $due 张待复习"
                        streak > 0 -> "今天已打卡"
                        else -> "今天还没开始"
                    },
                )
                val open = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_root, open)
            }
    }
}
