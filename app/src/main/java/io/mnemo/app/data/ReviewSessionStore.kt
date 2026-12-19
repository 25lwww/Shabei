package io.mnemo.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.mnemo.app.util.Dates
import kotlinx.coroutines.flow.first

private val Context.sessionStore by preferencesDataStore("review_session")

/**
 * 当天复习计划的快照。
 *
 * 会话队列原本只在 ViewModel 内存里，退页面或杀进程就重建，进度归零、人白背。这里把
 * 「今天的计划」和「已做完哪些」落盘：重进时按 plan − done 还原剩余队列，进度接着走。
 *
 * 跨天自动作废（读到的日期不是今天就开新计划），不需要额外清理。
 */
class ReviewSessionStore(private val context: Context) {

    data class Snapshot(
        val date: String,
        val plan: List<Long>,
        val done: Set<Long>,
        /** 计划按什么条件建出来的：类别 / 只看错题。条件变了旧计划就作废。 */
        val scope: String = "",
    )

    suspend fun snapshot(): Snapshot {
        val p = context.sessionStore.data.first()
        return Snapshot(
            date = p[DATE].orEmpty(),
            plan = p[PLAN].orEmpty().split(',').mapNotNull { it.toLongOrNull() },
            done = p[DONE].orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            scope = p[SCOPE].orEmpty(),
        )
    }

    suspend fun startPlan(ids: List<Long>, scope: String) = context.sessionStore.edit {
        it[DATE] = Dates.todayKey()
        it[PLAN] = ids.joinToString(",")
        it[DONE] = emptySet()
        it[SCOPE] = scope
    }

    suspend fun markDone(noteId: Long) = context.sessionStore.edit { p ->
        val done = p[DONE].orEmpty().toMutableSet()
        done += noteId.toString()
        p[DONE] = done
    }

    suspend fun clear() = context.sessionStore.edit { it.clear() }

    private companion object {
        val DATE = stringPreferencesKey("date")
        val PLAN = stringPreferencesKey("plan")
        val DONE = stringSetPreferencesKey("done")
        val SCOPE = stringPreferencesKey("scope")
    }
}
