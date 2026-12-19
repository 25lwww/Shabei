package io.mnemo.app.ui.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.grade.Verdict
import io.mnemo.app.render.MarkdownView
import io.mnemo.app.ui.quiz.QuizWebView
import io.mnemo.app.ui.theme.LocalMnemoDark
import io.mnemo.app.ui.theme.LocalMnemoExtras
import kotlinx.coroutines.delay
import io.mnemo.app.ui.icons.MnemoIcons
import io.mnemo.app.ui.theme.MnemoShape

@Composable
fun ReviewScreen(
    container: AppContainer,
    onClose: () -> Unit,
) {
    val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val dark = LocalMnemoDark.current

    LaunchedEffect(state.lastFeedback) {
        if (state.lastFeedback != null) {
            delay(1_200)
            vm.dismissFeedback()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(MnemoIcons.Close, contentDescription = "结束") }
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        state.sprintMode -> if (state.total == 0) "冲刺" else "冲刺 ${state.position} / ${state.total}"
                        state.planTotal == 0 -> "复习"
                        else -> "${state.position} / ${state.planTotal}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    if (state.sprintMode) "不计入复习安排 · 只做练习"
                    else when (state.phase) {
                        ReviewPhase.RECALL -> "第一步 · 先回忆"
                        ReviewPhase.CHECK -> "第二步 · 核对原文"
                        ReviewPhase.QUIZ -> "第三步 · 做题"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (state.answered > 0) {
                Text(
                    "对 ${state.correct} · 错 ${state.answered - state.correct}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
        LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            ReviewPhase.entries.forEach { phase ->
                val active = state.phase == phase
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (active) 18.dp else 6.dp, 6.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape,
                        ),
                )
            }
        }

        when {
            state.loaded && state.finished && state.answered == 0 -> EmptyQueue(onClose)
            state.finished -> Summary(state.answered, state.correct, state.coinsEarned, state.streak, state.quote, state.sprintMode, onClose)
            else -> {
                Body(state, vm, dark, Modifier.weight(1f))
                ActionBar(state, vm)
            }
        }
    }
}

/**
 * 三个阶段互斥渲染：回忆阶段绝不露正文，做题阶段绝不露正文——
 * 上一版把正文和题目放在同一屏，等于把答案摆在题面上。
 */
