package io.mnemo.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.usageStore by preferencesDataStore("mnemo_usage")

data class Usage(
    val calls: Long = 0,
    val tokensIn: Long = 0,
    val tokensOut: Long = 0,
) {
    /** 粗估成本，单价按百万 token 计（默认取常见国产中转的量级，可在设置里改常量）。 */
    fun estimatedCostCny(priceInPerM: Double = 1.0, priceOutPerM: Double = 2.0): Double =
        tokensIn / 1_000_000.0 * priceInPerM + tokensOut / 1_000_000.0 * priceOutPerM
}

/**
 * 模型调用的用量累计。只记次数与 token，不记内容——排查「为什么这个月花了这么多」够用，
 * 也不会把知识点留在第二个地方。
 */
class UsageStore(private val context: Context) {

    val usage: Flow<Usage> = context.usageStore.data.map { p ->
        Usage(
            calls = p[CALLS] ?: 0,
            tokensIn = p[TOK_IN] ?: 0,
            tokensOut = p[TOK_OUT] ?: 0,
        )
    }

    suspend fun record(tokensIn: Int, tokensOut: Int) {
        context.usageStore.edit { p ->
            p[CALLS] = (p[CALLS] ?: 0) + 1
            p[TOK_IN] = (p[TOK_IN] ?: 0) + tokensIn.coerceAtLeast(0)
            p[TOK_OUT] = (p[TOK_OUT] ?: 0) + tokensOut.coerceAtLeast(0)
        }
    }

    suspend fun reset() = context.usageStore.edit { it.clear() }

    private companion object {
        val CALLS = longPreferencesKey("calls")
        val TOK_IN = longPreferencesKey("tok_in")
        val TOK_OUT = longPreferencesKey("tok_out")
    }
}
