package io.mnemo.app.data

/** 知识点来源，用于统计与筛选。 */
enum class NoteSource { MANUAL, OCR, IMPORT }

/** 题目形态。填空与判断不存选项。 */
enum class QuizType { FILL, MCQ, BOOL }

/**
 * 作答反馈。AGAIN/HARD 计入错误权重，GOOD/EASY 计入消退。
 * 与 FSRS 的四个 rating 一一对应，不另造语义。
 */
enum class Rating { AGAIN, HARD, GOOD, EASY }

enum class CoinReason { REVIEW_DONE, CHECKIN, BACKFILL_SPEND, ADJUST }
