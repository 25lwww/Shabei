package io.mnemo.app.ui.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.data.QuizType
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.ui.theme.LocalMnemoDark

/**
 * 题目编辑器（题库页与拆分预览共用形状）：默认看渲染效果，点「改」才展开输入框。
 * 答案字段是纯文本——用户敲得出来；题干与选项走 KaTeX 渲染。
 */
@Composable
fun QuizEditorCard(
    quiz: Quiz,
    index: Int,
    onChange: (Quiz) -> Unit,
    onDelete: () -> Unit,
    onConvert: (QuizType) -> Unit = {},
) {
    var editing by remember { mutableStateOf(false) }
    var converting by remember { mutableStateOf(false) }
    val dark = LocalMnemoDark.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "  " + when (quiz.type) {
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
            TextButton(onClick = { converting = true }) { Text("换", style = MaterialTheme.typography.labelSmall) }
            TextButton(onClick = onDelete) { Text("删", style = MaterialTheme.typography.labelSmall) }
        }

        if (converting) {
            val others = QuizType.entries.filter { it != quiz.type }
            AlertDialog(
                onDismissRequest = { converting = false },
                title = { Text("换成什么题型") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "让 AI 按新题型重写这道题，考点与答案不变；原题会被替换。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        others.forEach { t ->
                            TextButton(onClick = { converting = false; onConvert(t) }) {
                                Text(
                                    when (t) {
                                        QuizType.FILL -> "改成填空"
                                        QuizType.MCQ -> "改成选择"
                                        QuizType.BOOL -> "改成判断"
                                    },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { converting = false }) { Text("取消") }
                },
            )
        }

        QuizWebView(
            stem = quiz.stem,
            options = quiz.options,
            type = quiz.type,
            selected = -1,
            answerIndex = quiz.answerIndex,
            submitted = true,
            enabled = false,
            dark = dark,
            onSelect = {},
            explanation = quiz.explanation,
        )

        if (editing) {
            OutlinedTextField(
                value = quiz.stem,
                onValueChange = { onChange(quiz.copy(stem = it)) },
                label = { Text("题干，空位写 ___") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            when (quiz.type) {
                QuizType.MCQ -> {
                    quiz.options.forEachIndexed { oi, opt ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = quiz.answerIndex == oi,
                                onClick = { onChange(quiz.copy(answerIndex = oi)) },
                            )
                            OutlinedTextField(
                                value = opt,
                                onValueChange = { v ->
                                    val opts = quiz.options.toMutableList()
                                    if (oi in opts.indices) {
                                        opts[oi] = v
                                        onChange(quiz.copy(options = opts))
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    if (quiz.options.size <= 2) return@TextButton
                                    val opts = quiz.options.toMutableList()
                                    opts.removeAt(oi)
                                    val ans = when {
                                        oi == quiz.answerIndex -> 0
                                        oi < quiz.answerIndex -> quiz.answerIndex - 1
                                        else -> quiz.answerIndex
                                    }
                                    onChange(quiz.copy(options = opts, answerIndex = ans.coerceIn(0, opts.lastIndex)))
                                },
                            ) { Text("×") }
                        }
                    }
                    TextButton(onClick = { onChange(quiz.copy(options = quiz.options + "新选项")) }) { Text("+ 选项") }
                }

                QuizType.FILL -> OutlinedTextField(
                    value = quiz.answerText,
                    onValueChange = { onChange(quiz.copy(answerText = it)) },
                    label = { Text("答案（纯文本）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                QuizType.BOOL -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onChange(quiz.copy(answerText = "true")) },
                        colors = if (quiz.answerText == "true")
                            ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        else ButtonDefaults.outlinedButtonColors(),
                    ) { Text("答案：对") }
                    OutlinedButton(
                        onClick = { onChange(quiz.copy(answerText = "false")) },
                        colors = if (quiz.answerText == "false")
                            ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        else ButtonDefaults.outlinedButtonColors(),
                    ) { Text("答案：错") }
                }
            }

            OutlinedTextField(
                value = quiz.explanation,
                onValueChange = { onChange(quiz.copy(explanation = it)) },
                label = { Text("解析（可空）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                "答案：" + when (quiz.type) {
                    QuizType.MCQ -> quiz.options.getOrElse(quiz.answerIndex) { "?" }
                    QuizType.BOOL -> if (quiz.answerText == "true") "对" else "错"
                    QuizType.FILL -> quiz.answerText
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
