package io.mnemo.app.data.llm

import io.mnemo.app.data.QuizType
import io.mnemo.app.util.Latex
import org.json.JSONObject

data class SplitQuestion(
    val type: QuizType,
    val stem: String,
    val options: List<String> = emptyList(),
    val answerIndex: Int = -1,
    val answerText: String = "",
    val explanation: String = "",
)

data class SplitNote(
    val title: String = "",
    val tags: List<String> = emptyList(),
    val body: String,
    val questions: List<SplitQuestion> = emptyList(),
)

/**
 * 把一整段材料拆成多条知识点，同时把伪公式规范成 LaTeX 并配题。
 *
 * 两个已踩过的坑，这里都是结构性的解法：
 *
 * 1. **输出被 max_tokens 截断**：一次要十来条带 LaTeX 的题，轻松超过 3000 token，
 *    JSON 会在字符串中间断掉。所以按 2200 字切块、每块单独请求、每块只出 1–3 条，
 *    单次输出短到几乎不可能被截。
 * 2. **截断后整批报废**：即使某块还是被截，[parseLenient] 会按平衡花括号逐个抠出完整对象，
 *    只丢最后那个半截的，前面的照收。
 */
class NoteSplitter(private val client: LlmClient) {

    suspend fun split(
        raw: String,
        hintTags: List<String>,
        mix: String = "",
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<List<SplitNote>> = runCatching {
        val body = raw.trim()
        require(body.isNotEmpty()) { "没有可拆分的内容" }

        val chunks = chunk(body)
        val out = ArrayList<SplitNote>()
        var failures = 0
        var lastError: String? = null

        chunks.forEachIndexed { index, chunk ->
            onProgress(index, chunks.size)
            val result = runCatching {
                client.complete(system(), user(chunk, hintTags, index, chunks.size, mix), maxTokens = 3000)
                    .getOrThrow()
            }
            val text = result.getOrElse { e ->
                failures++
                lastError = e.message
                null
            } ?: return@forEachIndexed

            var notes = parseLenient(text)
            // 一段只出一个知识点通常是模型合并了；再要一次更细的
            if (notes.size < 4 && chunk.length > 300) {
                runCatching {
                    // complete 本身返回 Result，这里 unwrap 一次，否则会套成 Result<Result<String>>
                    client.complete(system(), user(chunk, hintTags, index, chunks.size, mix, force = true), maxTokens = 3000)
                        .getOrThrow()
                }.onSuccess { retryText ->
                    val retry = parseLenient(retryText)
                    if (retry.size > notes.size) notes = retry
                }
            }
            if (notes.isEmpty()) {
                failures++
            } else {
                out += notes
            }
        }
        onProgress(chunks.size, chunks.size)

        require(out.isNotEmpty()) {
            when {
                failures >= chunks.size && lastError != null -> "全部 $chunks.size 块都没拆成：$lastError"
                else -> "没拆出可用的知识点（模型返回格式不对，可再试一次）"
            }
        }
        dedupe(out).take(80)
    }

    /**
     * 容错解析：先试整体；不行就按平衡花括号逐个抠对象，坏的跳过。
     * 这样"最后一条被截断"只损失一条，而不是整批。
     */
    internal fun parseLenient(raw: String): List<SplitNote> {
        val text = LlmClient.extractJson(raw)
        runCatching { return parseWhole(JSONObject(text)) }

        val out = ArrayList<SplitNote>()
        forEachBalancedObject(text) { objText ->
            runCatching { out += parseNote(JSONObject(objText)) }
        }
        return out.filter { it.body.isNotBlank() }
    }

    private fun parseWhole(json: JSONObject): List<SplitNote> {
        val arr = json.optJSONArray("notes") ?: error("no notes")
        val out = ArrayList<SplitNote>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            runCatching { out += parseNote(o) }
        }
        if (out.isEmpty()) error("empty")
        return out
    }

