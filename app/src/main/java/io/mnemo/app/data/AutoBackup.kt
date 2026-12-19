package io.mnemo.app.data

import android.content.Context
import android.net.Uri
import io.mnemo.app.AppContainer
import io.mnemo.app.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 每日自动备份：打卡后落一份 JSON，只留最近 7 份。
 *
 * 落点在应用外部私有目录（`Android/data/io.mnemo.app/files/backup`）——不需要存储权限，
 * 卸载会同去；真要长期留存，用设置里的「导出」存到网盘或电脑。
 */
object AutoBackup {

    private const val KEEP = 7

    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "backup").apply { mkdirs() }

    suspend fun runIfEnabled(context: Context, container: AppContainer): Result<File?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cfg = container.settingsStore.settings.first()
                if (!cfg.autoBackup) return@runCatching null

                val file = File(dir(context), "shabei-${Dates.todayKey()}.json")
                if (file.exists() && file.length() > 0) return@runCatching file

                val r = Backup.export(context, container, Uri.fromFile(file))
                if (r.isFailure) {
                    file.delete()
                    return@runCatching null
                }
                dir(context).listFiles()?.sortedByDescending { it.lastModified() }
                    ?.drop(KEEP)?.forEach { it.delete() }
                file
            }
        }

    fun latest(context: Context): File? =
        dir(context).listFiles()?.maxByOrNull { it.lastModified() }
}
