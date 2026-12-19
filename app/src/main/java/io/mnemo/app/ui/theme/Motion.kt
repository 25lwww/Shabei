package io.mnemo.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

/**
 * 动效参数集中在这里。目标是「按下就有反馈、松手带一点回弹」——
 * 高刚度 + 中低阻尼，位移在 150ms 内到位，回弹只剩余振一下。
 *
 * 不用 MaterialTheme.motionScheme：1.5.0 里仍是实验 API，跨小版本会改名。
 */
object MnemoMotion {
    /** 大块面板进出：快、几乎不回弹。 */
    fun panel() = spring<Float>(dampingRatio = 0.78f, stiffness = 900f)

    /** 卡片展开/收起：明显回弹，这是「Q 弹」的来源。 */
    fun card() = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 1200f)

    /** 数字与进度环：干脆，不晃。 */
    fun numeric() = spring<Float>(dampingRatio = 0.82f, stiffness = 800f)

    /** 小控件（按钮缩放、chip 状态）。 */
    fun snappy() = spring<Float>(dampingRatio = 0.6f, stiffness = 1400f)

    const val PAGE_IN_MS = 170
    const val PAGE_OUT_MS = 120

    val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard = CubicBezierEasing(0.2f, 0f, 0.1f, 1f)
}
