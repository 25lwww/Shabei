package io.mnemo.app.ui.split

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.llm.SplitNote
import io.mnemo.app.data.llm.SplitQuestion
import io.mnemo.app.ui.components.InlineMessage
import io.mnemo.app.ui.components.MessageTone
import androidx.compose.material3.AlertDialog
import io.mnemo.app.ui.quiz.QuizWebView
import io.mnemo.app.ui.theme.LocalMnemoDark
import io.mnemo.app.ui.theme.MnemoShape
import io.mnemo.app.ui.icons.MnemoIcons

@Composable
fun SplitPreviewScreen(
    container: AppContainer,
    onClose: () -> Unit,
    onImported: () -> Unit,
) {
    val vm: SplitPreviewViewModel = viewModel(factory = SplitPreviewViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    var showTagAll by remember { mutableStateOf(false) }
    var tagAll by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(MnemoIcons.Close, contentDescription = "关闭") }
            Column(Modifier.weight(1f)) {
                Text("拆分预览", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        state.loading -> if (state.chunkTotal > 0)
                            "正在拆第 ${state.chunkDone + 1}/${state.chunkTotal} 段…"
                        else "正在拆解并把公式转成 LaTeX…"
                        state.error != null -> "没拆成"
                        else -> "${state.items.size} 条知识点 · ${state.totalQuestions} 道题"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (!state.loading) TextButton(onClick = vm::run) { Text("重来") }
        }

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text(
                        if (state.chunkTotal > 0) "分段处理中，共 ${state.chunkTotal} 段，每段按考点逐条拆"
                        else "按材料里的每个考点逐条拆，并把公式规范成 \$…\$",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        "长材料按段跑，一段失败不影响其他段",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            state.error != null -> Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InlineMessage(text = state.error.orEmpty(), tone = MessageTone.ERROR)
                    OutlinedButton(onClick = vm::run) { Text("再试一次") }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(state.items) { index, item ->
                        SplitCard(
                            index = index,
                            item = item,
                            onChangeTitle = { vm.setTitle(index, it) },
                            onChangeBody = { vm.setBody(index, it) },
                            onRemoveTag = { vm.removeTag(index, it) },
                            onRemoveNote = { vm.removeNote(index) },
                            onAddQuestion = { type -> vm.addQuestion(index, type) },
                            vm = vm,
                        )
                    }
                }

                if (showTagAll) {
                    AlertDialog(
                        onDismissRequest = { showTagAll = false },
                        title = { Text("统一标签") },
                        text = {
                            Column {
                                Text(
                                    "把这批条目的标签全部改成同一个，AI 分好的会丢掉。",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedTextField(
                                    value = tagAll,
                                    onValueChange = { tagAll = it },
                                    label = { Text("标签") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { vm.setAllTags(tagAll); showTagAll = false }) { Text("全部改用这个") }
                        },
                        dismissButton = { TextButton(onClick = { showTagAll = false }) { Text("取消") } },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { vm.importAll(onImported) },
                        enabled = state.items.isNotEmpty() && !state.importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            when {
                                state.importing -> "写入中…"
                                else -> "全部导入 ${state.items.size} 条"
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitCard(
    index: Int,
    item: SplitNote,
    onChangeTitle: (String) -> Unit,
    onChangeBody: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onRemoveNote: () -> Unit,
    onAddQuestion: (QuizType) -> Unit,
    vm: SplitPreviewViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(Modifier.weight(1f))
            TextButton(onClick = onRemoveNote) { Text("删掉") }
        }

        OutlinedTextField(
            value = item.title,
            onValueChange = onChangeTitle,
            singleLine = true,
            label = { Text("标题") },
            modifier = Modifier.fillMaxWidth(),
        )

        if (item.tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.tags.forEach { tag ->
                    Text(
                        "#$tag",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = item.body,
            onValueChange = onChangeBody,
            minLines = 3,
            label = { Text("正文（可改公式）") },
            modifier = Modifier.fillMaxWidth(),
        )

        Text("题目 ${item.questions.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        item.questions.forEachIndexed { qi, q ->
            QuestionEditor(
                q = q,
                index = index,
                qIndex = qi,
                vm = vm,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { onAddQuestion(QuizType.FILL) }) { Text("+ 填空") }
            TextButton(onClick = { onAddQuestion(QuizType.MCQ) }) { Text("+ 选择") }
            TextButton(onClick = { onAddQuestion(QuizType.BOOL) }) { Text("+ 判断") }
        }
    }
}

@Composable
private fun QuestionEditor(
    q: SplitQuestion,
    index: Int,
    qIndex: Int,
    vm: SplitPreviewViewModel,
) {
    var editing by remember { mutableStateOf(false) }
    val dark = LocalMnemoDark.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (q.type) {
                    QuizType.FILL -> "填空"
                    QuizType.MCQ -> "选择"
                    QuizType.BOOL -> "判断"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Box(Modifier.weight(1f))
            TextButton(onClick = { editing = !editing }) {
                Text(if (editing) "看效果" else "改", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { vm.removeQuestion(index, qIndex) }) {
                Text("移除", style = MaterialTheme.typography.labelSmall)
            }
        }

        QuizWebView(
            stem = q.stem,
            options = q.options,
            type = q.type,
            selected = -1,
            answerIndex = q.answerIndex,
            submitted = true,
            enabled = false,
            dark = dark,
            onSelect = {},
            explanation = q.explanation,
        )

        if (editing) {
        OutlinedTextField(
            value = q.stem,
            onValueChange = { vm.setQuestionStem(index, qIndex, it) },
            label = { Text("题干，空位写 ___") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        when (q.type) {
            QuizType.MCQ -> {
                q.options.forEachIndexed { oi, opt ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = q.answerIndex == oi,
                            onClick = { vm.setQuestionAnswerIndex(index, qIndex, oi) },
                        )
                        OutlinedTextField(
                            value = opt,
                            onValueChange = { vm.setOption(index, qIndex, oi, it) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { vm.removeOption(index, qIndex, oi) },
                            enabled = q.options.size > 2,
                        ) { Text("×") }
                    }
                }
                TextButton(onClick = { vm.addOption(index, qIndex) }) { Text("+ 选项") }
                Text(
                    "点左边的圆点设为正确答案；答案存的是选项原文",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            QuizType.FILL -> OutlinedTextField(
                value = q.answerText,
                onValueChange = { vm.setQuestionAnswer(index, qIndex, it) },
                label = { Text("答案（纯文本，照着能敲）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            QuizType.BOOL -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.setQuestionAnswer(index, qIndex, "true") },
                    colors = if (q.answerText == "true")
                        ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    else ButtonDefaults.outlinedButtonColors(),
                ) { Text("答案：对") }
                OutlinedButton(
                    onClick = { vm.setQuestionAnswer(index, qIndex, "false") },
                    colors = if (q.answerText == "false")
                        ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    else ButtonDefaults.outlinedButtonColors(),
                ) { Text("答案：错") }
            }
        }

        OutlinedTextField(
            value = q.explanation,
            onValueChange = { vm.setQuestionExplanation(index, qIndex, it) },
            label = { Text("解析（可空）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }
}
