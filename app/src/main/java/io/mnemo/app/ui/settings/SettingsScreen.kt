package io.mnemo.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.mnemo.app.AppContainer
import io.mnemo.app.data.AppSettings
import io.mnemo.app.data.Backup
import io.mnemo.app.data.Usage
import io.mnemo.app.util.CheckReport
import io.mnemo.app.worker.RefreshScheduler
import io.mnemo.app.util.DataCheck
import io.mnemo.app.data.llm.ApiConfig
import io.mnemo.app.data.llm.LlmClient
import io.mnemo.app.ui.components.SectionHeader
import kotlinx.coroutines.launch
import java.time.LocalDate
import io.mnemo.app.ui.icons.MnemoIcons

@Composable
fun SettingsScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    val settings by container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var baseDraft by remember(settings.apiBaseUrl) { mutableStateOf(settings.apiBaseUrl) }
    var modelDraft by remember(settings.apiModel) { mutableStateOf(settings.apiModel) }
    var keyDraft by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(false) }
    var mergeMode by remember { mutableStateOf(false) }
    var fillDraft by remember(settings.quizFill) { mutableStateOf(settings.quizFill.toString()) }
    var mcqDraft by remember(settings.quizMcq) { mutableStateOf(settings.quizMcq.toString()) }
    var boolDraft by remember(settings.quizBool) { mutableStateOf(settings.quizBool.toString()) }
    var refreshDraft by remember(settings.refreshEveryDays) {
        mutableStateOf(if (settings.refreshEveryDays > 0) settings.refreshEveryDays.toString() else "")
    }
    LaunchedEffect(Unit) { hasKey = container.apiConfigStore.cachedKey().isNotBlank() }
    var capDraft by remember(settings.reviewCap) { mutableStateOf(settings.reviewCap.toString()) }
    var newDraft by remember(settings.newCap) { mutableStateOf(settings.newCap.toString()) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val r = Backup.export(context, container, uri)
            busy = false
            snackbar.showSnackbar(
                r.fold({ "已导出 $it 条知识点" }, { "导出失败：${it.message}" }),
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val r = Backup.import(
                context, container, uri,
                if (mergeMode) Backup.Mode.MERGE else Backup.Mode.REPLACE,
            )
            mergeMode = false
            busy = false
            snackbar.showSnackbar(
                r.fold({ "已导入 $it 条知识点" }, { "导入失败：${it.message}" }),
            )
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("设置", style = MaterialTheme.typography.headlineMedium)

            SectionHeader(title = "外观", modifier = Modifier.padding(top = 14.dp))
            val modes = listOf("跟随系统", "浅色", "深色")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEachIndexed { index, label ->
                    FilterChip(
                        selected = settings.themeMode == index,
                        onClick = { scope.launch { container.settingsStore.setThemeMode(index) } },
                        label = { Text(label) },
                    )
                }
            }
            SwitchRow("跟随系统壁纸取色", settings.dynamicColor) {
                scope.launch { container.settingsStore.setDynamicColor(it) }
            }

            SectionHeader(title = "每日上限", modifier = Modifier.padding(top = 18.dp))
            Text(
                "复习上限与每天最多进几张新卡。超出的顺延到明天，不累计欠账。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = capDraft,
                    onValueChange = { v -> capDraft = v.filter(Char::isDigit).take(3) },
                    label = { Text("复习上限 5–300") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = newDraft,
                    onValueChange = { v -> newDraft = v.filter(Char::isDigit).take(2) },
                    label = { Text("新学上限 0–60") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(onClick = {
                capDraft.toIntOrNull()?.let { scope.launch { container.settingsStore.setReviewCap(it) } }
                newDraft.toIntOrNull()?.let { scope.launch { container.settingsStore.setNewCap(it) } }
                scope.launch { snackbar.showSnackbar("上限已更新") }
            }) { Text("保存上限") }

            val usage by container.usageStore.usage.collectAsStateWithLifecycle(initialValue = Usage())
            Text(
                "累计调用 ${usage.calls} 次 · 输入 ${usage.tokensIn} / 输出 ${usage.tokensOut} tokens · 约 ¥%.2f（按每百万 ¥1/¥2 估）"
                    .format(usage.estimatedCostCny()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = {
                    scope.launch {
                        container.usageStore.reset()
                        snackbar.showSnackbar("用量已清零")
                    }
                }) { Text("清零用量") }
            }

            SectionHeader(title = "题库自动更新", modifier = Modifier.padding(top = 18.dp))
            Text(
                "只给「已标记」的知识点追加新题；未标记的绝不碰，已有的题也不会被覆盖。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "关", 1 to "每日", 7 to "每周", 30 to "每月").forEach { (d, label) ->
                    FilterChip(
                        selected = settings.refreshEveryDays == d,
                        onClick = {
                            scope.launch {
                                container.settingsStore.setRefreshEveryDays(d)
                                RefreshScheduler.reschedule(context.applicationContext)
                                snackbar.showSnackbar(if (d == 0) "已关闭自动更新" else "每 $d 天更新已标记的知识点")
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = refreshDraft,
                    onValueChange = { refreshDraft = it.filter(Char::isDigit).take(3) },
                    label = { Text("自定义天数") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    val d = refreshDraft.toIntOrNull() ?: 0
                    scope.launch {
                        container.settingsStore.setRefreshEveryDays(d)
                        RefreshScheduler.reschedule(context.applicationContext)
                        snackbar.showSnackbar(if (d <= 0) "已关闭" else "每 $d 天更新已标记的知识点")
                    }
                }) { Text("用这个") }
            }

            SectionHeader(title = "数据体检", modifier = Modifier.padding(top = 18.dp))
            var report by remember { mutableStateOf<CheckReport?>(null) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { scope.launch { report = DataCheck.inspect(container) } },
                    enabled = !busy,
                ) { Text("检查") }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val r = DataCheck.repair(container)
                            report = r
                            snackbar.showSnackbar("已清理，剩 ${r.notesWithoutQuiz} 条没题的知识点")
                        }
                    },
                    enabled = !busy,
                ) { Text("清理") }
            }
            report?.let { r ->
                Text(
                    when {
                        r.clean -> "没有发现问题。"
                        else -> "孤儿调度 ${r.orphanCards} · 空题 ${r.emptyQuizzes} · 重复题 ${r.duplicateQuizzes} · 无题知识点 ${r.notesWithoutQuiz}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (r.clean) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error,
                )
            }

            SectionHeader(title = "出题配比", modifier = Modifier.padding(top = 18.dp))
            Text(
                "每条知识点要几道题。全填 0 会退回默认（2 填空 / 1 选择 / 1 判断）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fillDraft,
                    onValueChange = { fillDraft = it.filter(Char::isDigit).take(1) },
                    label = { Text("填空") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = mcqDraft,
                    onValueChange = { mcqDraft = it.filter(Char::isDigit).take(1) },
                    label = { Text("选择") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = boolDraft,
                    onValueChange = { boolDraft = it.filter(Char::isDigit).take(1) },
                    label = { Text("判断") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(onClick = {
                scope.launch {
                    val f = fillDraft.toIntOrNull() ?: settings.quizFill
                    val m = mcqDraft.toIntOrNull() ?: settings.quizMcq
                    val b = boolDraft.toIntOrNull() ?: settings.quizBool
                    // 三项全 0 会让模型一道题都不出，题库直接空掉；这里兜回默认
                    val zeroed = f == 0 && m == 0 && b == 0
                    container.settingsStore.setQuizMix(if (zeroed) 2 else f, if (zeroed) 1 else m, if (zeroed) 1 else b)
                    if (zeroed) {
                        fillDraft = "2"; mcqDraft = "1"; boolDraft = "1"
                    }
                    snackbar.showSnackbar(if (zeroed) "全 0 会没题，已回退默认 2/1/1" else "配比已保存，下次出题生效")
                }
            }) { Text("保存配比") }

            SectionHeader(title = "提醒", modifier = Modifier.padding(top = 18.dp))
            ReminderSection(
                settings = settings,
                scope = scope,
                container = container,
                onMessage = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
            )

            SectionHeader(title = "打卡", modifier = Modifier.padding(top = 18.dp))
            CheckInSection(
                container = container,
                scope = scope,
                onMessage = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
            )

            SectionHeader(title = "数据", modifier = Modifier.padding(top = 18.dp))
            Text(
                "整库导出成一个 JSON，换机或重装前导一次。导入是替换，会先清空当前数据。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 三个按钮等宽、都带图标：之前第三个没图标又没 weight，窄屏会挤成竖条
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("shabei-${LocalDate.now()}.json") },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(MnemoIcons.FileDownload, contentDescription = null, Modifier.size(16.dp))
                    Text(" 导出", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")); mergeMode = false },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(MnemoIcons.FileUpload, contentDescription = null, Modifier.size(16.dp))
                    Text(" 替换", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")); mergeMode = true },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(MnemoIcons.Add, contentDescription = null, Modifier.size(16.dp))
                    Text(" 合并", maxLines = 1)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("每日自动备份", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "打卡后写一份到 Android/data/…/files/backup，保留最近 7 份",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                Switch(
                    checked = settings.autoBackup,
                    onCheckedChange = { on -> scope.launch { container.settingsStore.setAutoBackup(on) } },
                )
            }
            Text(
                if (busy) "处理中…" else "API Key 不进备份文件，换机后需要重填。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )

            SectionHeader(title = "模型（OpenAI 兼容）", modifier = Modifier.padding(top = 18.dp))
            Text(
                "填中转的 base_url、key 和模型名。key 用 Keystore 加密，不落明文、不进备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = baseDraft,
                onValueChange = { baseDraft = it },
                label = { Text("base_url，如 https://xx/v1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text(if (hasKey) "api_key（已保存，留空则不改）" else "api_key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = modelDraft,
                onValueChange = { modelDraft = it },
                label = { Text("model，如 gpt-4o-mini") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            container.apiConfigStore.save(baseDraft, keyDraft, modelDraft)
                            keyDraft = ""
                            hasKey = container.apiConfigStore.cachedKey().isNotBlank()
                            snackbar.showSnackbar("已保存")
                        }
                    },
                    enabled = !busy,
                ) { Text("保存") }
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val cfg = ApiConfig(
                                baseUrl = baseDraft.ifBlank { settings.apiBaseUrl },
                                apiKey = keyDraft.ifBlank { container.apiConfigStore.cachedKey() },
                                model = modelDraft.ifBlank { settings.apiModel },
                            )
                            val r = if (!cfg.ready) Result.failure(IllegalStateException("三项都要填")) else
                                container.llmClient(cfg).complete("只回 OK 两个字母", "测试", maxTokens = 8)
                            busy = false
                            snackbar.showSnackbar(r.fold({ "连接正常：${it.take(20)}" }, { "失败：${it.message}" }))
                        }
                    },
                    enabled = !busy,
                ) { Text("测试连接") }
            }


            SectionHeader(title = "关于", modifier = Modifier.padding(top = 18.dp))
            AboutSection()

        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
