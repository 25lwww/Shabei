package io.mnemo.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("mnemo_settings")

data class AppSettings(
    /** 0=跟随系统 1=浅色 2=深色 */
    val themeMode: Int = 0,
    val dynamicColor: Boolean = true,
    val reviewCap: Int = 60,
    val newCap: Int = 10,
    val apiBaseUrl: String = "",
    val apiModel: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val capsuleEnabled: Boolean = true,
    val wrongOnly: Boolean = false,
    val sprintUntil: Long = 0L,
    val quizFill: Int = 2,
    val quizMcq: Int = 1,
    val quizBool: Int = 1,
    val autoBackup: Boolean = true,
    val onboardingDone: Boolean = false,
    /** 空串表示不按标签筛选 */
    val filterTag: String = "",
    /** 每隔多少天只给已标记知识点追加题；0 = 关 */
    val refreshEveryDays: Int = 0,
    /** 0=新→旧 1=旧→新 2=标题 */
    val noteSort: Int = 0,
)

/** 普通设置（非密钥）的持久化处。加密项仍在 SecureStore。 */
class SettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(
            themeMode = (p[THEME_MODE] ?: 0).coerceIn(0, 2),
            dynamicColor = p[DYNAMIC] ?: true,
            reviewCap = (p[REVIEW_CAP] ?: 60).coerceIn(5, 300),
            newCap = (p[NEW_CAP] ?: 10).coerceIn(0, 60),
            apiBaseUrl = p[API_BASE] ?: "",
            apiModel = p[API_MODEL] ?: "",
            reminderEnabled = p[REMIND_ENABLED] ?: false,
            reminderHour = (p[REMIND_HOUR] ?: 20).coerceIn(0, 23),
            reminderMinute = (p[REMIND_MINUTE] ?: 0).coerceIn(0, 59),
            capsuleEnabled = p[CAPSULE] ?: true,
            wrongOnly = p[WRONG_ONLY] ?: false,
            sprintUntil = p[SPRINT_UNTIL] ?: 0L,
            quizFill = (p[QUIZ_FILL] ?: 2).coerceIn(0, 5),
            quizMcq = (p[QUIZ_MCQ] ?: 1).coerceIn(0, 5),
            quizBool = (p[QUIZ_BOOL] ?: 1).coerceIn(0, 5),
            autoBackup = p[AUTO_BACKUP] ?: true,
            onboardingDone = p[ONBOARDED] ?: false,
            filterTag = p[FILTER_TAG] ?: "",
            refreshEveryDays = (p[REFRESH_DAYS] ?: 0).coerceIn(0, 365),
            noteSort = (p[NOTE_SORT] ?: 0).coerceIn(0, 2),
        )
    }

    val caps: Flow<Pair<Int, Int>> = settings.map { it.reviewCap to it.newCap }

    suspend fun setThemeMode(v: Int) = context.store.edit { it[THEME_MODE] = v.coerceIn(0, 2) }

    suspend fun setDynamicColor(v: Boolean) = context.store.edit { it[DYNAMIC] = v }

    suspend fun setReviewCap(v: Int) = context.store.edit { it[REVIEW_CAP] = v.coerceIn(5, 300) }

    suspend fun setNewCap(v: Int) = context.store.edit { it[NEW_CAP] = v.coerceIn(0, 60) }

    suspend fun setApiBaseUrl(v: String) = context.store.edit { it[API_BASE] = v.trim() }

    suspend fun setApiModel(v: String) = context.store.edit { it[API_MODEL] = v.trim() }

    suspend fun setReminderEnabled(v: Boolean) = context.store.edit { it[REMIND_ENABLED] = v }

    suspend fun setReminderTime(hour: Int, minute: Int) = context.store.edit {
        it[REMIND_HOUR] = hour.coerceIn(0, 23)
        it[REMIND_MINUTE] = minute.coerceIn(0, 59)
    }

    suspend fun setCapsuleEnabled(v: Boolean) = context.store.edit { it[CAPSULE] = v }

    suspend fun setWrongOnly(v: Boolean) = context.store.edit { it[WRONG_ONLY] = v }

    /** 冲刺到某个时刻为止；传 0 表示结束冲刺。 */
    suspend fun setSprintUntil(until: Long) = context.store.edit { it[SPRINT_UNTIL] = until }

    suspend fun setAutoBackup(v: Boolean) = context.store.edit { it[AUTO_BACKUP] = v }

    suspend fun setOnboardingDone(v: Boolean) = context.store.edit { it[ONBOARDED] = v }

    suspend fun setFilterTag(v: String) = context.store.edit { it[FILTER_TAG] = v }

    suspend fun setRefreshEveryDays(v: Int) = context.store.edit { it[REFRESH_DAYS] = v.coerceIn(0, 365) }

    suspend fun setNoteSort(v: Int) = context.store.edit { it[NOTE_SORT] = v.coerceIn(0, 2) }

    suspend fun setQuizMix(fill: Int, mcq: Int, bool: Int) = context.store.edit {
        it[QUIZ_FILL] = fill.coerceIn(0, 5)
        it[QUIZ_MCQ] = mcq.coerceIn(0, 5)
        it[QUIZ_BOOL] = bool.coerceIn(0, 5)
    }

    /** 出题失败的原因按 noteId 存一条，详情页读它显示；成功时清空。 */
    suspend fun setQuizError(noteId: Long, message: String?) {
        val key = stringPreferencesKey("quiz_err_$noteId")
        context.store.edit { p -> if (message.isNullOrBlank()) p.remove(key) else p[key] = message }
    }

    fun quizError(noteId: Long): Flow<String?> {
        val key = stringPreferencesKey("quiz_err_$noteId")
        return context.store.data.map { it[key] }
    }

    /** 题库里最后一批题生成成功的时间，用来提示「刚更新过」。 */
    suspend fun setQuizGeneratedAt(noteId: Long, at: Long) {
        val key = stringPreferencesKey("quiz_ok_$noteId")
        context.store.edit { it[key] = at.toString() }
    }

    fun quizGeneratedAt(noteId: Long): Flow<Long?> {
        val key = stringPreferencesKey("quiz_ok_$noteId")
        return context.store.data.map { it[key]?.toLongOrNull() }
    }

    private companion object {
        val THEME_MODE = intPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val REVIEW_CAP = intPreferencesKey("review_cap")
        val NEW_CAP = intPreferencesKey("new_cap")
        val API_BASE = stringPreferencesKey("api_base_url")
        val API_MODEL = stringPreferencesKey("api_model")
        val REMIND_ENABLED = booleanPreferencesKey("remind_enabled")
        val REMIND_HOUR = intPreferencesKey("remind_hour")
        val REMIND_MINUTE = intPreferencesKey("remind_minute")
        val CAPSULE = booleanPreferencesKey("capsule_enabled")
        val WRONG_ONLY = booleanPreferencesKey("wrong_only")
        val SPRINT_UNTIL = longPreferencesKey("sprint_until")
        val QUIZ_FILL = intPreferencesKey("quiz_fill")
        val QUIZ_MCQ = intPreferencesKey("quiz_mcq")
        val QUIZ_BOOL = intPreferencesKey("quiz_bool")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val FILTER_TAG = stringPreferencesKey("filter_tag")
        val REFRESH_DAYS = intPreferencesKey("refresh_days")
        val NOTE_SORT = intPreferencesKey("note_sort")
    }
}
