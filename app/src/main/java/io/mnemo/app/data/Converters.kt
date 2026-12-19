package io.mnemo.app.data

import androidx.room.TypeConverter

/** 标签用 \u001F 分隔，避免与标签内的逗号打架。 */
class Converters {
    @TypeConverter
    fun tagsToString(tags: List<String>?): String = tags.orEmpty().joinToString(SEP)

    @TypeConverter
    fun stringToTags(raw: String?): List<String> =
        if (raw.isNullOrEmpty()) emptyList() else raw.split(SEP).filter { it.isNotEmpty() }

    @TypeConverter
    fun noteSourceToString(v: NoteSource?): String = (v ?: NoteSource.MANUAL).name

    @TypeConverter
    fun stringToNoteSource(v: String?): NoteSource =
        NoteSource.entries.firstOrNull { it.name == v } ?: NoteSource.MANUAL

    @TypeConverter
    fun quizTypeToString(v: QuizType?): String = (v ?: QuizType.FILL).name

    @TypeConverter
    fun stringToQuizType(v: String?): QuizType =
        QuizType.entries.firstOrNull { it.name == v } ?: QuizType.FILL

    @TypeConverter
    fun ratingToString(v: Rating?): String = (v ?: Rating.GOOD).name

    @TypeConverter
    fun stringToRating(v: String?): Rating =
        Rating.entries.firstOrNull { it.name == v } ?: Rating.GOOD

    @TypeConverter
    fun coinReasonToString(v: CoinReason?): String = (v ?: CoinReason.ADJUST).name

    @TypeConverter
    fun stringToCoinReason(v: String?): CoinReason =
        CoinReason.entries.firstOrNull { it.name == v } ?: CoinReason.ADJUST

    private companion object { const val SEP = "\u001F" }
}
