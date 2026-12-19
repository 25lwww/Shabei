package io.mnemo.app.data.repo

import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.CardState
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.entity.Quiz

/** 删除前的快照。撤销就是把这几张表原样写回去。 */
data class DeletedNote(
    val note: Note,
    val quizzes: List<Quiz>,
    val cardState: CardState?,
)

/**
 * 删除知识点并保留可撤销快照。
 *
 * 外键是 CASCADE，删 note 会连带删 quizzes / card_states / review_logs；
 * 复习流水丢了就算了，但题目和调度状态要能回来——不然后悔药等于重录。
 */
class NoteDeleter(private val container: AppContainer) {

    suspend fun captureAndDelete(noteId: Long): DeletedNote? {
        val note = container.noteDao.getById(noteId) ?: return null
        val quizzes = container.quizDao.allOnce().filter { it.noteId == noteId }
        val card = container.cardStateDao.get(noteId)
        container.database.withTransaction { container.noteDao.delete(note) }
        return DeletedNote(note, quizzes, card)
    }

    suspend fun restore(snapshot: DeletedNote) = container.database.withTransaction {
        container.noteDao.insert(snapshot.note)
        if (snapshot.quizzes.isNotEmpty()) container.quizDao.insertAll(snapshot.quizzes)
        snapshot.cardState?.let { container.cardStateDao.upsert(it) }
        Unit
    }
}
