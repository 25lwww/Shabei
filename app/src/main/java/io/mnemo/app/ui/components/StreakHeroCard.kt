package io.mnemo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import io.mnemo.app.ui.theme.LocalMnemoExtras
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape

/**
 * 首页最大的那块：连续天数。
 * 标题是「连续」，数字单独一行放到 52sp——这是整个 App 的情绪锚点。
 * weekDots 是本周 7 格，已打的实心。
 */
@Composable
fun StreakHeroCard(
    streak: Int,
    weekDots: List<Boolean>,
    coins: Int,
    checkedToday: Boolean,
    quote: String?,
    modifier: Modifier = Modifier,
) {
    val extras = LocalMnemoExtras.current
    val scheme = MaterialTheme.colorScheme
    val brush = remember(scheme.primaryContainer, scheme.surfaceVariant) {
        Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surfaceVariant))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(brush, MnemoShape.hero)
            .padding(horizontal = 24.dp, vertical = 22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    MnemoIcons.LocalFireDepartment,
                    contentDescription = null,
                    tint = extras.streakFlame,
                    modifier = Modifier.size(20.dp),
                )
                Text("连续打卡", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "$streak",
                    style = MaterialTheme.typography.displayLarge,
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    "天",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            Text(
                when {
                    checkedToday -> quote ?: "今天打过了，明天见。"
                    streak == 0 -> "今天还没开始，做完一组就算今天的"
                    else -> "还差一步就保住 $streak 天，再断 1 天归零"
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                weekDots.forEach { done ->
                    Box(
                        Modifier
                            .size(9.dp)
                            .background(
                                if (done) scheme.primary else scheme.onPrimaryContainer.copy(alpha = 0.18f),
                                CircleShape,
                            ),
                    )
                }
            }
        }
        StatPill(
            icon = MnemoIcons.Paid,
            text = "$coins",
            tint = extras.coinDim,
            container = extras.coin.copy(alpha = 0.22f),
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}
