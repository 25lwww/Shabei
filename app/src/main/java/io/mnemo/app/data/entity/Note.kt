package io.mnemo.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.mnemo.app.data.NoteSource

/**
 * 一条要背的知识点。body 是 Markdown 源码，公式用 $...$ / $$...$$。
 * title 可为空串，列表页回落到正文首行。
 */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val body: String,
    val tags: List<String> = emptyList(),
    val source: NoteSource = NoteSource.MANUAL,
    val imageUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val archived: Boolean = false,
    /** 被标记的知识点才会进「更新题库」的批量范围 */
    val marked: Boolean = false,
)
