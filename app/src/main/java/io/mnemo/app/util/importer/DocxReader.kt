package io.mnemo.app.util.importer

import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * docx 读取：docx 就是个 zip，正文在 `word/document.xml`。
 *
 * 关键点是公式。Word 的原生公式是 `<m:oMath>` 里的 OMML 结构，字符顺序不含分数/上标语义，
 * 直接按 `<w:t>` 拼会得到 `12` 这种错误结果。所以先把整段 `<m:oMath>` 摘出来交给
 * [OmmlToLatex] 转成 `$…$`，用占位符顶住位置，剩下的残渣清完再换回去。
 */
object DocxReader {

    private val mathBlock = Regex("<m:oMathPara[^>]*>(.*?)</m:oMathPara>", RegexOption.DOT_MATCHES_ALL)
    private val mathInline = Regex("<m:oMath[^>]*>(.*?)</m:oMath>", RegexOption.DOT_MATCHES_ALL)
    private val textRun = Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL)
    private val tab = Regex("<w:tab[^>]*/>")
    private val br = Regex("<w:(br|cr)[^>]*/>")
    private val paraEnd = Regex("</w:p>")
    private val anyTag = Regex("<[^>]+>")

    fun read(input: InputStream): String {
        val xml = readDocumentXml(input) ?: error("这个 docx 里没有 word/document.xml")
        return parse(xml)
    }

    internal fun parse(xml: String): String {
        val formulas = ArrayList<String>()

        var body = mathBlock.replace(xml) { m ->
            val latex = OmmlToLatex.renderMath(m.groupValues[1])
            if (latex.isBlank()) "" else {
                formulas += latex
                "\u0000${formulas.size - 1}\u0000"
            }
        }
        body = mathInline.replace(body) { m ->
            val latex = OmmlToLatex.renderMath(m.groupValues[1])
            if (latex.isBlank()) "" else {
                formulas += latex
                "\u0000${formulas.size - 1}\u0000"
            }
        }

        body = tab.replace(body, "  ")
        body = br.replace(body, "\n")
        body = paraEnd.replace(body, "\n")

        // 只保留 w:t 的文本；表格单元格、图片等结构标签在这里被吃掉，够读就行
        val text = StringBuilder(body.length)
        var last = 0
        for (m in textRun.findAll(body)) {
            text.append(unescape(body.substring(last, m.range.first)))
            text.append(unescape(m.groupValues[1]))
            last = m.range.last + 1
        }
        text.append(unescape(body.substring(last)))

        var cleaned = anyTag.replace(text.toString(), "")

        formulas.forEachIndexed { i, latex ->
            cleaned = cleaned.replace("\u0000$i\u0000", latex)
        }
        // 收掉多余空行，但保留段落间隔
        return cleaned
            .replace("\u0000", "")
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun readDocumentXml(input: InputStream): String? {
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    return zis.readBytes().decodeToString()
                }
                entry = zis.nextEntry
            }
        }
        return null
    }

    private fun unescape(s: String): String {
        if (s.indexOf('&') < 0) return s
        return s.replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
