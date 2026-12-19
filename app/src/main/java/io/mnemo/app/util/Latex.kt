package io.mnemo.app.util

/**
 * LaTeX → 纯文本。答案与选项走这里：用户没有公式输入法，`$1$`、`\frac{a}{b}` 这种答案敲不出来。
 *
 * 只做"能对着敲"的降级，不求排版还原：分式 `a/b`、根号 `√x`、符号换 Unicode、命令去反斜杠。
 */
object Latex {

    private val frac = Regex("""\\frac\{([^{}]*)\}\{([^{}]*)\}""")
    private val sqrt = Regex("""\\sqrt\{([^{}]*)\}""")
    private val sup = Regex("""\^\{([^{}]*)\}""")
    private val sub = Regex("""_\{([^{}]*)\}""")
    private val func = Regex("""\\(sin|cos|tan|cot|sec|csc|ln|log|lim|exp|arcsin|arccos|arctan)""")

    /**
     * 把模型爱写的伪公式补成 LaTeX。只在 `$…$` 段内动手，正文里的普通斜杠与箭头不碰。
     */
    fun normalizeMath(input: String): String {
        if (input.isEmpty()) return input
        val parts = input.split('$')
        var inside = false
        val joined = parts.joinToString("$") { seg ->
            inside = !inside
            if (inside) fixArrows(seg) else seg
        }
        var out = joined
        out = Regex("""\\?lim\s*\(\s*([^()]*?)\s*[→\-]>?\s*([^()]*?)\)""").replace(out) { m ->
            val from = m.groupValues[1].trim().ifEmpty { "x" }
            val to = m.groupValues[2].trim().ifEmpty { "0" }
            "\\lim_{$from\\to $to}"
        }
        out = Regex("""(?<![\\\w])(sin|cos|tan|cot|sec|csc|arcsin|arccos|arctan|ln|log|exp)\s+([A-Za-z0-9\\]+)""")
            .replace(out) { m -> "\\${m.groupValues[1]} ${m.groupValues[2]}" }
        out = Regex("""\^\(([^)]{1,20})\)""").replace(out) { m -> "^{${m.groupValues[1]}}" }

        // 模型爱写 B^{{→}} / r^{{^}} 表示向量和单位向量。后者里的裸 ^ 没参数，KaTeX 会直接报错。
        out = VEC_WITH_BASE.replace(out) { "\\vec{${it.groupValues[1]}}" }
        out = HAT_WITH_BASE.replace(out) { "\\hat{${it.groupValues[1]}}" }
        out = out.replace("^{{→}}", "^{\\rightarrow}")
            .replace("^{{^}}", "^{\\wedge}")
            .replace("{{→}}", "{→}")
            .replace("{{^}}", "{∧}")
        return out
    }

    private val VEC_WITH_BASE = Regex("""(?<![A-Za-z])([A-Za-z]{1,4})\^\{\{?→\}?\}""")
    private val HAT_WITH_BASE = Regex("""(?<![A-Za-z])([A-Za-z])\^\{\{?\^\}?\}""")

    /** 模型常把 `\to` 写成一个 ` o `，KaTeX 就渲染成字母 o 了。 */
    private fun fixArrows(seg: String): String = seg
        .replace(Regex("""(?<=[\w}\]]) o (?=[\w\\{(])"""), "\\to ")
        .replace("->", "\\to ")
        .replace("→", "\\to ")

    /**
     * 修补历史上被 JSON 吃掉反斜杠的命令（`\frac` 存成 `rac`）。
     * 只在 `$…$` 段内、且命令名紧跟 `{` 或明确无歧义时补，尽量不误伤普通单词。
     */
    fun repairEatenCommands(input: String): String {
        if (input.isEmpty() || !input.contains('$')) return input
        val parts = input.split('$')
        var inside = false
        return parts.joinToString("$") { seg ->
            inside = !inside
            if (!inside) seg else EATEN.fold(seg) { acc, (re, rep) -> re.replace(acc, rep) }
        }
    }

    private val EATEN = listOf(
        Regex("""(?<![\w\\])rac(?=\{)""") to "\\frac",
        Regex("""(?<![\w\\])imes(?![a-z])""") to "\\times",
        Regex("""(?<![\w\\])underline(?![a-z])""") to "\\underline",
        Regex("""(?<![\w\\])riangle(?![a-z])""") to "\\triangle",
        Regex("""(?<![\w\\])abla(?![a-z])""") to "\\nabla",
        Regex("""(?<![\w\\])heta(?![a-z])""") to "\\theta",
    )

    fun toPlain(s: String): String {
        if (s.isEmpty()) return s
        var out = s
        // 分式可能嵌套，迭代到不再变化
        var prev: String
        do {
            prev = out
            out = frac.replace(out) { "${it.groupValues[1]}/${it.groupValues[2]}" }
        } while (out != prev)

        out = sqrt.replace(out) { "√${it.groupValues[1]}" }
        out = out.replace("\\to", "→").replace("\\infty", "∞").replace("\\cdot", "·")
            .replace("\\pm", "±").replace("\\neq", "≠").replace("\\leq", "≤")
            .replace("\\geq", "≥").replace("\\times", "×").replace("\\div", "÷")
            .replace("\\ldots", "…").replace("\\left", "").replace("\\right", "")
            .replace("\\,", "").replace("\\;", "")
        out = sup.replace(out) { "^${it.groupValues[1]}" }
        out = sub.replace(out) { "_${it.groupValues[1]}" }
        out = func.replace(out) { it.groupValues[1] }
        return out.replace("$", "").replace("\\", "").trim()
    }
}
