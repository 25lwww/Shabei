package io.mnemo.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.ui.components.EmptyState
import io.mnemo.app.ui.theme.LocalMnemoExtras
import io.mnemo.app.ui.theme.MnemoShape
import androidx.compose.ui.draw.clip
import io.mnemo.app.ui.icons.MnemoIcons

@Composable
fun NotesScreen(
    container: AppContainer,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onImportQuestions: () -> Unit,
) {
    val vm: NotesViewModel = viewModel(factory = NotesViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Note?>(null) }
    var showRefresh by remember { mutableStateOf(false) }
    var showNewMenu by remember { mutableStateOf(false) }
    var renameFrom by remember { mutableStateOf<String?>(null) }
    var renameTo by remember { mutableStateOf("") }
    val marked by vm.markedCount.collectAsStateWithLifecycle(initialValue = 0)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val showTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 3 || listState.firstVisibleItemScrollOffset > 600 }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
    Box(Modifier.padding(padding).fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("知识点", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.setSort((state.sortMode + 1) % 3) }) {
                        Text(
                            when (state.sortMode) {
                                1 -> "最早"
                                2 -> "字母"
                                else -> "最新"
                            },
                        )
                    }
                    TextButton(onClick = { showRefresh = true }) { Text("更新题库") }
                }
            }
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    singleLine = true,
                    leadingIcon = { Icon(MnemoIcons.Search, contentDescription = null) },
                    placeholder = { Text("搜标题、正文或标签") },
                    shape = MnemoShape.pill,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.allTags.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            TagChip(
                                label = "全部",
                                selected = state.activeTag == null,
                                onClick = { vm.setTag(null) },
                            )
                        }
                        item {
                            TagChip(
                                label = "★ 星标",
                                selected = state.activeTag == NotesViewModel.STAR_TAG,
                                onClick = { vm.setTag(if (state.activeTag == NotesViewModel.STAR_TAG) null else NotesViewModel.STAR_TAG) },
                            )
                        }
                        item {
                            TagChip(
                                label = "无标签",
                                selected = state.activeTag == NotesViewModel.UNTAGGED,
                                onClick = { vm.setTag(if (state.activeTag == NotesViewModel.UNTAGGED) null else NotesViewModel.UNTAGGED) },
                            )
                        }
                        items(state.allTags) { t ->
                            TagChip(
                                label = "#$t",
                                selected = state.activeTag == t,
                                onClick = { vm.setTag(if (state.activeTag == t) null else t) },
                                onLong = { renameFrom = t },
                            )
                        }
                    }
                }
            }
            if (state.loaded && state.notes.isEmpty()) {
                item {
                    EmptyState(
                        icon = MnemoIcons.Search,
                        title = if (state.query.isNotBlank() || state.activeTag != null) "没匹配到" else "还没有知识点",
                        body = if (state.query.isNotBlank() || state.activeTag != null) "换个关键词，或清掉标签筛选。"
                        else "点右下角新建；截图里的内容可以直接识别进来。",
                    )
                }
            }
            items(state.notes, key = { it.id }) { note ->
                SwipeMarkRow(
                    marked = note.marked,
                    onToggle = { vm.setMarked(note, !note.marked) },
                    modifier = Modifier.animateItem(),
                ) {
                    NoteRow(
                        note = note,
                        onOpen = { onOpen(note.id) },
                        onLongPress = { pendingDelete = note },
                    )
                }
            }
        }

        if (showTop) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 88.dp),
            ) {
                Icon(MnemoIcons.ArrowUp, contentDescription = "回到顶部")
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showNewMenu = true },
            icon = { Icon(MnemoIcons.Add, contentDescription = null) },
            text = { Text("新建") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
    }

    renameFrom?.let { from ->
        AlertDialog(
            onDismissRequest = { renameFrom = null },
            title = { Text("重命名 #$from") },
            text = {
                Column {
                    Text("含这个标签的知识点会全部改掉，一次改完。", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = renameTo,
                        onValueChange = { renameTo = it },
                        label = { Text("新标签") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val to = renameTo
                    renameFrom = null
                    vm.renameTag(from, to) { n -> scope.launch { snackbar.showSnackbar("已改 $n 条") } }
                }) { Text("改") }
            },
            dismissButton = { TextButton(onClick = { renameFrom = null }) { Text("取消") } },
        )
    }

    if (showNewMenu) {
        AlertDialog(
            onDismissRequest = { showNewMenu = false },
            title = { Text("新建") },
            text = { Text("知识点是自己要背的内容；题目是把现成的题（含答案解析）灌进来，由 AI 归到对应知识点。") },
            confirmButton = {
                TextButton(onClick = { showNewMenu = false; onCreate() }) { Text("知识点") }
            },
            dismissButton = {
                TextButton(onClick = { showNewMenu = false; onImportQuestions() }) { Text("题目") }
            },
        )
    }

    if (showRefresh) {
        AlertDialog(
            onDismissRequest = { showRefresh = false },
            title = { Text("更新题库") },
            text = {
                Text(
                    "只追加新题，不动已有题目。\n" +
                        "已标记 $marked 条；也可以一次性更新全部 ${state.notes.size} 条。\n" +
                        "左滑知识点即可标记。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRefresh = false
                    vm.refreshQuizzes(all = false) { n ->
                        scope.launch { snackbar.showSnackbar("已排入 $n 条（已标记）") }
                    }
                }) { Text("更新已标记") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showRefresh = false
                        vm.refreshQuizzes(all = true) { n ->
                            scope.launch { snackbar.showSnackbar("已排入 $n 条（全部）") }
                        }
                    }) { Text("全部更新") }
                    TextButton(onClick = { showRefresh = false }) { Text("取消") }
                }
            },
        )
    }

    pendingDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条？") },
            text = {
                Text(
                    note.title.ifBlank { note.body.take(40) } +
                        "\n\n复习记录会一起删掉，包括已有的调度状态。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.deleteWithUndo(note) { snapshot ->
                        scope.launch {
                            val label = note.title.ifBlank { note.body.take(14) }
                            val r = snackbar.showSnackbar(
                                message = "已删除「$label」",
                                actionLabel = "撤销",
                                withDismissAction = true,
                                duration = SnackbarDuration.Long,
                            )
                            if (r == SnackbarResult.ActionPerformed) vm.restore(snapshot)
                        }
                    }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("留着") } },
        )
    }
}

