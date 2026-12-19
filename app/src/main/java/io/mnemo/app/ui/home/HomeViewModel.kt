package io.mnemo.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.util.Dates
import io.mnemo.app.util.QuoteOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val loaded: Boolean = false,
    val dueToday: Int = 0,
    val doneToday: Int = 0,
    val totalNotes: Int = 0,
    val streak: Int = 0,
    val coins: Int = 0,
    val weekDots: List<Boolean> = List(7) { false },
    val backlog: Int = 0,
    val checkedToday: Boolean = false,
    val quote: String? = null,
    val wrongOnly: Boolean = false,
    val sprintActive: Boolean = false,
    val addedThisWeek: Int = 0,
    val allTags: List<String> = emptyList(),
    val filterTag: String = "",
    val recent: List<Note> = emptyList(),
) {
    /** 今日进度：完成数 / (完成数 + 剩余)。分母为 0 时记 0。 */
    val progress: Float
        get() {
            val total = doneToday + dueToday
            return if (total <= 0) 0f else doneToday.toFloat() / total
        }
}

private data class Core(
    val total: Int,
    val done: Int,
    val dates: List<String>,
    val coins: Int,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    // 页面停留期间 dueAt 的比较基准不跳动；跨天刷新由 M2 的调度器接管。
    private val now = System.currentTimeMillis()

    val state: StateFlow<HomeUiState> = combine(
        container.noteDao.observeActiveCount(),
        container.reviewLogDao.observeCountBetween(Dates.dayStartMillis(), Dates.dayEndMillis()),
        container.checkInDao.observeRecent(90),
        container.coinDao.observeBalance(),
    ) { total, done, checks, coins ->
        Core(total, done, checks.map { it.date }, coins)
    }.combine(container.noteDao.observeRecent(3)) { core, recent ->
        val today = Dates.today()
        HomeUiState(
            loaded = true,
            dueToday = 0,
            doneToday = core.done,
            totalNotes = core.total,
            streak = Dates.streak(core.dates, today),
            coins = core.coins,
            weekDots = weekOf(core.dates, today),
            checkedToday = core.dates.contains(today.toString()),
            quote = if (core.dates.contains(today.toString())) QuoteOf.theDay(today.toString()) else null,
            recent = recent,
        )
    }.combine(
        container.noteDao.observeAddedSince(System.currentTimeMillis() - 7L * 86_400_000L),
    ) { ui, added ->
        ui.copy(addedThisWeek = added)
    }.combine(container.noteDao.observeActive()) { ui, notes ->
        ui.copy(allTags = notes.flatMap { it.tags }.distinct().sorted())
    }.combine(container.settingsStore.settings) { ui, cfg ->
        ui.copy(
            wrongOnly = cfg.wrongOnly,
            sprintActive = cfg.sprintUntil > System.currentTimeMillis(),
            filterTag = cfg.filterTag,
        )
    }.combine(container.cardStateDao.observeDueCount(now)) { ui, due ->
        ui.copy(dueToday = due)
    }.combine(
        container.cardStateDao.observeDueBetween(Dates.dayEndMillis(), Dates.dayEndMillis() + 7L * 86_400_000L),
    ) { ui, backlog ->
        ui.copy(backlog = backlog)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private fun weekOf(dates: List<String>, today: java.time.LocalDate): List<Boolean> {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val set = dates.toHashSet()
        return (0..6).map { set.contains(monday.plusDays(it.toLong()).toString()) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
    }
}
