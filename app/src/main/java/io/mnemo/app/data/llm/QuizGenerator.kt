package io.mnemo.app.data.llm

import androidx.room.withTransaction
import io.mnemo.app.util.Latex
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Quiz
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * 让模型针对一条知识点出 3–5 道题，校验后落库。
 *
 * 落库前先把这条知识点旧题全禁用（`disableAllFor`），避免笔记改过之后旧题还带着错答案；
 * 旧记录留着不删，历史 review_log 里的 quizId 仍然指得到。
 */
class QuizGenerator(private val container: AppContainer) {

    suspend fun generateFor(noteId: Long, append: Boolean = false): Result<Int> = runCatching {
        val note = container.noteDao.getById(noteId) ?: error("知识点不存在")
        val body = note.body.trim()
        require(body.isNotEmpty()) { "正文为空" }

        val config = container.apiConfigStore.load()
        require(config.ready) { "还没配 API" }

        val client = container.llmClient(config)
        val mix = container.settingsStore.settings.first()
        // 不出选择题就不用扫同标签，省一次全表
        val siblings = if (mix.quizMcq > 0) confusable(note.id, note.tags) else emptyList()
        val raw = client
            .complete(SYSTEM, userPrompt(body, mix.quizFill, mix.quizMcq, mix.quizBool, siblings), maxTokens = 1500)
            .getOrThrow()
        val questions = parse(raw)

        container.database.withTransaction {
            // append 模式是「补充」，旧题照留；默认模式视为重出，旧题整批禁用
            if (!append) container.quizDao.disableAllFor(noteId)
            container.quizDao.insertAll(questions.map { it.copy(noteId = noteId) })
        }
        questions.size
    }

    private fun parse(raw: String): List<Quiz> {
        val json = JSONObject(LlmClient.extractJson(raw))
        val arr = json.optJSONArray("questions") ?: JSONArray()
        val out = ArrayList<Quiz>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val type = when (o.optString("type").uppercase()) {
                "FILL", "BLANK", "填空" -> QuizType.FILL
                "MCQ", "CHOICE", "选择" -> QuizType.MCQ
                "BOOL", "TRUE_FALSE", "判断" -> QuizType.BOOL
                else -> continue
            }
            val stem = o.optString("stem").trim()
            if (stem.isEmpty()) continue
            val explanation = o.optString("explanation").trim()

            when (type) {
                QuizType.MCQ -> {
                    val opts = o.optJSONArray("options") ?: continue
                    val raw1 = (0 until opts.length()).map { opts.optString(it).trim() }.filter { it.isNotEmpty() }
                    val answerRaw = raw1.getOrNull(o.optInt("answerIndex", -1)) ?: continue
                    // 去掉与答案完全相同的干扰项，再按文本去重
                    val list = raw1.filterIndexed { i, v ->
                        i == o.optInt("answerIndex", -1) ||
                            (v != answerRaw && raw1.indexOf(v) == i)
                    }
                    if (list.size < 2) continue
                    val idx = list.indexOf(answerRaw).takeIf { it >= 0 } ?: continue
                    out += Quiz(noteId = 0L, type = type, stem = stem, options = list, answerIndex = idx, explanation = explanation)
                }
                QuizType.FILL -> {
                    // 模型经常把答案写成 $\frac12$；用户没有公式输入法，落库前必须降级
                    val ans = Latex.toPlain(o.optString("answer").trim())
                    if (ans.isEmpty()) continue
                    out += Quiz(noteId = 0L, type = type, stem = stem, answerText = ans, explanation = explanation)
                }
                QuizType.BOOL -> {
                    if (!o.has("answer")) continue
                    val ans = o.optBoolean("answer")
                    out += Quiz(noteId = 0L, type = type, stem = stem, answerText = if (ans) "true" else "false", explanation = explanation)
                }
            }
        }
        require(out.isNotEmpty()) { "回包里没有能用的题" }
        return out.take(5)
    }

    /**
     * 易混来源：同第一个标签下的其他知识点。选择题干扰项优先从这里取材——
     * 「记混」比「不会」更常见，随机编的数靠排除法就能蒙过去。
     */
    private suspend fun confusable(noteId: Long, tags: List<String>): List<String> {
        val tag = tags.firstOrNull() ?: return emptyList()
        return container.noteDao.allOnce()
            .asSequence()
            .filter { it.id != noteId && !it.archived && it.tags.contains(tag) }
            .take(3)
            .map { n ->
                val head = n.title.ifBlank { n.body.take(24) }
                "- $head ｜ ${n.body.replace('\n', ' ').take(90)}"
            }
            .toList()
    }

    private fun userPrompt(
        body: String,
        fill: Int,
        mcq: Int,
        bool: Int,
        siblings: List<String>,
    ): String = """
题型配比：填空 $fill 道、四选一 $mcq 道、判断 $bool 道（某项为 0 就不出）。
${if (siblings.isEmpty()) "" else "易混来源（干扰项优先从这里取材，别直接抄成答案）：\n" + siblings.joinToString("\n") + "\n"}

知识点原文：
---
${body.take(3000)}
---

按下面的要求出题，只输出 JSON，不要解释：
1. 共 3–5 题，其中至少 1 道填空、1 道四选一、1 道判断。
2. 题干里必须保留原文的关键条件，答案必须能在原文里找到依据，不许引入原文没有的值。
3. 数学与公式照原文的写法用 ${'$'}…${'$'} 包住；代码用反引号。
4. 选择题的干扰项要似是而非，答案位置随机，不要总是第一个。
5. 题干用 ___ 表示空，不要在题干里漏答案。
6. 向量写 `\vec{B}`，单位向量写 `\hat{n}`，不要写 `B^{{→}}` / `n^{{^}}`（后者 ^ 后空着会渲染失败）。

JSON 形状：
{"questions":[
 {"type":"FILL","stem":"…___…","answer":"…","explanation":"为什么"},
 {"type":"MCQ","stem":"…","options":["A","B","C","D"],"answerIndex":2,"explanation":"为什么"},
 {"type":"BOOL","stem":"…","answer":true,"explanation":"为什么"}
]}
    """.trimIndent()

    private companion object {
        val SYSTEM = """
你是命题助教。只根据用户给的知识点原文出题，输出严格 JSON（无 Markdown 围栏、无前后话）。
题要短、能独立作答、覆盖原文的关键点；答案唯一且确定。
        """.trimIndent()
    }
}
