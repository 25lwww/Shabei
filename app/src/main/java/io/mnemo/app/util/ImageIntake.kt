package io.mnemo.app.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * 相机拍照的落地文件。走 FileProvider（androidx.core），不申请 CAMERA 权限——
 * ACTION_IMAGE_CAPTURE 只要给目标应用一个可写的 content:// Uri。
 */
object ImageIntake {

    private const val DIR = "ocr"

    fun newCameraUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        // 只留最近 5 张，缓存目录不该无限长
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    fun clearAll(context: Context) {
        File(context.cacheDir, DIR).listFiles()?.forEach { it.delete() }
    }
}
