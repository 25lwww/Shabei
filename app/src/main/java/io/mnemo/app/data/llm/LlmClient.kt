package io.mnemo.app.data.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 最小 OpenAI 兼容客户端：一个 POST，一个字符串回包。
 *
 * 不引 OkHttp/Retrofit——只有一个接口调用点，HttpURLConnection 够用，也少一个依赖。
 * 超时给到 90 秒：出题这种长输出在中转上偶尔会拖。
 */
class LlmClient(
    private val config: ApiConfig,
    private val onUsage: (suspend (tokensIn: Int, tokensOut: Int) -> Unit)? = null,
) {

    suspend fun complete(system: String, user: String, maxTokens: Int = 1600): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(config.ready) { "还没配 API（base_url / key / model）" }
                val body = JSONObject().apply {
                    put("model", config.model)
                    put("temperature", 0.4)
                    put("max_tokens", maxTokens)
                    put(
                        "messages",
                        JSONArray().apply {
                            put(JSONObject().put("role", "system").put("content", system))
                            put(JSONObject().put("role", "user").put("content", user))
                        },
                    )
                }.toString()

                val conn = (URL(config.endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 90_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                }
                try {
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val text = stream?.let { s ->
                        BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
                    }.orEmpty()
                    if (code !in 200..299) {
                        error("HTTP $code：${extractError(text)}")
                    }
                    val json = JSONObject(text)
                    json.optJSONObject("usage")?.let { u ->
                        onUsage?.invoke(
                            u.optInt("prompt_tokens", 0),
                            u.optInt("completion_tokens", 0),
                        )
                    }
                    val choices = json.optJSONArray("choices")
                        ?: error("回包里没有 choices")
                    val content = choices.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        ?.trim()
                    if (content.isNullOrBlank()) error("回包内容为空")
                    content
                } finally {
                    conn.disconnect()
                }
            }
        }

    private fun extractError(text: String): String = runCatching {
        JSONObject(text).optJSONObject("error")?.optString("message")
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: text.take(200)

    companion object {

        /**
         * JSON 里 `\f` 是换页符、`\t` 制表、`\b` 退格、`\r` 回车、`\n` 换行。
         * 模型写 LaTeX 时经常只给单反斜杠（`\frac`、`\times`、`\beta`、`\rho`、`\nu`），
         * 于是 `\f` 被 JSON 解析成 U+000C，公式变成 `rac`。
         *
         * 已正确转义的 `\\frac` 由负向断言排除，不会二次破坏。
         */
        /** 根号、`\lim`、`\{` 这些在 JSON 里都是非法转义，一律补一个反斜杠。 */
        private val INVALID_ESCAPE = Regex("""(?<!\\)\\(?![\\/"bfnrtu])""")

        /** 合法但常被 LaTeX 借用的字母（`\frac`/`\times`/`\beta`/`\rho`/`\nu`），后面还跟字母就是命令。 */
        private val LATEX_ESCAPE = Regex("""(?<!\\)\\[bfnrt](?=[A-Za-z])""")

        /** `\u` 后面不是四位十六进制（如 `\underline`）也不是合法转义。 */
        private val BAD_UNICODE = Regex("""(?<!\\)\\u(?![0-9a-fA-F]{4})""")

        fun repairEscapes(json: String): String =
            json.replace(INVALID_ESCAPE, "\\\\")
                .replace(LATEX_ESCAPE) { "\\\\" + it.value.substring(1) }
                .replace(BAD_UNICODE, "\\\\u")

        /** 从可能带 ``` 围栏或前后废话的回包里抠出第一个 JSON 对象/数组。 */
        fun extractJson(raw: String): String {
            val s = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val objStart = s.indexOf('{')
            val arrStart = s.indexOf('[')
            val start = when {
                objStart < 0 -> arrStart
                arrStart < 0 -> objStart
                else -> minOf(objStart, arrStart)
            }
            if (start < 0) return repairEscapes(s)
            val open = s[start]
            val close = if (open == '{') '}' else ']'
            var depth = 0
            var inStr = false
            var esc = false
            for (i in start until s.length) {
                val c = s[i]
                if (inStr) {
                    when {
                        esc -> esc = false
                        c == '\\' -> esc = true
                        c == '"' -> inStr = false
                    }
                } else {
                    when (c) {
                        '"' -> inStr = true
                        open -> depth++
                        close -> {
                            depth--
                            if (depth == 0) return repairEscapes(s.substring(start, i + 1))
                        }
                    }
                }
            }
            return repairEscapes(s.substring(start))
        }
    }
}
