package io.mnemo.app.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

object Files {
    /** SAF 返回的 Uri 里没有文件名，得问 ContentResolver。 */
    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
