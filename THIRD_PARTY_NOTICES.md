# Third-Party Notices

闪贝（Shabei）在 MIT 许可下发布，但包含或链接了以下第三方组件。各组件的版权与许可归其作者所有。

## 代码移植

### StudyKit

- 仓库：https://github.com/wuliao00/StudyKit
- 作者：@wuliao00
- 许可：MIT
- 移植内容：
  - `app/src/main/java/io/mnemo/app/data/memory/FsrsModel.kt`（FSRS v6 公式组）
  - `app/src/main/java/io/mnemo/app/util/importer/OmmlToLatex.kt`（OMML → LaTeX）
- 原文件头保留了出处注释。

## 直接依赖的库

| 组件 | 许可 | 用途 |
|---|---|---|
| AndroidX / Jetpack Compose / Material 3 | Apache-2.0 | UI 与基础组件 |
| AndroidX Room | Apache-2.0 | 本地数据库 |
| AndroidX WorkManager | Apache-2.0 | 后台任务 |
| AndroidX DataStore | Apache-2.0 | 配置存储 |
| AndroidX Navigation | Apache-2.0 | 页面导航 |
| ML Kit Text Recognition (Chinese) | Google 专有 SDK | 端侧 OCR |
| PDFBox-Android | Apache-2.0 | PDF 文本提取 |

## 打包进 assets 的前端资源

| 组件 | 许可 | 用途 |
|---|---|---|
| KaTeX 0.16.11 | MIT | 公式渲染（含 woff2 字体） |
| marked 15.0.4 | MIT | Markdown 渲染 |

## 设计参考

以下仓库仅作设计与实现思路参考，未复制其源代码：

- FolkPatch（https://github.com/LyraVoid/FolkPatch，GPL-3.0）：Material 3 Expressive 风格布局与设计令牌参考
- dsh-Go（https://github.com/ccch1mneyyy/dsh-Go，AGPL-3.0）：悬浮胶囊的实现思路参考

## 说明

- KaTeX 与 marked 许可证文本随资源分发时请一并保留；本项目在 `assets/render/` 下保留其原始文件。
- ML Kit 的使用受 Google 的条款约束。
