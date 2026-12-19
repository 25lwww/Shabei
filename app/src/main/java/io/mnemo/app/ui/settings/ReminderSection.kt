package io.mnemo.app.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import io.mnemo.app.data.AppSettings
import io.mnemo.app.overlay.CapsuleOverlay
import io.mnemo.app.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import io.mnemo.app.AppContainer

/**
 * 提醒设置。三条权限各管一段：通知（13+ 运行时）、精确闹钟（12+）、悬浮窗（胶囊用）。
 * 缺哪条就在下面写清楚缺哪条，别让用户以为是开关没生效。
 */
@Composable
fun ReminderSection(
    settings: AppSettings,
    scope: CoroutineScope,
    container: AppContainer,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var hourDraft by remember(settings.reminderHour) { mutableStateOf(settings.reminderHour.toString().padStart(2, '0')) }
    var minuteDraft by remember(settings.reminderMinute) { mutableStateOf(settings.reminderMinute.toString().padStart(2, '0')) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onMessage(if (granted) "通知已允许" else "没给通知权限，提醒不会弹出来")
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("每日提醒", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = settings.reminderEnabled,
            onCheckedChange = { on ->
                scope.launch {
                    container.settingsStore.setReminderEnabled(on)
                    ReminderScheduler.scheduleNext(context.applicationContext)
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationManagerCompat.from(context).areNotificationsEnabled()
                    ) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = hourDraft,
            onValueChange = { v -> hourDraft = v.filter(Char::isDigit).take(2) },
            label = { Text("时") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = minuteDraft,
            onValueChange = { v -> minuteDraft = v.filter(Char::isDigit).take(2) },
            label = { Text("分") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = {
            val h = hourDraft.toIntOrNull() ?: settings.reminderHour
            val m = minuteDraft.toIntOrNull() ?: settings.reminderMinute
            scope.launch {
                container.settingsStore.setReminderTime(h, m)
                ReminderScheduler.scheduleNext(context.applicationContext)
                onMessage("提醒时间改为 ${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}")
            }
        }) { Text("改时间") }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("到点弹胶囊", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = settings.capsuleEnabled,
            onCheckedChange = { on -> scope.launch { container.settingsStore.setCapsuleEnabled(on) } },
        )
    }

    if (!CapsuleOverlay.canDraw(context)) {
        Text(
            "胶囊需要「显示在其他应用上层」权限；不给的话只发通知。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }) { Text("去授权悬浮窗") }
    }
}