@Composable
private fun Body(
    state: ReviewUiState,
    vm: ReviewViewModel,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val item = state.current ?: return
    Box(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer, MnemoShape.card)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.isNew) {
                    Text(
                        "新",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                item.tags.take(3).forEach {
                    Text("#$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { "（无标题）" },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                // 核对阶段发现其实没想起来：右上角小字改判，旁边给撤销
                if (state.phase == ReviewPhase.CHECK && state.recalledYes) {
                    if (state.checkForgot) {
                        Text(
                            "已记为忘记",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = vm::undoForgotInCheck) {
                            Text("撤销", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        TextButton(onClick = vm::markForgotInCheck) {
                            Text(
                                "忘记了",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            if (state.leechWarning) {
                Text(
                    "这条已经忘记 ${item.lapses} 次了，考虑拆成两条更小的知识点",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            AnimatedContent(
                targetState = state.phase,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "phase",
            ) { phase -> when (phase) {
                ReviewPhase.RECALL -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "先在脑子里把这条内容过一遍",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "想不起来也没关系，点「忘记了」照样往下走",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                ReviewPhase.CHECK -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "核对一下刚才想的",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    MarkdownView(
                        markdown = item.body,
                        dark = dark,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 140.dp,
                        maxHeight = 3000.dp,
                    )
                }

                ReviewPhase.QUIZ -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val quiz = state.quiz
                    if (state.quizLoading) {
                        Text("正在取题…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                    } else if (quiz != null) {
                        QuizBlock(quiz, state, vm, dark)
                    }
                }
            } }
        }

        if (state.lastFeedback != null) {
            Text(
                state.lastFeedback.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(MaterialTheme.colorScheme.primaryContainer, MnemoShape.pill)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ActionBar(state: ReviewUiState, vm: ReviewViewModel) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        when (state.phase) {
            ReviewPhase.RECALL -> Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { vm.answerRecall(false) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) { Text("忘记了", color = scheme.error) }
                Button(
                    onClick = { vm.answerRecall(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) { Text("还记得") }
            }

            ReviewPhase.CHECK -> Button(
                onClick = vm::goToQuiz,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) { Text("下一步 · 做题") }

            ReviewPhase.QUIZ -> when {
                state.quizLoading -> Text(
                    "正在取题…",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.outline,
                    modifier = Modifier.align(Alignment.Center),
                )

                state.quiz == null -> Button(
                    onClick = { vm.next() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) { Text("下一个") }

                !state.submitted -> Button(
                    onClick = vm::submit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    enabled = when (state.quiz.type) {
                        QuizType.FILL -> state.fillInput.isNotBlank()
                        QuizType.MCQ -> state.choice >= 0
                        QuizType.BOOL -> state.boolPick != null
                    },
                ) { Text("提交") }

                else -> Button(
                    onClick = { vm.next() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) { Text(if (state.index + 1 >= state.total) "完成" else "下一个知识点") }
            }
        }
    }
}

@Composable
private fun QuizBlock(quiz: Quiz, state: ReviewUiState, vm: ReviewViewModel, dark: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val report = state.report
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        QuizWebView(
            stem = quiz.stem,
            options = quiz.options,
            type = quiz.type,
            selected = state.choice,
            answerIndex = quiz.answerIndex,
            submitted = report != null,
            enabled = report == null,
            dark = dark,
            onSelect = vm::setChoice,
            explanation = quiz.explanation,
        )

        when (quiz.type) {
            QuizType.FILL -> OutlinedTextField(
                value = state.fillInput,
                onValueChange = vm::setFillInput,
                singleLine = true,
                label = { Text("填空") },
                enabled = report == null,
                modifier = Modifier.fillMaxWidth(),
            )
            QuizType.MCQ -> Unit
            QuizType.BOOL -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val answer = quiz.answerText == "true"
                listOf(true to "对", false to "错").forEach { (v, label) ->
                    val selected = state.boolPick == v
                    val mark = report != null && v == answer
                    OutlinedButton(
                        onClick = { vm.setBool(v) },
                        enabled = report == null,
                        modifier = Modifier.weight(1f),
                        colors = if (mark || selected) ButtonDefaults.outlinedButtonColors(
                            containerColor = if (mark) scheme.primaryContainer else scheme.secondaryContainer,
                        ) else ButtonDefaults.outlinedButtonColors(),
                    ) { Text(label) }
                }
            }
        }

        if (report != null) {
            val (label, color) = when (report.verdict) {
                Verdict.CORRECT -> "答对" to scheme.primary
                Verdict.CLOSE -> "接近，算对" to scheme.tertiary
                Verdict.WRONG -> "答错" to scheme.error
                Verdict.SKIPPED -> "跳过了" to scheme.outline
            }
            Text(label, style = MaterialTheme.typography.titleSmall, color = color)
            if (quiz.type == QuizType.FILL && report.verdict != Verdict.CORRECT) {
                Text("答案：${quiz.answerText}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EmptyQueue(onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(MnemoIcons.DoneAll, contentDescription = null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
        Text("今天没有要复习的", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
        Text(
            "加几条知识点，新卡会按每天的新学上限排进来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        OutlinedButton(onClick = onClose, modifier = Modifier.padding(top = 16.dp)) { Text("回去") }
    }
}

@Composable
private fun Summary(
    answered: Int,
    correct: Int,
    coinsEarned: Int,
    streak: Int,
    quote: String?,
    sprint: Boolean,
    onClose: () -> Unit,
) {
    val rate = if (answered == 0) 0 else (correct * 100) / answered
    Column(
        modifier = Modifier.fillMaxSize().padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(MnemoIcons.DoneAll, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text("这一组做完了", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
        Text(
            "$answered 张 · 答对 $correct · 正确率 $rate%",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            if (sprint) "冲刺只做练习，今天的复习安排没有被改动。"
            else if (rate < 60) "错得多，明天这几张会更早出现。"
            else "稳住了，间隔会按曲线拉开。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (coinsEarned > 0) {
            Text(
                "已打卡 · +$coinsEarned 金币 · 连续 $streak 天",
                style = MaterialTheme.typography.titleSmall,
                color = LocalMnemoExtras.current.coin,
                modifier = Modifier.padding(top = 14.dp),
            )
        } else if (streak > 0) {
            Text(
                "今天已打过卡 · 连续 $streak 天",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        if (!quote.isNullOrBlank()) {
            Text(
                quote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp, start = 10.dp, end = 10.dp),
            )
        }
        Button(onClick = onClose, modifier = Modifier.padding(top = 18.dp)) { Text("回去") }
    }
}
