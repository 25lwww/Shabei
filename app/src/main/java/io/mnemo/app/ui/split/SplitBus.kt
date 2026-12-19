package io.mnemo.app.ui.split

/** 编辑器 → 拆分页的短途传参。文本可能上万字，走 nav 参数会被 URL 长度拖累。 */
object SplitBus {
    var text: String = ""
    var sourceNoteId: Long = 0L
    var hintTags: List<String> = emptyList()

    fun put(text: String, noteId: Long, tags: List<String>) {
        this.text = text
        this.sourceNoteId = noteId
        this.hintTags = tags
    }
}
