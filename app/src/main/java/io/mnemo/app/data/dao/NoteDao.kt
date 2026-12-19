package io.mnemo.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.mnemo.app.data.entity.Note
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    @Delete
    suspend fun delete(note: Note)

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): Note?

    @Query("SELECT * FROM notes WHERE archived = 0 ORDER BY updatedAt DESC")
    fun observeActive(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE archived = 0 ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Note>>

    @Query("SELECT COUNT(*) FROM notes WHERE archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE archived = 0")
    suspend fun countActive(): Int

    @Query("UPDATE notes SET archived = :archived, updatedAt = :now WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, now: Long)

    @Query("SELECT * FROM notes")
    suspend fun allOnce(): List<Note>

    @Query("DELETE FROM notes")
    suspend fun deleteAll()

    /** 还没建过调度状态的新卡，按创建时间早的优先。 */
    @Query(
        """
        SELECT id FROM notes
        WHERE archived = 0 AND id NOT IN (SELECT noteId FROM card_states)
        ORDER BY createdAt ASC LIMIT :limit
        """,
    )
    suspend fun newNoteIds(limit: Int): List<Long>

    @Query("SELECT * FROM notes WHERE id IN (:ids)")
    suspend fun notesByIds(ids: List<Long>): List<Note>

    @Query(
        """
        SELECT COUNT(*) FROM notes
        WHERE archived = 0 AND id NOT IN (SELECT noteId FROM quizzes WHERE disabled = 0)
        """,
    )
    suspend fun countWithoutActiveQuiz(): Int

    @Query("SELECT COUNT(*) FROM notes WHERE archived = 0 AND createdAt >= :since")
    fun observeAddedSince(since: Long): Flow<Int>

    @Query("UPDATE notes SET marked = :marked WHERE id = :id")
    suspend fun setMarked(id: Long, marked: Boolean)

    @Query("SELECT id FROM notes WHERE archived = 0 AND marked = 1")
    suspend fun markedIds(): List<Long>

    @Query("SELECT COUNT(*) FROM notes WHERE archived = 0 AND marked = 1")
    fun observeMarkedCount(): Flow<Int>
}
