package io.mnemo.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.mnemo.app.MnemoApp
import io.mnemo.app.data.SettingsStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * 定期给「已标记」的知识点追加题目。未标记的绝不动，已有的题也不删（append 语义）。
 *
 * 间隔由设置在 `RefreshScheduler.reschedule` 里换算：0 关、1 每日、7 每周、30 每月，也可以任意 N 天。
 */
class RefreshMarkedWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MnemoApp ?: return Result.failure()
        val container = app.container
        val cfg = container.settingsStore.settings.first()
        if (cfg.refreshEveryDays <= 0) return Result.success()
        if (!container.apiConfigStore.load().ready) return Result.success()

        val ids = container.noteDao.markedIds().take(MAX_PER_RUN)
        var failures = 0
        ids.forEach { id ->
            container.quizGenerator.generateFor(id, append = true)
                .onFailure { failures++ }
        }
        // 全失败大概率是接口挂了，让 WorkManager 下次再试
        return if (ids.isNotEmpty() && failures == ids.size) Result.retry() else Result.success()
    }

    private companion object {
        const val MAX_PER_RUN = 30
    }
}

object RefreshScheduler {

    private const val NAME = "refresh-marked"

    suspend fun reschedule(context: Context) {
        val app = context.applicationContext
        val days = SettingsStore(app).settings.first().refreshEveryDays
        val wm = WorkManager.getInstance(app)
        wm.cancelUniqueWork(NAME)
        if (days <= 0) return

        val request = PeriodicWorkRequestBuilder<RefreshMarkedWorker>(days.toLong(), TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
