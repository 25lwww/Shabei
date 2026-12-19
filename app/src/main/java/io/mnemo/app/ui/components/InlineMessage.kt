package io.mnemo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.ui.theme.MnemoShape

enum class MessageTone { INFO, ERROR }

/**
 * 行内提示条。比 Snackbar 好在不会自己消失——导入失败、识别失败这类要盯着看完的东西，
 * 用 Snackbar 一闪而过等于没说。
 */
@Composable
fun InlineMessage(
    text: String?,
    tone: MessageTone = MessageTone.INFO,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    if (text.isNullOrBlank()) return
    val scheme = MaterialTheme.colorScheme
    val container = if (tone == MessageTone.ERROR) scheme.errorContainer else scheme.secondaryContainer
    val content = if (tone == MessageTone.ERROR) scheme.onErrorContainer else scheme.onSecondaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(container, MnemoShape.chip)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = content,
            modifier = Modifier.weight(1f),
        )
        if (onDismiss != null) {
            TextButton(onClick = onDismiss) { Text("知道", style = MaterialTheme.typography.labelSmall) }
        }
    }
}
