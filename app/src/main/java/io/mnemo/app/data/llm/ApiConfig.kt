package io.mnemo.app.data.llm

import android.content.Context
import io.mnemo.app.data.SettingsStore
import io.mnemo.app.util.AppKeys
import io.mnemo.app.util.SecureStore
import kotlinx.coroutines.flow.first

data class ApiConfig(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
) {
    val ready: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    /** 容错：允许用户只填到 `/v1`，也允许填完整的 `/v1/chat/completions`。 */
    val endpoint: String
        get() {
            val b = baseUrl.trimEnd('/')
            return when {
                b.endsWith("/chat/completions") -> b
                b.endsWith("/v1") -> "$b/chat/completions"
                else -> "$b/v1/chat/completions"
            }
        }

    companion object {
        const val DEFAULT_BASE = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}

/**
 * 三处读法：key 在 Keystore 加密的 SecureStore 里，baseUrl/model 在 DataStore 里。
 * 组装出来的 [ApiConfig] 只在内存里活着，不落盘。
 */
class ApiConfigStore(
    private val secure: SecureStore,
    private val settings: SettingsStore,
    private val context: Context,
) {
    suspend fun load(): ApiConfig {
        val s = settings.settings.first()
        return ApiConfig(
            baseUrl = s.apiBaseUrl,
            apiKey = secure.get(AppKeys.LLM_API_KEY).orEmpty(),
            model = s.apiModel,
        )
    }

    suspend fun save(baseUrl: String, apiKey: String, model: String) {
        settings.setApiBaseUrl(baseUrl)
        settings.setApiModel(model)
        if (apiKey.isNotBlank()) secure.put(AppKeys.LLM_API_KEY, apiKey)
    }

    fun cachedKey(): String = secure.get(AppKeys.LLM_API_KEY).orEmpty()
}
