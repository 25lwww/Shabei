package io.mnemo.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.ui.components.EmptyState
import io.mnemo.app.ui.components.RingGauge
import io.mnemo.app.ui.components.SectionHeader
import io.mnemo.app.ui.components.StatPill
import io.mnemo.app.ui.components.StreakHeroCard
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape

@Composable
fun HomeScreen(
    container: AppContainer,
    onStartReview: () -> Unit,
    onOpenNotes: () -> Unit,
) {
    val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    var backlogOpen by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("按类别筛选") },
            text = {
                if (state.allTags.isEmpty()) {
                    Text("还没有标签。给知识点加标签后这里会出现。")
                } else {
                    Column {
                        Text(
                            "选中后只复习该类别，留空复习全部。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            item {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        scope.launch { container.settingsStore.setFilterTag("") }
                                        showTagDialog = false
                                    }.padding(vertical = 10.dp),
                                ) { Text("全部类别") }
                            }
                            items(state.allTags) { t ->
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        scope.launch { container.settingsStore.setFilterTag(t) }
                                        showTagDialog = false
                                    }.padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        "#$t",
                                        color = if (t == state.filterTag) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("关闭") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { TodayHeader() }

        item {
            StreakHeroCard(
                streak = state.streak,
                weekDots = state.weekDots,
                coins = state.coins,
                checkedToday = state.checkedToday,
                quote = state.quote,
            )
        }

        item {
            TodayQueueCard(
                due = state.dueToday,
                done = state.doneToday,
                progress = state.progress,
                // 只有新卡（due=0）时也要能进：队列里可能有新学条目
                enabled = state.dueToday > 0 || state.totalNotes > 0,
                onStart = onStartReview,
            )
        }

        item {
            ModeRow(
                wrongOnly = state.wrongOnly,
                sprintActive = state.sprintActive,
                filterTag = state.filterTag,
                onWrongOnly = { on -> scope.launch { container.settingsStore.setWrongOnly(on) } },
                onSprint = { on ->
                    scope.launch {
                        container.settingsStore.setSprintUntil(
                            if (on) System.currentTimeMillis() + 24L * 3_600_000L else 0L,
                        )
                    }
                },
                onPickTag = { showTagDialog = true },
            )
        }

        item {
            BacklogRow(
                count = state.backlog,
                open = backlogOpen,
                onToggle = { backlogOpen = !backlogOpen },
            )
        }

        item {
            SectionHeader(
                title = if (state.addedThisWeek > 0) "近 7 日新增 ${state.addedThisWeek} 条" else "最近添加",
                action = "全部",
                onAction = onOpenNotes,
            )
        }

        if (state.loaded && state.recent.isEmpty()) {
            item {
                EmptyState(
                    icon = MnemoIcons.Layers,
                    title = "还没有知识点",
                    body = "去「知识点」页手写一条，或者截图让 OCR 直接读出来。",
                )
            }
        } else {
            items(state.recent, key = { it.id }) { note ->
                RecentNoteRow(note, Modifier.animateItem())
            }
        }

    }
}

/** 考前的两个临时开关：只看错题、冲刺 24 小时。都是临时的，不改长期设置。 */
@Composable
private fun ModeRow(
    wrongOnly: Boolean,
    sprintActive: Boolean,
    filterTag: String,
    onWrongOnly: (Boolean) -> Unit,
    onSprint: (Boolean) -> Unit,
    onPickTag: () -> Unit,
) {
    // 横向可滚 + 每个 chip 限宽：标签一长也不会把后面的按钮挤成竖条
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = filterTag.isNotBlank(),
            onClick = onPickTag,
            modifier = Modifier.widthIn(max = 168.dp),
            label = {
                Text(
                    if (filterTag.isBlank()) "筛选类别" else "#$filterTag",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        FilterChip(
            selected = wrongOnly,
            onClick = { onWrongOnly(!wrongOnly) },
            modifier = Modifier.widthIn(max = 140.dp),
            label = { Text(if (wrongOnly) "只看错题 · 开" else "只看错题", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        FilterChip(
            selected = sprintActive,
            onClick = { onSprint(!sprintActive) },
            modifier = Modifier.widthIn(max = 140.dp),
            label = { Text(if (sprintActive) "冲刺中 24h" else "冲刺 24h", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
    }
}

@Composable
private fun TodayHeader() {
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            today.format(DateTimeFormatter.ofPattern("M月d日 EEEE")),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.outline,
        )
        Text("今天复习什么", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun TodayQueueCard(
    due: Int,
    done: Int,
    progress: Float,
    enabled: Boolean,
    onStart: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerHigh, MnemoShape.card)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            RingGauge(progress = progress, size = 84.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$due", style = MaterialTheme.typography.headlineSmall)
                    Text("待做", style = MaterialTheme.typography.labelSmall, color = scheme.outline)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("今日队列", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (due == 0 && done == 0) "队列是空的——先加几条知识点"
                    else "已完成 $done 张 · 超额顺延到明天",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Button(onClick = onStart, enabled = enabled) {
                    Icon(MnemoIcons.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  开始复习")
                }
            }
        }
    }
}

@Composable
private fun BacklogRow(count: Int, open: Boolean, onToggle: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                MnemoIcons.Schedule,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Text(
                "  另有 $count 张在等（不催）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Box(Modifier.weight(1f))
            TextButton(onClick = onToggle) { Text(if (open) "收起" else "看看") }
        }
        if (open) {
            Text(
                if (count == 0) "没有积压。断签只影响连续天数，不追债。"
                else "顺延的卡按错题优先级插回当天组内，不跨天叠加。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun RecentNoteRow(note: Note, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            MnemoIcons.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                note.title.ifBlank { note.body.lineSequence().firstOrNull().orEmpty() },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.tags.isNotEmpty()) {
                Text(
                    note.tags.joinToString(" · ") { "#$it" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }
        }
        Icon(
            MnemoIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}
