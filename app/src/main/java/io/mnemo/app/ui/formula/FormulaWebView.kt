package io.mnemo.app.ui.formula

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/**
 * 公式渲染的公共底座。
 *
 * 之前每个页面各自 `evaluateJavascript`，注入经常早于 `loadUrl` 完成 —— 那时页面里的
 * `renderXxx` 还不存在，调用被静默丢弃；又因为内容没变，之后的 update 不再触发，
 * 于是永久白屏，只能退出重进。这里把三件事收拢：
 *
 * - `ready` 之前把 JS 存进 pending，`onPageFinished` 后补发；
 * - 页面加载后若 900ms 内没 ready，重新 load 一次（asset 加载偶发失败）；
 * - 内容变化永远重新注入完整 payload。
 *
 * 另外补了 `allowFileAccessFromFileURLs`：不打开时部分系统版本会拦同目录脚本。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FormulaWebView(
    asset: String,
    dark: Boolean,
    minHeight: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit = {},
    jsBuilder: () -> String,
) {
    val currentSelect by rememberUpdatedState(onSelect)
    val holder = remember { arrayOfNulls<WebView>(1) }
    var ready by remember(asset) { mutableStateOf(false) }
    var pending by remember(asset) { mutableStateOf<String?>(null) }
    var height by remember(asset) { mutableStateOf(minHeight) }
    val lastReported = remember(asset) { intArrayOf(0) }

    AndroidView(
        modifier = modifier.height(height.coerceIn(minHeight, maxHeight)),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = true
                isVerticalScrollBarEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        ready = true
                        pending?.let { js -> pending = null; view.evaluateJavascript(js, null) }
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun select(i: Int) = currentSelect(i)
                    },
                    "QuizBridge",
                )
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onHeight(h: Int) {
                            // 抖动抑制：高度差 ≤2dp 不刷新，否则 ResizeObserver 会和布局互相触发
                            if (kotlin.math.abs(h - lastReported[0]) <= 2) return
                            lastReported[0] = h
                            val dp = h.coerceAtLeast(minHeight.value.toInt())
                            post { height = dp.dp }
                        }
                    },
                    "Shell",
                )
                loadUrl("file:///android_asset/render/$asset")
                holder[0] = this
            }
        },
        update = { view ->
            val js = jsBuilder()
            if (ready) view.evaluateJavascript(js, null) else pending = js
        },
    )

    // asset 偶发加载失败时补一次，别让用户只能退出重进
    LaunchedEffect(asset) {
        delay(900)
        if (!ready) holder[0]?.reload()
    }

    DisposableEffect(asset) {
        onDispose { holder[0]?.destroy() }
    }

    // dark 变化要重注入，这里显式挂一下，免得只有内容变化才刷新
    LaunchedEffect(dark) {
        if (ready) holder[0]?.evaluateJavascript(jsBuilder(), null)
    }
}
