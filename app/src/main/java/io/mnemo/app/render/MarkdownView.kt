package io.mnemo.app.render

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.ui.formula.FormulaWebView
import org.json.JSONObject

/**
 * 知识点正文渲染：marked 做 Markdown、KaTeX 做公式，全离线。
 * 加载时序与重试都交给 [FormulaWebView]，这里只负责拼 JS。
 */
@Composable
fun MarkdownView(
    markdown: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
    minHeight: androidx.compose.ui.unit.Dp = 120.dp,
    maxHeight: androidx.compose.ui.unit.Dp = 4000.dp,
) {
    FormulaWebView(
        asset = "index.html",
        dark = dark,
        minHeight = minHeight,
        maxHeight = maxHeight,
        modifier = modifier,
        jsBuilder = { "render(${JSONObject.quote(markdown)}, $dark);" },
    )
}