    private fun parseNote(o: JSONObject): SplitNote {
        val body = normalizeMath(o.optString("body").trim())
        require(body.isNotEmpty()) { "empty body" }
        val title = o.optString("title").trim()
        val tags = o.optJSONArray("tags")?.let { a ->
            (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
        }.orEmpty()

        val questions = ArrayList<SplitQuestion>()
        val qs = o.optJSONArray("questions")
        if (qs != null) {
            for (k in 0 until qs.length()) {
                val q = qs.optJSONObject(k) ?: continue
                runCatching { parseQuestion(q)?.let { questions += it } }
            }
        }
        return SplitNote(title = title, tags = tags, body = body, questions = questions.take(3))
    }

    private fun parseQuestion(q: JSONObject): SplitQuestion? {
        val type = when (q.optString("type").uppercase()) {
            "FILL", "BLANK" -> QuizType.FILL
            "MCQ", "CHOICE" -> QuizType.MCQ
            "BOOL", "TRUE_FALSE" -> QuizType.BOOL
            else -> return null
        }
        val stem = normalizeMath(q.optString("stem").trim())
        if (stem.isEmpty()) return null
        val explanation = q.optString("explanation").trim()
        return when (type) {
            QuizType.MCQ -> {
                val opts = q.optJSONArray("options") ?: return null
                val list = (0 until opts.length()).map { opts.optString(it).trim() }.filter { it.isNotEmpty() }
                val idx = q.optInt("answerIndex", -1)
                if (list.size < 2 || idx !in list.indices) null
                else SplitQuestion(type, stem, list.map(::plain), idx, "", explanation)
            }
            QuizType.FILL -> {
                val ans = normalizeMath(q.optString("answer").trim())
                val plainAns = plain(ans)
                if (plainAns.isEmpty()) null else SplitQuestion(type, stem, answerText = plainAns, explanation = explanation)
            }
            QuizType.BOOL -> {
                if (!q.has("answer")) null
                else SplitQuestion(
                    type, stem,
                    answerText = if (q.optBoolean("answer")) "true" else "false",
                    explanation = explanation,
                )
            }
        }
    }

    /** 扫出所有"括号配平"的 {...}，字符串里的花括号不算。 */
    private inline fun forEachBalancedObject(text: String, action: (String) -> Unit) {
        var i = 0
        while (i < text.length) {
            if (text[i] != '{') { i++; continue }
            val start = i
            var depth = 0
            var inStr = false
            var esc = false
            var closed = false
            while (i < text.length) {
                val c = text[i]
                if (inStr) {
                    when {
                        esc -> esc = false
                        c == '\\' -> esc = true
                        c == '"' -> inStr = false
                    }
                } else {
                    when (c) {
                        '"' -> inStr = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) { closed = true; break }
                        }
                    }
                }
                i++
            }
            if (closed) action(text.substring(start, i + 1))
            i++
        }
    }

    /**
     * 按段落边界切块，尽量不超过 [limit] 字；单段超长就硬切。
     * 留一点重叠不必要——知识点本来就是段落级的。
     */
    internal fun chunk(text: String, limit: Int = 900): List<String> {
        if (text.length <= limit) return listOf(text)
        val out = ArrayList<String>()
        val cur = StringBuilder()
        text.split('\n').forEach { line ->
            if (cur.length + line.length + 1 > limit && cur.isNotEmpty()) {
                out += cur.toString()
                cur.clear()
            }
            if (line.length > limit) {
                var rest = line
                while (rest.length > limit) {
                    out += rest.take(limit)
                    rest = rest.drop(limit)
                }
                cur.append(rest).append('\n')
            } else {
                cur.append(line).append('\n')
            }
        }
        if (cur.isNotBlank()) out += cur.toString()
        return out
    }

    private fun dedupe(notes: List<SplitNote>): List<SplitNote> {
        val seen = HashSet<String>()
        return notes.filter {
            val key = it.title + "|" + it.body.take(40)
            seen.add(key)
        }
    }

    /** 答案/选项落成纯文本，实现集中在 [Latex.toPlain]。 */
    internal fun plain(s: String): String = Latex.toPlain(s)

    /** 兜底修复集中在 [Latex.normalizeMath]。 */
    internal fun normalizeMath(s: String): String = Latex.normalizeMath(s)

    private fun system(): String = """
你是数学/物理教材的整理员。把用户给的**这一小段**材料按【独立考点】逐条拆开，并为每条出题。

拆法（最重要，先看这个）：
1. 材料里**每一行、每个小标题、每个编号下的一条**都算一个独立知识点，一行一条，**不许合并同类项**。
2. 看到「一、二、三、」这类大标题时，它只是分类——把它下面的每个考点各自拆出来，大标题写进 tags。
3. 看到「⚠️ 易错」列表时，每条易错点各自成条。
4. 一条正文只讲这一个考点，控制在 1–4 行。
5. 目标是让条数接近材料里独立考点的数量：宁可多拆，不可少拆。
6. 这一段里通常能拆出 4–10 条；只有整段确实只有一句话时才允许少于 4 条。

题目要求：
7. 每条只出 1 道题，优先填空。题干空位写 `___`。
8. **题干用 LaTeX**（行内 ${'$'}…${'$'}）：`lim(x→0)` → `\lim_{x\to 0}`，`a / b` → `\frac{a}{b}`，`x^2`、`xˣ` → `x^{2}`、`x^{x}`，`√x` → `\sqrt{x}`，`sin x` → `\sin x`，`□` 原样放在公式里。
9. **答案用纯文本**（不要 ${'$'}、不要反斜杠）：`1`、`e`、`a/b`、`x^n`。
10. 向量写 `\vec{B}`，单位向量写 `\hat{n}`，不要写成 `B^{{→}}` / `n^{{^}}`。
10. 答案要能从该条正文直接找到。
11. 只输出 JSON，不要围栏、不要解释，**务必把 JSON 收尾完整**。

JSON 形状：
{"notes":[{"title":"简短标题","tags":["高等数学"],"body":"…${'$'}…${'$'}…","questions":[
 {"type":"FILL","stem":"…___…","answer":"…","explanation":"为什么"}]}]}
    """.trimIndent()

    private fun user(
        body: String,
        hintTags: List<String>,
        index: Int,
        total: Int,
        mix: String,
        force: Boolean = false,
    ): String = buildString {
        if (force) append("上一遍拆得太粗，这一遍请把每个独立考点都单独拆成一条。\n\n")
        if (mix.isNotBlank()) {
            append("题型配比：")
            append(mix)
            append("\n\n")
        }
        if (hintTags.isNotEmpty()) {
            append("已有标签：")
            append(hintTags.joinToString("、"))
            append("\n\n")
        }
        append("材料第 ${index + 1}/$total 段：\n---\n")
        append(body)
        append("\n---")
    }
}
