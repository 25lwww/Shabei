package io.mnemo.app.ui.quiz

import android.app.Application
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.ui.components.InlineMessage
import io.mnemo.app.ui.components.MessageTone
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape

internal fun defaultPromptFor(type: QuizType): String = when (type) {
    QuizType.FILL -> "答案要短，能直接敲出来（一个数、一个式子或一个词）。"
    QuizType.MCQ -> "四个选项要似是而非，正确答案位置随机，不要总在第一个。"
    QuizType.BOOL -> "题干要能明确判断真假，避免模糊表述。"
}

/** 点一下手动加，长按让 AI 生成该题型。 */
@Composable
private fun TypeAddChip(label: String, onTap: () -> Unit, onLong: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(MnemoShape.chip)
            .combinedClickable(onClick = onTap, onLongClick = onLong)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun QuizManageScreen(
    container: AppContainer,
    noteId: Long,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as Application
    val vm: QuizManageViewModel = viewModel(
        key = "quiz-$noteId",
        factory = QuizManageViewModel.Factory(app, container, noteId),
    )
    val quizzes by vm.quizzes.collectAsStateWithLifecycle()
    val regen by vm.regen.collectAsStateWithLifecycle()
    val generating by vm.generating.collectAsStateWithLifecycle()
    val genError by vm.genError.collectAsStateWithLifecycle()
    var genType by remember { mutableStateOf<QuizType?>(null) }
    var genPrompt by remember { mutableStateOf("") }

    genType?.let { t ->
        AlertDialog(
            onDismissRequest = { if (!generating) genType = null },
            title = {
                Text(
                    "让 AI 出一道" + when (t) {
                        QuizType.FILL -> "填空题"
                        QuizType.MCQ -> "选择题"
                        QuizType.BOOL -> "判断题"
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = genPrompt,
                        onValueChange = { genPrompt = it },
                        label = { Text("提示词（可改）") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "题干会带上知识点正文，你只需要补充对题目的要求。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.generateOne(t, genPrompt); genType = null },
                    enabled = !generating,
                ) { Text("生成") }
            },
            dismissButton = {
                TextButton(onClick = { genType = null }, enabled = !generating) { Text("取消") }
            },
        )
    }

    if (regen != QuizManageViewModel.Regen.IDLE) {
        val running = regen == QuizManageViewModel.Regen.RUNNING
        AlertDialog(
            // 生成中不许点外面关掉
            onDismissRequest = { if (!running) vm.dismissRegen() },
            title = {
                Text(
                    when (regen) {
                        QuizManageViewModel.Regen.RUNNING -> "正在生成…"
                        QuizManageViewModel.Regen.DONE -> "生成完成"
                        else -> "生成失败"
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (running) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            "模型在按正文出题，几十秒内完成。期间可以放着不管。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    } else {
                        Text(
                            if (regen == QuizManageViewModel.Regen.DONE)
                                "新题已经加进来了，旧题都还在。"
                            else
                                "没生成出来，多半是接口或网络。可回详情页看具体原因再重试。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                if (!running) {
                    TextButton(onClick = {
                        vm.dismissRegen()
                        if (regen == QuizManageViewModel.Regen.FAILED) onBack()
                    }) { Text(if (regen == QuizManageViewModel.Regen.DONE) "完成" else "关闭") }
                }
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(MnemoIcons.ArrowBack, contentDescription = "返回") }
            Column(Modifier.weight(1f)) {
                Text("题库", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${quizzes.size} 道题 · 改动即时保存",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            TextButton(onClick = vm::regenerate) { Text("重新生成") }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TypeAddChip(
                "+ 填空",
                onTap = { vm.add(QuizType.FILL) },
                onLong = { genPrompt = defaultPromptFor(QuizType.FILL); genType = QuizType.FILL },
            )
            TypeAddChip(
                "+ 选择",
                onTap = { vm.add(QuizType.MCQ) },
                onLong = { genPrompt = defaultPromptFor(QuizType.MCQ); genType = QuizType.MCQ },
            )
            TypeAddChip(
                "+ 判断",
                onTap = { vm.add(QuizType.BOOL) },
                onLong = { genPrompt = defaultPromptFor(QuizType.BOOL); genType = QuizType.BOOL },
            )
        }
        Text(
            "点一下自己加；长按让 AI 生成这个题型（可改提示词）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        if (generating) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp))
        }
        genError?.let {
            InlineMessage(
                text = it,
                tone = MessageTone.ERROR,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                onDismiss = vm::clearGenError,
            )
        }

        if (quizzes.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(30.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("这条还没有题", style = MaterialTheme.typography.titleSmall)
                Text(
                    "点上面的「+」自己出，或者「重新生成」让模型按正文重出一批。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(quizzes, key = { _, q -> q.id }) { index, quiz ->
                    QuizEditorCard(
                        quiz = quiz,
                        index = index,
                        onChange = vm::update,
                        onDelete = { vm.delete(quiz) },
                        onConvert = { t -> vm.convert(quiz, t) },
                    )
                }
            }
        }
    }
}
