package io.mnemo.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.ui.components.SectionHeader
import io.mnemo.app.ui.theme.MnemoShape
import java.time.format.DateTimeFormatter

@Composable
fun StatsScreen(container: AppContainer, onOpenNote: (Long) -> Unit) {
    val vm: StatsViewModel = viewModel(factory = StatsViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("统计", style = MaterialTheme.typography.headlineMedium) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBlock("总复习", "${state.totalReviews}", Modifier.weight(1f))
                StatBlock("近期正确率", if (state.accuracy > 0) "${state.accuracy}%" else "—", Modifier.weight(1f))
            }
        }

        item { SectionHeader(title = "近 14 周复习") }
        item {
            Heatmap(state.heat)
        }

        item { SectionHeader(title = "未来 7 天到期") }
        item {
            val max = (state.forecast.maxOrNull() ?: 0).coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                state.forecast.forEachIndexed { i, v ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((4 + 56 * v / max).dp)
                                .background(scheme.primary.copy(alpha = 0.65f), MnemoShape.chip),
                        )
                        Text(
                            if (v > 0) "$v" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.outline,
                        )
                        Text(
                            if (i == 0) "今" else "+$i",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.outline,
                        )
                    }
                }
            }
        }

        item { SectionHeader(title = "记忆稳定度分布") }
        item {
            val labels = listOf("<1天", "1–3天", "3–7天", "7–21天", ">21天")
            val max = (state.buckets.maxOrNull() ?: 0).coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.buckets.forEachIndexed { i, v ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(labels[i], style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(14.dp)
                                .background(scheme.surfaceVariant, MnemoShape.chip),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(v.toFloat() / max)
                                    .height(14.dp)
                                    .background(scheme.primary.copy(alpha = 0.8f), MnemoShape.chip),
                            )
                        }
                        Text(
                            "  $v",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.outline,
                        )
                    }
                }
            }
        }

        item { SectionHeader(title = "最容易错的 10 条") }
        if (state.wrong.isEmpty()) {
            item {
                Text(
                    "还没有错题记录。答错几次之后这里会排出来。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.outline,
                )
            }
        } else {
            items(state.wrong) { w ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(scheme.surfaceContainer, MnemoShape.card)
                        .clickable { onOpenNote(w.noteId) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(w.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(
                            "错误权重 %.2f · 复习 %d 次".format(w.errScore, w.reps),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.outline,
                        )
                    }
                    Text(
                        "%.0f".format(w.errScore * 100),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.error,
                    )
                }
            }
        }

        if (state.loading) {
            item {
                Text("统计中…", style = MaterialTheme.typography.labelSmall, color = scheme.outline)
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
            .padding(14.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

/** 14 列 × 7 行的方格。列是周，行是星期几，越深表示那天复习得越多。 */
@Composable
private fun Heatmap(cells: List<HeatCell>) {
    val scheme = MaterialTheme.colorScheme
    val weeks = 14
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        if (cells.isEmpty()) return@Canvas
        val gap = 2.dp.toPx()
        val cell = (size.width - gap * (weeks - 1)) / weeks
        val radius = CornerRadius(cell * 0.28f, cell * 0.28f)

        cells.forEachIndexed { idx, c ->
            val col = idx / 7
            val row = idx % 7
            val alpha = when {
                c.count == 0 -> 0.10f
                c.count <= 2 -> 0.35f
                c.count <= 5 -> 0.62f
                else -> 0.95f
            }
            drawRoundRect(
                color = if (c.count == 0) scheme.surfaceVariant else scheme.primary.copy(alpha = alpha),
                topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                size = Size(cell, cell),
                cornerRadius = radius,
            )
        }
    }
    Text(
        "今天 " + cells.lastOrNull()?.date?.format(DateTimeFormatter.ofPattern("M月d日")) ,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Start,
    )
}
