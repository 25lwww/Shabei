package io.mnemo.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape

private data class Step(val title: String, val body: String)

private val steps = listOf(
    Step("先配模型", "设置 → 模型里填 base_url、api_key、模型名，点「测试连接」确认能通。\n没有 key 也能用：录入和复习不受影响，只是不会自动出题。"),
    Step("录一条知识点", "知识点页右下角新建，手写、拍照 OCR、或者导入 docx / pdf 都行。"),
    Step("让 AI 拆开", "材料长的话点「AI 拆分成多条」：模型会拆成一条条知识点、把公式转成 LaTeX，并配好题给你审。"),
    Step("开始复习", "每天一张卡三步：先回忆、再核对原文、最后做题。答错的会更快回来，答对的按曲线拉开。"),
)

/**
 * 首次引导。四步，不强制配 API——没配也能先把录入和复习跑通。
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    val step = steps[index]
    val last = index == steps.lastIndex

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text("跳过") }
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, MnemoShape.hero),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    MnemoIcons.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp),
                )
            }
            Text(step.title, style = MaterialTheme.typography.headlineMedium)
            Text(
                step.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                steps.indices.forEach { i ->
                    Box(
                        Modifier
                            .size(if (i == index) 20.dp else 7.dp, 7.dp)
                            .background(
                                if (i == index) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape,
                            ),
                    )
                }
            }
            Button(
                onClick = { if (last) onDone() else index++ },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (last) "开始使用" else "下一步") }
            Text(
                "第 ${index + 1} / ${steps.size} 步",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
