/*
 * FSRS v6 公式组。移植自 StudyKit（https://github.com/wuliao00/StudyKit，MIT License，
 * Copyright (c) 2026 wuliao），原文件路径 data/memory/FsrsModel.kt。
 * 数值、夹取与下限与原实现逐值一致；本仓去掉了双内核（Half-Life）分支，只留 FSRS。
 *
 * 公式源头：open-spaced-repetition/py-fsrs 6.3.2，Anki 25.07+ 同源。
 */
package io.mnemo.app.data.memory

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object FsrsModel {

    const val NP = 21

    /** FSRS-6 默认参数向量（21 项），逐值取自 py-fsrs 6.3.2 `DEFAULT_PARAMETERS`。 */
    val DEFAULT_PARAMS = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001,
        1.8722, 0.1666, 0.796, 1.4835, 0.0614, 0.2629, 1.6483, 0.6014,
        1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
    )

    const val MIN_STABILITY_FLOOR = 0.001
    const val MAX_STABILITY = 36500.0
    const val MIN_INTERVAL_DAYS = 10.0 / 1440.0
    const val MAX_INTERVAL_DAYS = 365.0

    /** null / 非有限 / ≤0 一律落地板，正数封顶。全仓唯一的稳定度夹取。 */
    fun sanitizeStability(raw: Double?): Double =
        if (raw == null || !raw.isFinite() || raw <= 0.0) MIN_STABILITY_FLOOR
        else raw.coerceAtMost(MAX_STABILITY)

    fun decay(w: DoubleArray): Double = -w[20]

    fun factor(w: DoubleArray): Double = 0.9.pow(1.0 / decay(w)) - 1.0

    fun recall(w: DoubleArray, stability: Double, elapsedDays: Double): Double =
        (1.0 + factor(w) * elapsedDays / stability).pow(decay(w))

    fun initStability(w: DoubleArray, g: Int): Double =
        w[(g - 1).coerceIn(0, 3)].coerceAtLeast(MIN_STABILITY_FLOOR)

    fun initDifficulty(w: DoubleArray, g: Double): Double =
        (w[4] - exp(w[5] * (g - 1.0)) + 1.0).coerceIn(1.0, 10.0)

    /** D0(Easy) 不夹取——v6 均值回归的目标项 */
    fun initDifficultyRaw(w: DoubleArray, g: Double): Double =
        w[4] - exp(w[5] * (g - 1.0)) + 1.0

    fun nextDifficulty(w: DoubleArray, d: Double, g: Double): Double {
        val delta = -w[6] * (g - 3.0)
        val arg2 = d + (10.0 - d) * delta / 9.0
        val arg1 = initDifficultyRaw(w, 4.0)
        return (w[7] * arg1 + (1.0 - w[7]) * arg2).coerceIn(1.0, 10.0)
    }

    fun recallStability(w: DoubleArray, s: Double, d: Double, rr: Double, rating: Int): Double {
        val hard = if (rating == 2) w[15] else 1.0
        val easy = if (rating == 4) w[16] else 1.0
        val inc = exp(w[8]) * (11.0 - d) * s.pow(-w[9]) * (exp((1.0 - rr) * w[10]) - 1.0) * hard * easy
        return (s * (inc + 1.0)).coerceAtMost(MAX_STABILITY).coerceAtLeast(MIN_STABILITY_FLOOR)
    }

    fun forgetStability(w: DoubleArray, s: Double, d: Double, rr: Double): Double {
        val long = w[11] * d.pow(-w[12]) * ((s + 1.0).pow(w[13]) - 1.0) * exp((1.0 - rr) * w[14])
        val shortCap = s / exp(w[17] * w[18])
        return min(long, shortCap).coerceAtLeast(MIN_STABILITY_FLOOR)
    }

    fun shortTermStability(w: DoubleArray, s: Double, g: Double): Double {
        var inc = exp(w[17] * (g - 3.0 + w[18])) * s.pow(-w[19])
        if (g >= 2.0) inc = max(inc, 1.0)
        return (s * inc).coerceAtLeast(MIN_STABILITY_FLOOR)
    }

    /** 目标召回 target 下的间隔天数；脏上限降级到 [MAX_INTERVAL_DAYS]，负/零退到 10 分钟地板。 */
    fun nextIntervalDays(w: DoubleArray, s: Double, target: Double, maxIntervalDays: Double): Double {
        val dr = if (target.isFinite()) target.coerceIn(0.5, 0.99) else 0.9
        val raw = s / factor(w) * (dr.pow(1.0 / decay(w)) - 1.0)
        val cap = if (!maxIntervalDays.isFinite()) MAX_INTERVAL_DAYS
        else maxIntervalDays.coerceAtLeast(MIN_INTERVAL_DAYS)
        return raw.coerceIn(0.0, cap)
    }
}
