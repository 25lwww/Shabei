package io.mnemo.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.mnemo.app.MnemoApp
import io.mnemo.app.data.llm.QuizGenerator
import java.io.IOException

/**
 * 后台出题。存完知识点就排一个 REPLACE 的唯一任务，改过正文再存会顶掉上一个。
 *
 * 网络类失败走 Result.retry（WorkManager 自带退避），配置不全直接 failure——
 * 那种情况重试也没用，让界面把原因显示出来。
 */
class QuizWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val noteId = inputData.getLong(KEY_NOTE_ID, 0L)
        if (noteId <= 0L) return Result.failure()
        val container = (applicationContext as MnemoApp).container
        val config = container.apiConfigStore.load()
        if (!config.ready) {
            return Result.failure(workDataOf(KEY_ERROR to "还没配 API（设置 → 模型）"))
        }

        val append = inputData.getBoolean(KEY_APPEND, false)
        return container.quizGenerator.generateFor(noteId, append).fold(
            onSuccess = { count ->
                container.settingsStore.setQuizError(noteId, null)
                container.settingsStore.setQuizGeneratedAt(noteId, System.currentTimeMillis())
                Result.success(workDataOf(KEY_COUNT to count))
            },
            onFailure = { e ->
                val message = e.message ?: "出题失败"
                // 失败原因落到设置里，详情页会显示出来；静默失败等于没做
                container.settingsStore.setQuizError(noteId, message)
                if (isRetryable(e)) Result.retry()
                else Result.failure(workDataOf(KEY_ERROR to message))
            },
        )
    }

    private fun isRetryable(e: Throwable): Boolean =
        e is IOException || (e.message?.contains("HTTP 5") == true)

    companion object {
        const val KEY_NOTE_ID = "noteId"
        const val KEY_COUNT = "count"
        const val KEY_ERROR = "error"
        const val KEY_APPEND = "append"
        const val WORK_PREFIX = "quiz-"

        fun uniqueName(noteId: Long) = "$WORK_PREFIX$noteId"
    }
}
