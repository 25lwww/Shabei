package io.mnemo.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.CardState
import io.mnemo.app.data.entity.CheckIn
import io.mnemo.app.data.entity.CoinLedger
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.entity.ReviewLog
import org.json.JSONArray
import org.json.JSONObject

/**
 * 整库导出/导入。JSON 明文，人可读，便于在电脑上手改再导回。
 *
 * 导入是**替换**语义：先清空再写入，保留原 id 以便复习记录还能对上知识点。
 * API Key 不在里面（它加密存在 SharedPreferences），换机后要重填。
 */
object Backup {

    private const val SCHEMA = 1

    suspend fun export(context: Context, container: AppContainer, uri: Uri): Result<Int> = runCatching {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("notes", JSONArray().apply {
            container.noteDao.allOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("title", n.title); put("body", n.body)
                    put("tags", JSONArray(n.tags)); put("source", n.source.name)
                    put("imageUri", n.imageUri ?: JSONObject.NULL)
                    put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
                    put("archived", n.archived); put("marked", n.marked)
                })
            }
        })
        root.put("quizzes", JSONArray().apply {
            container.quizDao.allOnce().forEach { q ->
                put(JSONObject().apply {
                    put("id", q.id); put("noteId", q.noteId); put("type", q.type.name)
                    put("stem", q.stem); put("options", JSONArray(q.options))
                    put("answerIndex", q.answerIndex); put("answerText", q.answerText)
                    put("explanation", q.explanation); put("createdAt", q.createdAt)
                    put("timesServed", q.timesServed); put("timesCorrect", q.timesCorrect)
                    put("lastServedAt", q.lastServedAt); put("disabled", q.disabled)
                })
            }
        })
        root.put("cardStates", JSONArray().apply {
            container.cardStateDao.allOnce().forEach { c ->
                put(JSONObject().apply {
                    put("noteId", c.noteId); put("stability", c.stability); put("difficulty", c.difficulty)
                    put("dueAt", c.dueAt); put("lastReviewAt", c.lastReviewAt); put("reps", c.reps)
                    put("lapses", c.lapses); put("errScore", c.errScore); put("extraReps", c.extraReps)
                    put("consecutiveCorrect", c.consecutiveCorrect); put("suspended", c.suspended)
                })
            }
        })
        root.put("reviewLogs", JSONArray().apply {
            container.reviewLogDao.allOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("noteId", r.noteId)
                    put("quizId", r.quizId ?: JSONObject.NULL); put("at", r.at)
                    put("rating", r.rating.name); put("correct", r.correct)
                    put("latencyMs", r.latencyMs); put("scheduledDays", r.scheduledDays)
                    put("elapsedDays", r.elapsedDays)
                })
            }
        })
        root.put("checkIns", JSONArray().apply {
            container.checkInDao.allOnce().forEach { c ->
                put(JSONObject().apply {
                    put("date", c.date); put("at", c.at); put("coins", c.coins)
                    put("backfill", c.backfill); put("streakAfter", c.streakAfter)
                })
            }
        })
        root.put("coins", JSONArray().apply {
            container.coinDao.allOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("at", c.at); put("delta", c.delta)
                    put("reason", c.reason.name); put("note", c.note)
                })
            }
        })

        val text = root.toString(2)
        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            ?: error("打不开目标文件")
        container.noteDao.allOnce().size
    }

    /** 导入模式。MERGE 保留现有数据，旧 id 全部重编，用映射把子表接回去。 */
    enum class Mode { REPLACE, MERGE }

    suspend fun import(
        context: Context,
        container: AppContainer,
        uri: Uri,
        mode: Mode = Mode.REPLACE,
    ): Result<Int> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: error("读不到文件")
        val root = JSONObject(text)
        require(root.optInt("schema", 0) == SCHEMA) { "备份格式版本不认识（schema=${root.optInt("schema")}）" }

        container.database.withTransaction {
            if (mode == Mode.REPLACE) {
                container.noteDao.deleteAll()
                container.checkInDao.deleteAll()
                container.coinDao.deleteAll()
            }
            val idMap = HashMap<Long, Long>()

            val notes = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notes.length()) {
                val o = notes.getJSONObject(i)
                val newId = container.noteDao.insert(
                    Note(
                        id = o.getLong("id"),
                        title = o.optString("title"),
                        body = o.optString("body"),
                        tags = o.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.getString(it) } }
                            .orEmpty(),
                        source = NoteSource.entries.firstOrNull { it.name == o.optString("source") }
                            ?: NoteSource.IMPORT,
                        imageUri = if (o.isNull("imageUri")) null else o.optString("imageUri"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt"),
                        archived = o.optBoolean("archived"),
                        marked = o.optBoolean("marked"),
                    ),
                )
                idMap[o.getLong("id")] = newId
            }

            val quizzes = root.optJSONArray("quizzes") ?: JSONArray()
            for (i in 0 until quizzes.length()) {
                val o = quizzes.getJSONObject(i)
                if (idMap[o.getLong("noteId")] == null) continue
                container.quizDao.insertAll(
                    listOf(
                        Quiz(
                            id = if (mode == Mode.REPLACE) o.getLong("id") else 0L,
                            noteId = idMap[o.getLong("noteId")]!!,
                            type = QuizType.entries.firstOrNull { it.name == o.optString("type") }
                                ?: QuizType.FILL,
                            stem = o.optString("stem"),
                            options = o.optJSONArray("options")?.let { a ->
                                (0 until a.length()).map { a.getString(it) }
                            }.orEmpty(),
                            answerIndex = o.optInt("answerIndex", -1),
                            answerText = o.optString("answerText"),
                            explanation = o.optString("explanation"),
                            createdAt = o.optLong("createdAt"),
                            timesServed = o.optInt("timesServed"),
                            timesCorrect = o.optInt("timesCorrect"),
                            lastServedAt = o.optLong("lastServedAt"),
                            disabled = o.optBoolean("disabled"),
                        ),
                    ),
                )
            }

            val states = root.optJSONArray("cardStates") ?: JSONArray()
            for (i in 0 until states.length()) {
                val o = states.getJSONObject(i)
                if (idMap[o.getLong("noteId")] == null) continue
                container.cardStateDao.upsert(
                    CardState(
                        noteId = idMap[o.getLong("noteId")]!!,
                        stability = o.optDouble("stability"),
                        difficulty = o.optDouble("difficulty"),
                        dueAt = o.optLong("dueAt"),
                        lastReviewAt = o.optLong("lastReviewAt"),
                        reps = o.optInt("reps"),
                        lapses = o.optInt("lapses"),
                        errScore = o.optDouble("errScore"),
                        extraReps = o.optInt("extraReps"),
                        consecutiveCorrect = o.optInt("consecutiveCorrect"),
                        suspended = o.optBoolean("suspended"),
                    ),
                )
            }

            val logs = root.optJSONArray("reviewLogs") ?: JSONArray()
            for (i in 0 until logs.length()) {
                val o = logs.getJSONObject(i)
                if (idMap[o.getLong("noteId")] == null) continue
                container.reviewLogDao.insert(
                    ReviewLog(
                        id = if (mode == Mode.REPLACE) o.getLong("id") else 0L,
                        noteId = idMap[o.getLong("noteId")]!!,
                        quizId = if (o.isNull("quizId")) null else o.optLong("quizId"),
                        at = o.optLong("at"),
                        rating = Rating.entries.firstOrNull { it.name == o.optString("rating") }
                            ?: Rating.GOOD,
                        correct = o.optBoolean("correct"),
                        latencyMs = o.optLong("latencyMs"),
                        scheduledDays = o.optDouble("scheduledDays"),
                        elapsedDays = o.optDouble("elapsedDays"),
                    ),
                )
            }

            val checks = root.optJSONArray("checkIns") ?: JSONArray()
            for (i in 0 until checks.length()) {
                val o = checks.getJSONObject(i)
                container.checkInDao.insert(
                    CheckIn(
                        date = o.getString("date"),
                        at = o.optLong("at"),
                        coins = o.optInt("coins"),
                        backfill = o.optBoolean("backfill"),
                        streakAfter = o.optInt("streakAfter"),
                    ),
                )
            }

            val coins = root.optJSONArray("coins") ?: JSONArray()
            for (i in 0 until coins.length()) {
                val o = coins.getJSONObject(i)
                container.coinDao.insert(
                    CoinLedger(
                        id = o.getLong("id"),
                        at = o.optLong("at"),
                        delta = o.optInt("delta"),
                        reason = CoinReason.entries.firstOrNull { it.name == o.optString("reason") }
                            ?: CoinReason.ADJUST,
                        note = o.optString("note"),
                    ),
                )
            }
        }
        root.optJSONArray("notes")?.length() ?: 0
    }
}
