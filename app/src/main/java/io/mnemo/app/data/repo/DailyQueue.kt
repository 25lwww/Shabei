package io.mnemo.app.data.repo

import io.mnemo.app.AppContainer

data class QueueItem(
    val noteId: Long,
    val title: String,
    val body: String,
    val tags: List<String>,
    val isNew: Boolean,
    val errScore: Double,
    val lapses: Int = 0,
)

/**
 * 今日队列：到期的按错误权重排在前，新卡按创建时间补，最后交错成一条流水。
 *
 * 硬上限在 [build] 里截断，超出的不进队列——这是"不追债"的实现点：没进队列的卡
 * 只是 dueAt 还留在过去，明天自然再到期，界面上不出现累计数字。
 */
object DailyQueue {

    private const val CANDIDATE_HEADROOM = 6
    private const val INTERLEAVE_EVERY = 3

    suspend fun build(
        container: AppContainer,
        reviewCap: Int,
        newCap: Int,
        wrongOnly: Boolean = false,
        tag: String? = null,
        now: Long = System.currentTimeMillis(),
    ): List<QueueItem> {
        val raw = container.cardStateDao.pickDue(now, reviewCap * CANDIDATE_HEADROOM)
        val dueStates = if (wrongOnly) raw.filter { it.errScore >= 0.4 } else raw
        val notes = container.noteDao.notesByIds(dueStates.map { it.noteId }).associateBy { it.id }

        val dueItems = dueStates.mapNotNull { st ->
            val n = notes[st.noteId] ?: return@mapNotNull null
            if (n.archived) return@mapNotNull null
            if (tag != null && tag !in n.tags) return@mapNotNull null
            QueueItem(n.id, n.title, n.body, n.tags, isNew = false, errScore = st.errScore, lapses = st.lapses)
        }.take(reviewCap)

        val newItems = if (newCap <= 0 || wrongOnly) emptyList() else {
            val ids = container.noteDao.newNoteIds(newCap)
            container.noteDao.notesByIds(ids).sortedBy { it.createdAt }
                .filter { tag == null || tag in it.tags }
                .map { QueueItem(it.id, it.title, it.body, it.tags, isNew = true, errScore = 0.0) }
                .take(newCap)
        }

        return spreadSameTag(interleave(dueItems, newItems))
    }

    /**
     * 冲刺队列：该类别下**全部**在用知识点，不管到期与否、学过没学过。
     * 冲刺只做练习，不写调度（由 ReviewViewModel 保证），所以这里不按 due 过滤。
     */
    suspend fun buildSprint(
        container: AppContainer,
        tag: String? = null,
        limit: Int = 300,
    ): List<QueueItem> {
        val notes = container.noteDao.allOnce()
            .filter { !it.archived && (tag == null || tag in it.tags) }
        val states = notes.mapNotNull { container.cardStateDao.get(it.id) }.associateBy { it.noteId }
        return notes.map { n ->
            val st = states[n.id]
            QueueItem(
                noteId = n.id,
                title = n.title,
                body = n.body,
                tags = n.tags,
                isNew = (st?.reps ?: 0) == 0,
                errScore = st?.errScore ?: 0.0,
                lapses = st?.lapses ?: 0,
            )
        }.sortedByDescending { it.errScore }.take(limit)
    }

    /**
     * 相邻两张标签相同的卡往后挪——交错练习（interleaving）比同主题连着做记得更牢。
     * 只在后面 5 个位置里找不同标签的换，不做全量排序，代价恒定。
     */
    internal fun spreadSameTag(items: List<QueueItem>): List<QueueItem> {
        if (items.size < 3) return items
        val out = items.toMutableList()
        for (i in 0 until out.size - 1) {
            val a = out[i].tags.firstOrNull() ?: continue
            val b = out[i + 1]
            if (b.tags.firstOrNull() != a) continue
            val swapAt = (i + 2 until minOf(i + 7, out.size))
                .firstOrNull { out[it].tags.firstOrNull() != a } ?: continue
            out[i + 1] = out[swapAt].also { out[swapAt] = b }
        }
        return out
    }

    /**
     * 每 3 张到期卡后插 1 张新卡，让新东西不至于被排在最后；
     * 任一侧取完后直接接另一侧剩下的。
     */
    internal fun interleave(due: List<QueueItem>, fresh: List<QueueItem>): List<QueueItem> {
        if (due.isEmpty()) return fresh
        if (fresh.isEmpty()) return due
        val out = ArrayList<QueueItem>(due.size + fresh.size)
        var f = 0
        due.forEachIndexed { i, item ->
            out += item
            if ((i + 1) % INTERLEAVE_EVERY == 0 && f < fresh.size) out += fresh[f++]
        }
        while (f < fresh.size) out += fresh[f++]
        return out
    }
}
