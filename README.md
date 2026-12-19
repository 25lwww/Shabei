<div align="center">
  <img src="docs/banner.svg" alt="闪贝 Shabei" width="100%" />
</div>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-3DD68C?style=flat-square" alt="License"></a>
  <img src="https://github.com/25lwww/Shabei/actions/workflows/ci.yml/badge.svg" alt="CI">
  <img src="https://img.shields.io/badge/Android-26%2B-3DD68C?style=flat-square&logo=android&logoColor=white" alt="Android 26+">
  <img src="https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Compose-BOM%202025.10.00-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose">
  <img src="https://img.shields.io/badge/Material-3-3DD68C?style=flat-square&logo=materialdesign&logoColor=white" alt="Material 3">
  <img src="https://img.shields.io/badge/Local--first-No%20Account-0B1F1A?style=flat-square" alt="Local first">
</p>

<p align="center">
  <b>把要背的交给闪贝：拆知识点、出题、按遗忘曲线安排复习，答错的还会多考几遍。</b><br/>
  <sub>本地优先 · FSRS v6 · 大模型出题 · KaTeX 公式渲染 · 无账号无云端</sub>
</p>

---

## 这是什么

**闪贝（Shabei）** 是一款本地优先的 Android 间隔重复学习应用。它不替你做题，也不跟你打卡焦虑，只做三件事：

1. **把你给的材料变成可背的知识点** —— 一句手写、一张截图、一份 docx / pdf，都可以让 AI 拆成一条条独立考点，公式统一转成 LaTeX。
2. **按记忆曲线排期，并让错题说话** —— 调度内核是 FSRS v6；在此之上叠了一层「错误加权」：答错的考点会更早、更密地回来，答熟了再退回纯曲线。
3. **每次复习是「回忆 → 核对 → 做题」三步** —— 不是翻卡看一眼就算过，必须先把内容从脑子里提取出来，再用题检验。

所有数据都存在你自己的手机里：没有账号、没有云同步、没有分析埋点。API Key 走 Android Keystore 加密。

---

## 功能总览

| 模块 | 你能做什么 |
|---|---|
| **录入** | 手写 Markdown + `$LaTeX$`；拍照 / 选图走 ML Kit 端侧中文 OCR；导入 docx / pdf / md / txt |
| **AI 解析** | 一键把整份材料拆成多条知识点（按考点逐条拆、不合并），自动规范公式，给出可逐条编辑的预览；可一键统一标签 |
| **题目导入** | 粘贴或导入一大堆现成题目，AI 逐题拆解并自动归到已有知识点，没有就新建；答案/解析优先照抄材料，缺的由模型补 |
| **AI 出题** | 3–5 题 / 条：填空、四选一、判断；题干与选项走 KaTeX 渲染，答案强制纯文本方便输入 |
| **题库编辑** | 每条知识点都有独立题库：改题干/选项/答案/解析、`换` 题型、长按按题型生成、重新生成（带进度框）、批量追加更新已标记条目 |
| **三阶段复习** | 回忆（只给标题）→ 核对（只给正文，可改判「忘记了」并撤销）→ 做题（正文隐藏） |
| **记忆算法** | FSRS v6 调度 + 错误加权、当天重考、按正确率选题、交错练习、同义干扰项、难度自适应留存、leech 提示 |
| **冲刺模式** | 选一个类别 + 打开「冲刺 24h」：全量复习该类别所有知识点，**不写调度**，刷几遍都不影响后续安排 |
| **统计** | 14 周复习热力图、未来 7 天到期量、稳定度五档分布、易错 Top 10 |
| **打卡** | 连续天数、金币奖励、补打卡（成本递增）、62 条离线激励语、桌面小组件、每日提醒、顶部悬浮胶囊 |
| **数据安全** | 整库 JSON 导出 / 替换导入 / 合并导入、每日自动备份（保留 7 份）、数据体检与修复、删除可撤销 |
| **外观** | Material 3（动态取色）、深色 / 浅色 / 跟随系统、快速 Q 弹的动效 |

