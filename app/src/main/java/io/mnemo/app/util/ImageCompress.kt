package io.mnemo.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * OCR 前的落盘压缩：长边压到 1600、JPEG 85。
 *
 * 相机原图动辄 5–10MB，一张知识点存一张原图，几十条就上百 MB；而 ML Kit 对
 * 1600px 已经识别得很充分，再大只是浪费。EXIF 旋转在这里一并摆正——
 * 不修的话竖拍照片送进识别会横着读。
 */
object ImageCompress {

    private const val MAX_EDGE = 1600
    private const val QUALITY = 85

    suspend fun shrink(context: Context, source: Uri): Pair<Uri, File>? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(source)?.use { it.readBytes() }
                ?: return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            }
            val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return@runCatching null

            val scaled = scaleDown(decoded)
            val rotated = applyExif(context, source, scaled)

            val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(20)?.forEach { it.delete() }
            val out = File(dir, "shot_${System.currentTimeMillis()}.jpg")
            out.outputStream().use { rotated.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            if (rotated !== decoded) decoded.recycle()
            rotated.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
            uri to out
        }.getOrNull()
    }

    private fun sampleSize(w: Int, h: Int): Int {
        var sample = 1
        while (w / sample > MAX_EDGE * 2 || h / sample > MAX_EDGE * 2) sample *= 2
        return sample
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= MAX_EDGE) return src
        val ratio = MAX_EDGE.toFloat() / longEdge
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun applyExif(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
