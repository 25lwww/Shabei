package io.mnemo.app.ui.nav

import androidx.compose.ui.graphics.vector.ImageVector
import io.mnemo.app.ui.icons.MnemoIcons

/** 底栏四项。review 不进底栏，从首页进。 */
enum class Tab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    TODAY("today", "今天", MnemoIcons.Today, MnemoIcons.Today),
    NOTES("notes", "知识点", MnemoIcons.Layers, MnemoIcons.Layers),
    STATS("stats", "统计", MnemoIcons.Insights, MnemoIcons.Insights),
    SETTINGS("settings", "设置", MnemoIcons.Settings, MnemoIcons.Settings),
    ;

    companion object {
        val routes = entries.map { it.route }.toSet()
        fun of(route: String?): Tab? = entries.firstOrNull { it.route == route }
    }
}

const val ROUTE_REVIEW = "review"
const val ROUTE_SPLIT = "split"
const val ROUTE_IMPORT_QUESTIONS = "import-questions"
