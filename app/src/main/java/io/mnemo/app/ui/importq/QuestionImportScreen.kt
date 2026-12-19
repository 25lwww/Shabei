package io.mnemo.app.ui.importq

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.llm.ParsedQuestion
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.mnemo.app.ui.components.InlineMessage
import io.mnemo.app.ui.components.MessageTone
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape
import io.mnemo.app.util.Files
import io.mnemo.app.util.importer.DocumentImporter

/**
 * 题目导入：粘一段题库 / 选个文件 → 解析成结构化题目 → 每题标好「挂到哪个知识点」→ 一次性写入。
 * 只追加，不动已有题目与正文。
 */
@Composable
fun QuestionImportScreen(
    container: AppContainer,
    onClose: () -> Unit,
    onImported: () -> Unit,
) {
    val vm: QuestionImportViewModel = viewModel(factory = QuestionImportViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    var showTagAll by remember { mutableStateOf(false) }
    var tagAll by remember { mutableStateOf("") }
    val context = LocalContext.current
    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.loadFile(context, uri, Files.displayName(context, uri), context.contentResolver.getType(uri))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(MnemoIcons.Close, contentDescription = "关闭") }
            Column(Modifier.weight(1f)) {
                Text("导入题目", style = MaterialTheme.typography.titleMedium)
                Text(
                    "AI 解析后自动归到已有知识点，没有就新建",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }

        InlineMessage(
            text = state.error,
            tone = MessageTone.ERROR,
            modifier = Modifier.padding(horizontal = 16.dp),
            onDismiss = vm::clearError,
        )

        if (state.items.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = state.text,
                    onValueChange = vm::setText,
                    label = { Text("粘贴题目（题干 / 选项 / 答案 / 解析都行）") },
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { docLauncher.launch(DocumentImporter.mimeTypes) },
                        enabled = !state.busy,
                    ) {
                        Icon(MnemoIcons.FileUpload, contentDescription = null, Modifier.size(16.dp))
                        Text(" 选文件")
                    }
                    Button(
                        onClick = vm::parse,
                        enabled = state.text.isNotBlank() && !state.busy,
                    ) {
                        if (state.busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(MnemoIcons.AutoAwesome, contentDescription = null, Modifier.size(16.dp))
                        Text(
                            if (state.busy && state.chunkTotal > 0) "  解析 ${state.chunkDone + 1}/${state.chunkTotal}"
                            else "  AI 解析",
                        )
                    }
                }
                Text(
                    "支持 docx / pdf / md / txt。题库里有答案和解析最好，没有的话模型会补。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(state.items) { index, item ->
                    QuestionCard(item, onRemove = { vm.remove(index) })
                }
            }
            if (showTagAll) {
                AlertDialog(
                    onDismissRequest = { showTagAll = false },
                    title = { Text("统一标签") },
                    text = {
                        Column {
                            Text("这批题归属的知识点标签全部改成同一个。", style = MaterialTheme.typography.bodySmall)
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
                TextButton(onClick = { showTagAll = true }) { Text("统一标签") }
                Text(
                    "共 ${state.items.size} 题 · 新建 ${state.items.count { !it.existing }} 个知识点",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { vm.commit(onImported) }, enabled = !state.busy) {
                    Text(if (state.busy) "写入中…" else "全部导入")
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(item: ParsedQuestion, onRemove: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (item.type) {
                    QuizType.FILL -> "填空"
                    QuizType.MCQ -> "选择"
                    QuizType.BOOL -> "判断"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                "  → " + item.knowledgeTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (item.existing) "（已有）" else "（新建）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Column(Modifier.weight(1f)) {}
            TextButton(onClick = onRemove) { Text("移除", style = MaterialTheme.typography.labelSmall) }
        }
        Text(item.stem, style = MaterialTheme.typography.bodyMedium)
        Text(
            when (item.type) {
                QuizType.MCQ -> "答案：" + item.options.getOrElse(item.answerIndex) { "?" }
                QuizType.BOOL -> "答案：" + if (item.answerText == "true") "对" else "错"
                QuizType.FILL -> "答案：" + item.answerText
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (item.explanation.isNotBlank()) {
            Text(
                item.explanation,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
