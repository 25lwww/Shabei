package io.mnemo.app.util.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

/**
 * PDF 读取，两条路：
 *
 * 1. 有文本层的（Word/LaTeX 导出的）→ PDFBox 直接抽文字，公式会以 Unicode 字符保留下来，
 *    够读、也能被后续修改；
 * 2. 扫描件（文本层为空）→ 用系统 PdfRenderer 逐页渲染成 150dpi 位图，交给 [io.mnemo.app.ocr.OcrEngine]。
 *
 * 页数上限 15 页：一本书的 PDF 拖进来会把手机卡死，也不符合"一条知识点"的粒度。
 */
object PdfReader {

    private const val MAX_PAGES = 15
    private const val RENDER_DPI = 150
    private const val SCANNED_CHAR_THRESHOLD = 40

    suspend fun extract(
        context: Context,
        uri: Uri,
        ocrBitmap: suspend (Bitmap) -> Result<String>,
    ): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        val text = readTextLayer(context, uri).trim()
        if (text.length >= SCANNED_CHAR_THRESHOLD) return text

        // 文本层太短，按扫描件处理
        val fromOcr = runCatching { renderAndOcr(context, uri, ocrBitmap) }.getOrDefault("")
        return if (fromOcr.length > text.length) fromOcr else text
    }

    private fun readTextLayer(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            PDDocument.load(input).use { doc ->
                val stripper = PDFTextStripper().apply {
                    startPage = 1
                    endPage = minOf(MAX_PAGES, doc.numberOfPages)
                }
                stripper.getText(doc)
            }
        }.orEmpty()
    }.getOrDefault("")

    private suspend fun renderAndOcr(
        context: Context,
        uri: Uri,
        ocrBitmap: suspend (Bitmap) -> Result<String>,
    ): String {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return ""
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val pages = minOf(MAX_PAGES, renderer.pageCount)
                val out = StringBuilder()
                for (i in 0 until pages) {
                    renderer.openPage(i).use { page ->
                        val scale = RENDER_DPI / 72f
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val text = ocrBitmap(bitmap).getOrDefault("")
                        bitmap.recycle()
                        if (text.isNotBlank()) {
                            out.append(text.trim()).append("\n\n")
                        }
                    }
                }
                return out.toString().trim()
            }
        }
    }
}
