package io.mnemo.app.ui.notes

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.mnemo.app.AppContainer
import io.mnemo.app.render.MarkdownView
import io.mnemo.app.ui.components.InlineMessage
import io.mnemo.app.ui.components.MessageTone
import io.mnemo.app.ui.theme.LocalMnemoDark
import io.mnemo.app.util.Files
import io.mnemo.app.util.ImageIntake
import io.mnemo.app.util.importer.DocumentImporter
import kotlinx.coroutines.launch
import io.mnemo.app.ui.icons.MnemoIcons

@Composable
fun NoteEditorScreen(
    container: AppContainer,
    noteId: Long,
    onDone: () -> Unit,
    onSplit: (text: String, noteId: Long, tags: List<String>) -> Unit,
) {
    val app = LocalContext.current.applicationContext as Application
    val vm: NoteEditorViewModel = viewModel(
        key = "editor-$noteId",
        factory = NoteEditorViewModel.Factory(app, container, noteId),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val dark = LocalMnemoDark.current

    var preview by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) vm.runOcr(context, uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.runOcr(context, uri)
    }
    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importDocument(context, uri, Files.displayName(context, uri), context.contentResolver.getType(uri))
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDone) { Icon(MnemoIcons.ArrowBack, contentDescription = "返回") }
                Text(
                    if (noteId > 0) "编辑" else "新建知识点",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { preview = !preview }) {
                    Icon(
                        if (preview) MnemoIcons.Done else MnemoIcons.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(if (preview) "  改内容" else "  预览")
                }
                TextButton(onClick = vm::save, enabled = state.canSave) { Text("保存") }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (preview) {
                Column(
                    modifier = Modifier.fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                ) {
                    MarkdownView(
                        markdown = state.body,
                        dark = dark,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 240.dp,
                        maxHeight = 8000.dp,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InlineMessage(
                        text = state.message,
                        tone = MessageTone.INFO,
                        onDismiss = vm::consumeMessage,
                    )
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = vm::setTitle,
                        singleLine = true,
                        label = { Text("标题（可空）") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = state.tagDraft,
                        onValueChange = vm::setTagDraft,
                        singleLine = true,
                        label = { Text("加标签，回车确认") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            TextButton(onClick = vm::commitTags) { Text("加") }
                        },
                    )
                    if (state.tags.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.tags) { t ->
                                InputChip(
                                    selected = true,
                                    onClick = { vm.removeTag(t) },
                                    label = { Text("#$t") },
                                    trailingIcon = {
                                        Icon(MnemoIcons.Close, contentDescription = null, Modifier.size(14.dp))
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.body,
                        onValueChange = vm::setBody,
                        label = { Text("正文 · 支持 Markdown、\$公式\$、代码块") },
                        minLines = 10,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val (uri, _) = ImageIntake.newCameraUri(context)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(MnemoIcons.PhotoCamera, contentDescription = "拍照识别")
                        }
                        FilledTonalIconButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(MnemoIcons.Image, contentDescription = "从相册识别")
                        }
                        FilledTonalButton(
                            onClick = { docLauncher.launch(DocumentImporter.mimeTypes) },
                            modifier = Modifier.heightIn(min = 40.dp).widthIn(max = 118.dp),
                        ) {
                            Icon(MnemoIcons.FileUpload, contentDescription = null, Modifier.size(15.dp))
                            Text(" 导入", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onSplit(state.body, state.noteId, state.tags) },
                            enabled = state.body.isNotBlank() && !state.ocrBusy,
                            modifier = Modifier.heightIn(min = 40.dp).widthIn(max = 118.dp),
                        ) {
                            Icon(MnemoIcons.AutoAwesome, contentDescription = null, Modifier.size(15.dp))
                            Text(" AI 解析", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (state.ocrBusy) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("识别中…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        "截图或文件，内容追加到正文末尾",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )

                    Text(
                        "公式写法：行内 \$E=mc^2\$，独占一行用 \$\$…\$\$。docx 里的 Word 公式会按结构转成 LaTeX，" +
                            "图片 OCR 拿不到这个精度。导入结果先当草稿，改完再保存。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                }
            }
        }
    }
}
