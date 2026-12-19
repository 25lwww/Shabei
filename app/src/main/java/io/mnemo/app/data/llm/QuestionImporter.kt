package io.mnemo.app.data.llm

import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.NoteSource
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.util.Latex
import org.json.JSONObject

data class ParsedQuestion(
    val type: QuizType,
    val stem: String,
    val options: List<String> = emptyList(),
    val answerIndex: Int = -1,
    val answerText: String = "",
    val explanation: String = "",
    val knowledgeTitle: String,
    var knowledgeTags: List<String> = emptyList(),
    val knowledgeBody: String = "",
) {
    /** 目标知识点在库里已存在时，落库阶段会填上。 */
    var targetNoteId: Long = 0
    var existing: Boolean = false
}

data class CommitReport(val notesCreated: Int, val quizzesAdded: Int, val reuse: Int)

/**
 * 把「一堆现成的题」灌进库：先让模型把每题拆成结构化题目 + 它要考的知识点，
 * 再由本地把知识点对到已有条目上——**有就追加题，没有才新建知识点**。
 *
 * 从来只追加，不覆盖任何已有题目或正文。
 */
class QuestionImporter(private val container: AppContainer) {

    suspend fun parse(raw: String, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): Result<List<ParsedQuestion>> =
        runCatching {
            val text = raw.trim()
            require(text.isNotEmpty()) { "没有可解析的内容" }
            val cfg = container.apiConfigStore.load()
            require(cfg.ready) { "还没配 API（设置 → 模型）" }
            val client = container.llmClient(cfg)

            val chunks = chunk(text)
            val out = ArrayList<ParsedQuestion>()
            var lastError: String? = null

            chunks.forEachIndexed { index, part ->
                onProgress(index, chunks.size)
                val res = runCatching {
                    client.complete(SYSTEM, user(part, index, chunks.size), maxTokens = 2600).getOrThrow()
                }
                res.onFailure { lastError = it.message }
                    .onSuccess { body -> out += parseChunk(body) }
            }
            onProgress(chunks.size, chunks.size)
            require(out.isNotEmpty()) { lastError ?: "没解析出题（模型返回格式不对）" }
            out
        }

    private fun parseChunk(raw: String): List<ParsedQuestion> {
        val json = runCatching { JSONObject(LlmClient.extractJson(raw)) }.getOrNull() ?: return emptyList()
        val arr = json.optJSONArray("questions") ?: return emptyList()
        val out = ArrayList<ParsedQuestion>(arr.length())
        for (i in 0 until arr.length()) {
            runCatching { parseOne(arr.optJSONObject(i) ?: return@runCatching).let(out::add) }
        }
        return out
    }

