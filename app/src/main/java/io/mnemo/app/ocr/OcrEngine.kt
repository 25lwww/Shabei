package io.mnemo.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 端侧中文 OCR（ML Kit）。图片不出设备。
 *
 * 返回按行拼回的文本：ML Kit 的 block 顺序对竖排/表格不可靠，所以按 boundingBox 的
 * top 排序后拼，尽量保留阅读顺序。识别不到的字符留原样，不做猜测性修补。
 */
class OcrEngine {

    private val recognizer: TextRecognizer =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    suspend fun recognize(context: Context, uri: Uri): Result<String> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        process(image)
    }

    /** PDF 扫描件逐页渲染出来的位图走这里。 */
    suspend fun recognize(bitmap: Bitmap): Result<String> = runCatching {
        process(InputImage.fromBitmap(bitmap, 0))
    }

    private suspend fun process(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { text ->
                    val lines = text.textBlocks
                        .flatMap { it.lines }
                        .sortedWith(
                            compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 }),
                        )
                        .map { it.text.trim() }
                        .filter { it.isNotEmpty() }
                    cont.resume(lines.joinToString("\n"))
                }
                .addOnFailureListener { cont.resume("") }
        }.let { if (it.isEmpty()) error("没识别到文字，换张清楚点的图") else it }

    fun close() = recognizer.close()
}
