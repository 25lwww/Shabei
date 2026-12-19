package io.mnemo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.BuildConfig

/**
 * 关于。写了版本号、作者和实际用到的第三方件——自查依赖、以及别人问「这是拿什么做的」时有据可查。
 */
@Composable
fun AboutSection(modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("闪贝 · 间隔重复复习", style = MaterialTheme.typography.titleSmall)
        Text(
            "版本 ${BuildConfig.VERSION_NAME}（build ${BuildConfig.VERSION_CODE}）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
        )
        Text(
            "开发者 @25lwww",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
        )

        Text(
            "开源组件",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        listOf(
            "Jetpack Compose / Material 3（Apache-2.0）",
            "Room、WorkManager、DataStore（Apache-2.0）",
            "ML Kit 文字识别（Google，闭源 SDK）",
            "PDFBox-Android（Apache-2.0）",
            "KaTeX（MIT）· marked（MIT）",
        ).forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(
            "参考过的开源仓库",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        listOf(
            "StudyKit — @wuliao00（FSRS 内核、OMML→LaTeX，MIT）",
            "FolkPatch — @LyraVoid（M3 布局与设计令牌参考，GPL-3.0）",
            "dsh-Go — @ccch1mneyyy（悬浮胶囊思路参考，AGPL-3.0）",
        ).forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(
            "数据全部保存在本机，无账号、无同步。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