    private fun parseOne(o: JSONObject): ParsedQuestion {
        val stem = o.optString("stem").trim()
        require(stem.isNotEmpty()) { "空题干" }
        val type = when (o.optString("type").uppercase()) {
            "MCQ", "CHOICE" -> QuizType.MCQ
            "BOOL", "TRUE_FALSE" -> QuizType.BOOL
            else -> QuizType.FILL
        }
        val explanation = o.optString("explanation").trim()

        val k = o.optJSONObject("knowledge")
        val title = k?.optString("title")?.trim().orEmpty().ifBlank { stem.take(12) }
        val tags = k?.optJSONArray("tags")?.let { a ->
            (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
        }.orEmpty()
        val knowledgeBody = k?.optString("body")?.trim().orEmpty()

        return when (type) {
            QuizType.MCQ -> {
                val arr = o.optJSONArray("options") ?: error("没有选项")
                val raw1 = (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
                val answerRaw = raw1.getOrNull(o.optInt("answerIndex", -1)) ?: error("答案越界")
                val opts = raw1.filterIndexed { i, v ->
                    i == o.optInt("answerIndex", -1) || (v != answerRaw && raw1.indexOf(v) == i)
                }
                require(opts.size >= 2) { "选项不足" }
                val idx = opts.indexOf(answerRaw)
                require(idx >= 0) { "答案不在选项里" }
                ParsedQuestion(type, stem, opts, idx, explanation = explanation,
                    knowledgeTitle = title, knowledgeTags = tags, knowledgeBody = knowledgeBody)
            }
            QuizType.BOOL -> ParsedQuestion(
                type, stem,
                answerText = if (o.optBoolean("answer")) "true" else "false",
                explanation = explanation,
                knowledgeTitle = title, knowledgeTags = tags, knowledgeBody = knowledgeBody,
            )
            QuizType.FILL -> {
                val ans = Latex.toPlain(o.optString("answer").trim())
                require(ans.isNotEmpty()) { "空答案" }
                ParsedQuestion(type, stem, answerText = ans, explanation = explanation,
                    knowledgeTitle = title, knowledgeTags = tags, knowledgeBody = knowledgeBody)
            }
        }
    }

    /** 预览阶段先算好每题归到哪个知识点，界面上直接显示「已有 / 新建」。 */
    suspend fun resolveTargets(items: List<ParsedQuestion>) {
        val notes = container.noteDao.allOnce()
        val cache = HashMap<String, Pair<Long, Boolean>>()
        items.forEach { item ->
            val key = normalize(item.knowledgeTitle)
            val hit = cache[key] ?: run {
                val found = notes.firstOrNull {
                    val t = normalize(it.title)
                    t.isNotEmpty() && (t == key || t.contains(key) || key.contains(t))
                }
                val v = if (found != null) found.id to true else 0L to false
                cache[key] = v
                v
            }
            item.targetNoteId = hit.first
            item.existing = hit.second
        }
    }

    /** 落库：新建知识点（如果没有匹配）、追加题目。全程一个事务。 */
    suspend fun commit(items: List<ParsedQuestion>): CommitReport = container.database.withTransaction {
        var created = 0
        var added = 0
        var reuse = 0
        items.forEach { item ->
            val noteId = if (item.targetNoteId > 0) {
                reuse++
                item.targetNoteId
            } else {
                created++
                container.noteDao.insert(
                    Note(
                        title = item.knowledgeTitle,
                        body = item.knowledgeBody.ifBlank { item.knowledgeTitle },
                        tags = item.knowledgeTags,
                        source = NoteSource.IMPORT,
                    ),
                )
            }
            container.quizDao.insertAll(
                listOf(
                    Quiz(
                        noteId = noteId,
                        type = item.type,
                        stem = item.stem,
                        options = item.options,
                        answerIndex = item.answerIndex,
                        answerText = item.answerText,
                        explanation = item.explanation,
                    ),
                ),
            )
            added++
        }
        CommitReport(created, added, reuse)
    }

    private fun normalize(s: String) = s.replace(Regex("[\\s\\p{Punct}，。、；：「」（）]"), "").lowercase()

    private fun chunk(text: String, limit: Int = 2400): List<String> {
        if (text.length <= limit) return listOf(text)
        val out = ArrayList<String>()
        val sb = StringBuilder()
        text.split('\n').forEach { line ->
            if (sb.length + line.length + 1 > limit && sb.isNotEmpty()) {
                out += sb.toString(); sb.clear()
            }
            if (line.length > limit) {
                var rest = line
                while (rest.length > limit) { out += rest.take(limit); rest = rest.drop(limit) }
                sb.append(rest).append('\n')
            } else sb.append(line).append('\n')
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }

    private fun user(part: String, index: Int, total: Int) = buildString {
        append("题目材料第 ${index + 1}/$total 段：\n---\n")
        append(part)
        append("\n---")
    }

    private companion object {
        val SYSTEM = """
你是题库整理员。用户会给一段题目材料（可能含题干、选项、标注的正确答案、答案解析）。

逐题输出 JSON，只输出 {"questions":[…]}，不要围栏和解释。

每题字段：
- type：MCQ（单选）/ BOOL（判断）/ FILL（填空）。材料写明「对/错」「√/×」的按 BOOL。
- stem：题干原文（去掉「（ ）」「正确答案：」这类标注）
- options + answerIndex：仅 MCQ
- answer：仅 FILL，**纯文本**（不要 ${'$'}、不要反斜杠命令，能直接敲出来）
- answer：仅 BOOL，用 true / false
- explanation：材料里有解析就照抄要点，没有就自己写一句为什么
- knowledge：{ "title": 必考点的简短名词短语（≤12 字，如「switch 的 break 语义」）, "tags": ["所属学科/章节"], "body": 这个知识点要背的 1–3 句（含关键结论） }

材料没给答案时按你的判断给出，不要留空。
题干里的向量写 `\vec{B}`、单位向量写 `\hat{n}`，不要写 `B^{{→}}` / `n^{{^}}`。
        """.trimIndent()
    }
}