/** 筛选 chip：点选切换，标签 chip 支持长按重命名。 */
@Composable
private fun TagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLong: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .clip(MnemoShape.pill)
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLong ?: {})
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 左滑标记 / 再滑取消。不真删除，所以确认回调一律返回 false 让它弹回。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeMarkRow(
    marked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // confirmValueChange 里返回 false 会让 state 卡在非 Settled，第二次滑就不响应了；
    // 改成滑到位→动作→立刻 snapTo 回 Settled，这样才能反复切。
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) {
            onToggle()
            state.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.secondaryContainer, MnemoShape.card)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    if (marked) "取消标记" else "标记（进批量更新）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        },
        content = { content() },
    )
}

@Composable
private fun NoteRow(
    note: Note,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (note.marked) {
                Icon(
                    MnemoIcons.Star,
                    contentDescription = "已标记，进批量更新",
                    modifier = Modifier.size(14.dp),
                    tint = LocalMnemoExtras.current.coin,
                )
                Spacer(Modifier.size(5.dp))
            }
            Text(
                note.title.ifBlank { "（无标题）" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            note.body.replace(Regex("[#*`\\\$>\\[\\]]"), " ").trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            note.tags.take(4).forEach { t ->
                Text(
                    "#$t",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (note.imageUri != null) {
                Icon(
                    MnemoIcons.Search,
                    contentDescription = null,
                    Modifier.size(11.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
