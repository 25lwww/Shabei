package io.mnemo.app.data.grade

import io.mnemo.app.util.Latex
import kotlin.math.abs
import kotlin.math.max

enum class Verdict { CORRECT, CLOSE, WRONG, SKIPPED }

data class GradeReport(
    val verdict: Verdict,
    val normalizedUser: String = "",
    val normalizedAnswer: String = "",
) {
    /** 接近但不算错：算对，但界面上要标一下。 */
    val accepted: Boolean get() = verdict == Verdict.CORRECT || verdict == Verdict.CLOSE
}

/**
 * 填空题判分。顺序：归一化 → 精确 → 相似度 ≥ 0.85 且长度差 ≤ 2 记 CLOSE（算对）。
 *
 * 归一化只做不改变语义的事：全角转半角、去空白、去 LaTeX 定界符、统一乘除减号、
 * 数字去尾随 .0。**不去单位**——「3 米」和「3」在物理题里不是一回事。
 */
object AnswerGrader {

    private const val CLOSE_RATIO = 0.85
    private const val CLOSE_MAX_LEN_DIFF = 2

    fun gradeFill(user: String, answer: String): GradeReport {
        val u = normalize(user)
        val a = normalize(answer)
        if (u.isEmpty()) return GradeReport(Verdict.SKIPPED, u, a)
        if (a.isEmpty()) return GradeReport(Verdict.WRONG, u, a)
        if (u == a) return GradeReport(Verdict.CORRECT, u, a)

        val ratio = similarity(u, a)
        val lenDiff = abs(u.length - a.length)
        val verdict = if (ratio >= CLOSE_RATIO && lenDiff <= CLOSE_MAX_LEN_DIFF) Verdict.CLOSE else Verdict.WRONG
        return GradeReport(verdict, u, a)
    }

    fun gradeChoice(selected: Int, answerIndex: Int): GradeReport =
        GradeReport(if (selected == answerIndex) Verdict.CORRECT else Verdict.WRONG)

    fun gradeBool(value: Boolean, answer: Boolean): GradeReport =
        GradeReport(if (value == answer) Verdict.CORRECT else Verdict.WRONG)

    internal fun normalize(raw: String): String {
        // 老数据里的答案可能还带 LaTeX，先降级再比对
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val c = when {
                ch.code in 0xFF01..0xFF5E -> (ch.code - 0xFEE0).toChar() // 全角 ASCII
                ch == '　' -> ' '
                ch == '×' || ch == '＊' -> '*'
                ch == '÷' || ch == '／' -> '/'
                ch == '－' || ch == '—' || ch == '–' -> '-'
                ch == '＋' -> '+'
                ch == '＝' -> '='
                else -> ch
            }
            if (c.isWhitespace()) continue
            sb.append(c)
        }
        return Latex.toPlain(sb.toString())
            .replace("$", "")
            .replace("\\left", "")
            .replace("\\right", "")
            .replace("\\,", "")
            .lowercase()
            .replace(Regex("(?<=\\d)\\.0+(?=\\D|\$)"), "")
    }

    /** Levenshtein 相似度，1 − 距离/较长长度。 */
    internal fun similarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        val dist = levenshtein(a, b)
        return 1.0 - dist.toDouble() / max(a.length, b.length)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return prev[b.length]
    }
}