---

## 复习流程

每张卡严格分三步，**正文与题目永不同屏**：

```mermaid
flowchart LR
    A["① 回忆<br/>只给标题<br/>还记得 / 忘记了"] --> B["② 核对<br/>只给正文<br/>可改判「忘记了」并撤销"]
    B --> C["③ 做题<br/>题干 + 选项<br/>正文不再出现"]
    C --> D{"答对了吗？"}
    D -- "对" --> E["按 FSRS 拉长间隔<br/>（难度自适应微调留存目标）"]
    D -- "错" --> F["当天队尾重考一次<br/>+ 错误权重加码"]
    E --> G["下一个知识点"]
    F --> G
```

- **回忆阶段**只显示标题，逼你先从记忆里提取。
- **核对阶段**显示渲染后的正文；如果发现其实没想起来，右上角小字「忘记了」可当场改判，改完旁边出现「撤销」。
- **做题阶段**只显示题目；答完判分、看解析，再走下一张。
- 没有题目的旧卡会退回四档自评（重来 / 困难 / 记得 / 简单）。
- 退出或杀进程都不会丢进度：当天的计划与已完成集合写在 DataStore 里，重进按「计划 − 已完成」接着做。

---

## 记忆算法

调度由两层组成，各自只负责一件事：

### 1. 基座：FSRS v6

`data/memory/FsrsModel.kt` 是 21 参数的 FSRS-6 公式实现（与 py-fsrs 6.3.2 对齐），包含：

- 首次评分走 `S0 / D0`
- 之后按 elapsed 分三支：lapse（重来）/ intra-day（当天短期）/ 正常 recall
- 评分到间隔用固定目标召回映射：重来 0.80 / 困难 0.85 / 记得 0.90 / 简单 0.95

### 2. 叠层：错误加权（`ErrorWeight`）

**不改** FSRS 的 stability / difficulty，只动「什么时候再见它」：

| 情况 | 行为 |
|---|---|
| 答错 | `errScore` 加上升量（7 天半衰，夹 0–1）；`extraReps` 追加 2（封顶 3）；间隔乘 `1 − 0.6·err`；到期压进 4 小时内 |
| 答对 | `errScore` 按 0.85 消退；连续答对 3 次后 `errScore` 减半、`extraReps` 清零，回落到纯曲线 |

### 3. 其余科学记忆手段

| 机制 | 做法 | 目的 |
|---|---|---|
| **当天重考** | 答错的卡追加到本次队列末尾，同条最多 2 次 | relearning steps：提取失败后立刻再提取 |
| **按正确率选题** | `(timesCorrect+1)/(timesServed+2)` 升序抽题 | 做错过的题持续出现直到答对 |
| **交错练习** | 相邻同标签卡往后 5 个位置内换开 | 避免按上下文猜答案 |
| **同义干扰项** | 选择题干扰项优先从同标签的其他知识点取材，落库前去掉与答案雷同/重复的项 | 考辨别而不是排除法 |
| **难度自适应** | 题目准确率越低，目标留存越高（0.85–0.94）；卡复习满 4 次才启用；只用题目自己的对错，不掺 `errScore` | 把复习预算从熟的挪到生的，且不与非加权层双罚 |
| **leech 提示** | `lapses ≥ 8` 时红字提示拆成更小知识点 | 反复忘的条目往往太粗 |

每日上限（默认复习 60 / 新学 10）在 `DailyQueue` 里硬截断，超出的顺延，首页不显示累计欠账。

---

## AI 出题与解析

所有模型调用走 **OpenAI 兼容接口**（`/chat/completions`），在「设置 → 模型」填 `base_url`、`api_key`、`model`；不绑任何厂商。

```mermaid
flowchart TB
    A["知识点正文"] --> B["保存后入队<br/>QuizWorker（WorkManager）"]
    B --> C["模型返回 JSON"]
    C --> D["LlmClient 提取 + 容错修复<br/>括号配平 / JSON 转义 / 截断回收"]
    D --> E["逐题校验<br/>题型 / 选项 / 答案索引"]
    E --> F["写题库（追加）"]
```

