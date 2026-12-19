package io.mnemo.app.ui.nav

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.mnemo.app.LocalContainer
import io.mnemo.app.data.AppSettings
import androidx.navigation.NavType
import androidx.navigation.navArgument
import io.mnemo.app.ui.home.HomeScreen
import io.mnemo.app.ui.notes.NoteDetailScreen
import io.mnemo.app.ui.notes.NoteEditorScreen
import io.mnemo.app.ui.importq.QuestionImportScreen
import io.mnemo.app.ui.notes.NotesScreen
import io.mnemo.app.ui.onboarding.OnboardingScreen
import io.mnemo.app.ui.review.ReviewScreen
import io.mnemo.app.ui.quiz.QuizManageScreen
import io.mnemo.app.ui.split.SplitBus
import io.mnemo.app.ui.stats.StatsScreen
import io.mnemo.app.ui.split.SplitPreviewScreen
import io.mnemo.app.ui.placeholder.PlaceholderScreen
import io.mnemo.app.ui.settings.SettingsScreen
import io.mnemo.app.ui.theme.MnemoMotion
import io.mnemo.app.ui.theme.MnemoTheme

@Composable
fun MnemoRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = Tab.of(backStack?.destination?.route)
    val container = LocalContainer.current

    val settingsFlow by container.settingsStore.settings
        .collectAsStateWithLifecycle(initialValue = null)
    val appSettings = settingsFlow ?: AppSettings()
    val systemDark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()

    val dark = when (appSettings.themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    MnemoTheme(
        darkTheme = dark,
        dynamicColor = appSettings.dynamicColor,
    ) {
        // 首启引导：设置还没读出来时先留空，避免闪一下再跳
        if (settingsFlow == null) {
            Box(Modifier.fillMaxSize())
            return@MnemoTheme
        }
        if (!appSettings.onboardingDone) {
            OnboardingScreen(onDone = {
                scope.launch { container.settingsStore.setOnboardingDone(true) }
            })
            return@MnemoTheme
        }
        Scaffold(
            bottomBar = {
                // 编辑/详情页不进底栏：那两页有自己的顶栏，叠底栏会挤
                if (current != null) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    if (current == tab) tab.selectedIcon else tab.icon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Tab.TODAY.route,
                modifier = Modifier.padding(padding),
                // 淡入为主、位移很小：切栏要「立刻到」，不要滑动拖时间
                enterTransition = {
                    fadeIn(tween(MnemoMotion.PAGE_IN_MS, easing = MnemoMotion.standard)) +
                        slideInHorizontally(
                            initialOffsetX = { it / 24 },
                            animationSpec = tween(MnemoMotion.PAGE_IN_MS, easing = MnemoMotion.emphasized),
                        )
                },
                exitTransition = {
                    fadeOut(tween(MnemoMotion.PAGE_OUT_MS)) +
                        slideOutHorizontally(
                            targetOffsetX = { -it / 32 },
                            animationSpec = tween(MnemoMotion.PAGE_OUT_MS),
                        )
                },
                popEnterTransition = {
                    fadeIn(tween(MnemoMotion.PAGE_IN_MS)) +
                        slideInHorizontally(
                            initialOffsetX = { -it / 24 },
                            animationSpec = tween(MnemoMotion.PAGE_IN_MS, easing = MnemoMotion.emphasized),
                        )
                },
                popExitTransition = { fadeOut(tween(MnemoMotion.PAGE_OUT_MS)) },
            ) {
                composable(Tab.TODAY.route) {
                    HomeScreen(
                        container = container,
                        onStartReview = { nav.navigate(ROUTE_REVIEW) },
                        onOpenNotes = { nav.navigate(Tab.NOTES.route) },
                    )
                }
                composable(Tab.NOTES.route) {
                    NotesScreen(
                        container = container,
                        onOpen = { nav.navigate("detail/$it") },
                        onCreate = { nav.navigate("editor/0") },
                        onImportQuestions = { nav.navigate(ROUTE_IMPORT_QUESTIONS) },
                    )
                }
                composable(
                    route = "detail/{noteId}",
                    arguments = listOf(navArgument("noteId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("noteId") ?: 0L
                    NoteDetailScreen(
                        container = container,
                        noteId = id,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate("editor/$id") },
                        onManageQuizzes = { nav.navigate("quiz/$id") },
                    )
                }
                composable(
                    route = "editor/{noteId}",
                    arguments = listOf(navArgument("noteId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("noteId") ?: 0L
                    NoteEditorScreen(
                        container = container,
                        noteId = id,
                        onDone = { nav.popBackStack() },
                        onSplit = { text, sourceId, tags ->
                            SplitBus.put(text, sourceId, tags)
                            nav.navigate(ROUTE_SPLIT)
                        },
                    )
                }
                composable(Tab.STATS.route) {
                    StatsScreen(container = container, onOpenNote = { nav.navigate("detail/$it") })
                }
                composable(Tab.SETTINGS.route) {
                    SettingsScreen(container = container)
                }
                composable(
                    route = "quiz/{noteId}",
                    arguments = listOf(navArgument("noteId") { type = NavType.LongType }),
                ) { entry ->
                    QuizManageScreen(
                        container = container,
                        noteId = entry.arguments?.getLong("noteId") ?: 0L,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(ROUTE_IMPORT_QUESTIONS) {
                    QuestionImportScreen(
                        container = container,
                        onClose = { nav.popBackStack() },
                        onImported = { nav.popBackStack(Tab.NOTES.route, inclusive = false) },
                    )
                }
                composable(ROUTE_SPLIT) {
                    SplitPreviewScreen(
                        container = container,
                        onClose = { nav.popBackStack() },
                        onImported = { nav.popBackStack(Tab.NOTES.route, inclusive = false) },
                    )
                }
                composable(ROUTE_REVIEW) {
                    ReviewScreen(container = container, onClose = { nav.popBackStack() })
                }
            }
        }
    }
}
