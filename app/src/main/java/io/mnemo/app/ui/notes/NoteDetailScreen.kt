package io.mnemo.app.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.render.MarkdownView
import io.mnemo.app.ui.theme.LocalMnemoDark
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.mnemo.app.worker.QuizWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import io.mnemo.app.ui.icons.MnemoIcons

@Composable
fun NoteDetailScreen(
    container: AppContainer,
    noteId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onManageQuizzes: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dark = LocalMnemoDark.current
    var confirmDelete by remember { mutableStateOf(false) }

    val note by produceState<Note?>(initialValue = null, noteId) {
        value = container.noteDao.getById(noteId)
    }
    val quizCount by produceState(initialValue = 0, noteId) {
        value = container.quizDao.countFor(noteId)
    }
    val quizError by produceState(initialValue = null as String?, noteId) {
        value = container.settingsStore.quizError(noteId).first()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(MnemoIcons.ArrowBack, contentDescription = "返回") }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    note?.title?.ifBlank { null } ?: "知识点",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                val tags = note?.tags.orEmpty()
                Text(
                    buildString {
                        if (tags.isNotEmpty()) append(tags.joinToString(" · ") { "#$it" })
                        if (tags.isNotEmpty()) append("   ")
                        append(if (quizCount > 0) "已有 $quizCount 道题" else "还没题")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(MnemoIcons.Edit, contentDescription = "编辑", Modifier.size(20.dp))
            }
            TextButton(onClick = onManageQuizzes) { Text("题库") }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(MnemoIcons.Delete, contentDescription = "删除", Modifier.size(20.dp))
            }
        }

        if (quizError != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "上次出题失败：$quizError",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    val req = OneTimeWorkRequestBuilder<QuizWorker>()
                        .setInputData(workDataOf(QuizWorker.KEY_NOTE_ID to noteId))
                        .build()
                    WorkManager.getInstance(container.context).enqueueUniqueWork(
                        QuizWorker.uniqueName(noteId),
                        ExistingWorkPolicy.REPLACE,
                        req,
                    )
                }) { Text("重试") }
            }
        }

        val current = note
        if (current != null) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
            ) {
                MarkdownView(
                    markdown = current.body,
                    dark = dark,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 200.dp,
                    maxHeight = 8000.dp,
                )
            }
        }
    }

    if (confirmDelete && note != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这条？") },
            text = { Text("复习记录会一起删掉，不能撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val n = note
                    if (n != null) scope.launch {
                        container.noteDao.delete(n)
                        onBack()
                    }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("留着") } },
        )
    }
}