### 做了哪些容错

| 场景 | 处理 |
|---|---|
| 输出带 ``` 围栏或前后废话 | `extractJson` 用括号配平扫描抠出第一个对象 |
| 长输出被 `max_tokens` 截断 | 按 900 字分块请求；解析时逐对象回收，坏的丢弃不拖累整批 |
| LaTeX 单反斜杠与 JSON 转义冲突 | `LlmClient.repairEscapes`：`\frac` 被当成换页符吃掉的问题在解析前补回；`\lim`/`\sqrt`/`\{` 等非法转义一律补反斜杠；已正确转义的不动 |
| 模型漏写 `$…$` | 单题生成检查题干是否含成对 `$`，缺了带更硬要求重试一次 |
| 向量写成 `B^{{→}}` / `r^{{^}}` | `Latex.normalizeMath` 转成 `\vec{B}` / `\hat{r}`，兜底 `^{\rightarrow}` / `^{\wedge}` |
| 填空答案带公式 | 只有**填空答案**强制纯文本（`\frac{1}{2}` → `1/2`）；题干、选项、解析保留 LaTeX 渲染 |

### 判分

`AnswerGrader` 先归一化（全角转半角、去空白、去 LaTeX 定界符、统一 `×÷－`、数字去尾随 `.0`，**不动单位**）：

- 填空：精确命中 → 对；Levenshtein 相似度 ≥ 0.85 且长度差 ≤ 2 → 「接近，算对」
- 选择 / 判断：精确比对

判分结果映射成 FSRS 评分（对 → GOOD，错 → AGAIN），再走高层的加权与调度。

### 题目导入

「新建 → 题目」：粘贴题库或选文件 → 模型逐题拆成结构化题目，并提名本题要考的知识点（短标题 + 标签 + 正文）→ 本地按规范化标题匹配全库：命中就**只追加这道题**，没命中才新建知识点。预览页逐题标注「已有 / 新建」，可逐条移除后再写入。

---

## 公式渲染

- **Markdown** 由本地 `marked` 渲染，**公式**由本地 `KaTeX` 渲染，全部在 WebView 里离线进行（`assets/render/`，只带 woff2 字体约 700 KB），不联网。
- 渲染前先把 `$…$` / `$$…$$` 摘成占位符，交给 `marked` 后再还原——否则公式里的下划线会被当成强调符撕碎（例如 `$f'_{-}(x_0)$`）。
- 题库题干与选项在同一条 `quiz.html` 里排版：选项可点，点击经 `QuizBridge` 回传给 Compose，高度由 `Shell.onHeight` 回传并夹在 60–420 dp。
- `FormulaWebView` 统一处理页面就绪队列：`onPageFinished` 之前把 JS 存进 pending，加载后补发；900 ms 仍未就绪自动 `reload` 一次；页面销毁时 `destroy`。

---

## 技术栈

| 类别 | 选型 |
|---|---|
| 语言 | Kotlin 2.2.20 |
| UI | Jetpack Compose · Material 3 1.4.0（Compose BOM 2025.10.00）· 动态取色 |
| 架构 | 单 Activity + Compose Navigation · 手写 `AppContainer`（无 Hilt） |
| 持久化 | Room 2.8.5 · DataStore Preferences 1.3.0 |
| 后台 | WorkManager 2.12.0（出题 / 定期更新题库 / 提醒）· AlarmManager（精确提醒） |
| 网络 | `HttpURLConnection` + `org.json`（零第三方网络库） |
| OCR | ML Kit 中文文字识别 16.0.1（端侧） |
| 文档 | PDFBox-Android 2.0.27.0 · 自有 `DocxReader`（OMML → LaTeX） |
| 渲染 | marked · KaTeX（本地 assets） |
| 构建 | AGP 8.13.2 · Gradle 8.14.3 · KSP 2.2.20-2.0.4 · compileSdk 36 · minSdk 26 |

> **版本锁定**：compileSdk 36 + AGP 8.13.2 是硬约束。material3 1.5.0 / navigation 2.10.x / core 1.19.x / compose 1.13.x 已要求 compileSdk 37 + AGP 9.1，升级前先确认整条链。

---

## 工程结构

```text
app/src/main/java/io/mnemo/app/
├── data/
│   ├── entity/            notes / quizzes / card_states / review_logs / check_ins / coin_ledger / settings
│   ├── dao/               Room DAO
│   ├── memory/            FsrsModel（FSRS v6）· Scheduler · ErrorWeight
│   ├── llm/               LlmClient（OpenAI 兼容）· QuizGenerator · NoteSplitter · QuestionImporter · ApiConfig
│   ├── grade/             AnswerGrader（归一化 + Levenshtein）
│   ├── repo/              DailyQueue · ReviewRepository · CheckInRepository · NoteDeleter
│   ├── Backup.kt · AutoBackup.kt · ReviewSessionStore.kt · SettingsStore.kt · UsageStore.kt
├── ocr/                   OcrEngine（ML Kit 封装）
├── util/                  Latex（LaTeX ↔ 纯文本 / 归一化）· DocxReader / PdfReader / OmmlToLatex · ImageCompress · SecureStore
├── worker/                QuizWorker · RefreshMarkedWorker · ReminderScheduler
├── receiver/              ReminderReceiver · BootReceiver · StreakWidget
├── overlay/               CapsuleOverlay（悬浮胶囊）
├── render/                MarkdownView
└── ui/
    ├── theme/             Color / Type / Shape / Motion（MnemoMotion）
    ├── components/        RingGauge · StreakHeroCard · InlineMessage …
    ├── icons/             MnemoIcons（25 个自绘图标，不依赖 icons 库）
    ├── home / notes / review / quiz / stats / settings / split / importq / onboarding
    └── nav/               MnemoRoot · Destinations
app/src/main/assets/render/    index.html · quiz.html · katex · marked
```

### 数据表

| 表 | 作用 |
|---|---|
| `notes` | 知识点：标题、Markdown 正文、标签、来源、是否标记（`marked`）、是否归档 |
| `quizzes` | 题目：题型、题干、选项、答案索引/文本、解析、出现与答对次数 |
| `card_states` | 调度状态：`stability / difficulty / dueAt / reps / lapses / errScore / extraReps` |
| `review_logs` | 每次作答流水（统计与权重的事实来源） |
| `check_ins` / `coin_ledger` | 打卡与金币流水（余额由流水求和，不存冗余值） |

---

## 隐私

- 知识点、题目、复习记录全部保存在本机 Room 数据库（`mnemo.db`）。
- API Key 使用 Android Keystore 的 AES-256-GCM 加密后存入 SharedPreferences，明文不落盘；导出的备份不包含 Key。
- OCR 在设备端完成（ML Kit 中文模型），图片不出设备。
- 只有「AI 出题 / 解析 / 拆分」会把知识点文本发送到你配置的模型接口，其余功能完全离线。
- 无账号、无统计 SDK、无广告。

---

## 快速开始

### 环境

- Android Studio（支持 AGP 8.13.2）
- JDK 17
- Android SDK Platform 36

### 构建

```bash
git clone https://github.com/25lwww/Shabei.git
cd Shabei
# 若仓库里没有 gradle wrapper jar，先在本机生成一次：
#   gradle wrapper --gradle-version 8.14.3
./gradlew assembleDebug
```

也可以用 Android Studio 直接打开 → Sync → Run。

> 第一次打开若提示缺 `gradle-wrapper.jar`，让 Android Studio 同步一次，或执行 `gradle wrapper --gradle-version 8.14.3` 生成。

### 配置大模型（可选）

设置 → 模型：

1. `base_url`：如 `https://api.deepseek.com/v1`（任何 OpenAI 兼容端点）
2. `api_key`
3. `model`
4. 点「测试连接」

不配也能用：录入、手动出题、复习调度、打卡全部可用，只是不会自动出题。

### 出 release 包

```bash
keytool -genkeypair -v -keystore shabei-release.jks \
  -alias shabei -keyalg RSA -keysize 2048 -validity 10000
cp keystore.properties.example keystore.properties   # 填路径与口令
./gradlew clean assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`。没有 `keystore.properties` 会出 unsigned 包，不会静默改用 debug 签名。

> 发版：`versionCode` 必须 +1（同签名才能覆盖安装）。

R8 会裁反射入口，release 装上后建议复验：拍照 OCR、导入 docx/pdf、出题入队、提醒弹通知与胶囊。

---

## 支持的导入格式

| 类型 | 做法 | 公式 |
|---|---|---|
| 图片（拍照 / 相册） | ML Kit 端侧中文 OCR，长边压到 1600、EXIF 摆正 | 图片 OCR 不认公式，长公式请用 docx |
| `.docx` | 解 zip 取 `word/document.xml`，`<m:oMath>` 按 OMML 结构转 LaTeX | 准确：`m:f`→`\frac`、`m:sSup`→`^{}`、`m:rad`→`\sqrt` |
| `.pdf` | 先抽文本层；文本层过短按扫描件逐页 150 dpi 渲染后 OCR | 文本层可读；纯扫描件受 OCR 限制 |
| `.md` / `.txt` | 直接读入 | 原样 |

上限：docx/pdf 8 MB、文本 400 KB、单次 6 万字、PDF 前 15 页。导入结果先进草稿，不直接入库。

---

## 开发

### 静态检查

仓库自带一个无依赖的 Kotlin 源码一致性检查（包名 / import / 括号 / 裸 `$` / 图标引用 / 数据类必填参数）：

```bash
python3 tools/static_check.py
```

输出 `issues 0` 为通过。CI 每次 push 都会跑它，并构建 Debug APK。

### 约定

- 数据库变更必须带 `Migration`（见 `AppDatabase.MIGRATION_1_2 / 2_3`），不要只靠 destructive fallback。
- 任何模型输出都要在本地校验后再落库：题型、选项数、答案索引、题干非空。
- 出错给用户看的文案要具体（「出题失败：HTTP 401」而不是「错误」）；解析失败时不要静默。
- 修改调度参数前先读 `data/memory/` 的三份文件，`ErrorWeight` 与 `Scheduler` 的职责不要混。

---

## Roadmap

- [ ] 数据校验：检测孤儿调度行、空题、重复题（已有体检页，待补自动修复建议）
- [ ] 复习时间预估（按稳定度与历史作答）
- [ ] 导出为 Anki 兼容包
- [ ] 更多题型（多选、匹配）
- [ ] TTS 朗读正文（核对阶段）

---

## 致谢

本项目站在这些开源工作之上：

| 项目 | 作者 | 用途 | 许可 |
|---|---|---|---|
| [StudyKit](https://github.com/wuliao00/StudyKit) | @wuliao00 | FSRS 内核、OMML→LaTeX 移植来源 | MIT |
| [FolkPatch](https://github.com/LyraVoid/FolkPatch) | @LyraVoid | M3 布局与设计令牌参考 | GPL-3.0 |
| [dsh-Go](https://github.com/ccch1mneyyy/dsh-Go) | @ccch1mneyyy | 悬浮胶囊思路参考 | AGPL-3.0 |
| [KaTeX](https://katex.org/) | Khan Academy | 公式渲染 | MIT |
| [marked](https://marked.js.org/) | Christopher Jeffrey | Markdown 渲染 | MIT |
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) | Tom Roush | PDF 文本提取 | Apache-2.0 |

完整第三方声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

---

## 许可

[MIT](LICENSE) © 2026 @25lwww

> 闪贝是一个个人学习工具，导入的教材、题库内容请确保你有权使用。
