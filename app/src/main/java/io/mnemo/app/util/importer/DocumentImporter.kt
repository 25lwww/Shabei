package io.mnemo.app.util.importer

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import io.mnemo.app.ocr.OcrEngine

enum class DocKind { DOCX, PDF, TEXT, UNKNOWN }

/**
 * 文件导入的分发口。docx 走 OMML 结构识别（公式能保结构），pdf 先抽文本层、扫描件转 OCR，
 * md/txt 直接读。
 *
 * 体积上限按类型分开：docx/pdf 8 MB（解析器吃得下但不该更大），纯文本 400 KB。
 */
object DocumentImporter {

    private const val MAX_BINARY = 8L * 1024 * 1024
    private const val MAX_TEXT = 400L * 1024
    private const val MAX_CHARS = 60_000

    val mimeTypes = arrayOf(
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/pdf",
        "text/markdown",
        "text/plain",
        "text/x-markdown",
    )

    fun kindOf(name: String?, mime: String?): DocKind {
        val n = name.orEmpty().lowercase()
        val m = mime.orEmpty().lowercase()
        return when {
            n.endsWith(".docx") || m.contains("wordprocessingml") -> DocKind.DOCX
            n.endsWith(".pdf") || m == "application/pdf" -> DocKind.PDF
            n.endsWith(".md") || n.endsWith(".txt") || m.startsWith("text/") -> DocKind.TEXT
            else -> DocKind.UNKNOWN
        }
    }

    suspend fun import(
        context: Context,
        uri: Uri,
        name: String?,
        mime: String?,
        ocr: OcrEngine,
    ): Result<String> = runCatching {
        val kind = kindOf(name, mime)
        val text = when (kind) {
            DocKind.DOCX -> ensureSize(context, uri, MAX_BINARY)
                .let { context.contentResolver.openInputStream(uri)?.use(DocxReader::read) }
                .orEmpty()

            DocKind.PDF -> ensureSize(context, uri, MAX_BINARY).let {
                PdfReader.extract(context, uri) { bitmap: Bitmap -> ocr.recognize(bitmap) }
            }

            DocKind.TEXT -> ensureSize(context, uri, MAX_TEXT)
                .let { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
                .orEmpty()

            DocKind.UNKNOWN -> error("支持 docx / pdf / md / txt")
        }

        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "文件里没读到内容" }
        if (trimmed.length > MAX_CHARS) trimmed.take(MAX_CHARS) + "\n\n…（已截断到 $MAX_CHARS 字）" else trimmed
    }

    private fun ensureSize(context: Context, uri: Uri, max: Long) {
        val size = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        if (size > max) error("文件太大了（${size / 1024 / 1024} MB），上限 ${max / 1024 / 1024} MB")
    }
}
