package io.mnemo.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.mnemo.app.AppContainer
import io.mnemo.app.data.entity.Note
import io.mnemo.app.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class HeatCell(val date: LocalDate, val count: Int)

data class WrongItem(val noteId: Long, val title: String, val errScore: Double, val reps: Int)

data class StatsUiState(
    val loading: Boolean = true,
    val heat: List<HeatCell> = emptyList(),
    val wrong: List<WrongItem> = emptyList(),
    val buckets: List<Int> = List(5) { 0 },
    val forecast: List<Int> = List(7) { 0 },
    val totalReviews: Int = 0,
    val accuracy: Int = 0,
)

/**
 * 统计页：只读聚合。热力图看的是「有没有来」，错题榜看的是「哪条在漏」，
 * 稳定度分桶看的是「记牢了多少」，到期预测看的是「接下来几天有多重」。
 *
 * 全部在 IO 上算完再一次性发出去，避免在组合期里查库。
 */
class StatsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(StatsUiState())
    val state: StateFlow<StatsUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { compute() }
            _state.value = data
        }
    }

    private suspend fun compute(): StatsUiState {
        val today = Dates.today()
        val since = Dates.dayStartMillis(today.minusDays(97))

        val stamps = container.reviewLogDao.timestampsSince(since)
        val byDay = stamps.groupingBy { Dates.millisToDate(it) }.eachCount()
        val heat = (97 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            HeatCell(d, byDay[d] ?: 0)
        }

        val worst = container.cardStateDao.worstErrors(10)
        val notes = container.noteDao.notesByIds(worst.map { it.noteId }).associateBy { it.id }
        val wrong = worst.mapNotNull { st ->
            val n: Note = notes[st.noteId] ?: return@mapNotNull null
            WrongItem(n.id, n.title.ifBlank { n.body.take(18) }, st.errScore, st.reps)
        }

        val stability = container.cardStateDao.allStability()
        val buckets = IntArray(5)
        stability.forEach { s ->
            when {
                s < 1 -> buckets[0]++
                s < 3 -> buckets[1]++
                s < 7 -> buckets[2]++
                s < 21 -> buckets[3]++
                else -> buckets[4]++
            }
        }

        val dayStart = Dates.dayStartMillis(today)
        val dueStamps = container.cardStateDao.dueTimestampsBetween(dayStart, dayStart + 7L * 86_400_000L)
        val dueByDay = dueStamps.groupingBy { ((it - dayStart) / 86_400_000L).toInt() }.eachCount()
        val forecast = (0..6).map { dueByDay[it] ?: 0 }

        val total = container.reviewLogDao.totalCount()
        val recent = if (wrong.isEmpty()) emptyList()
        else wrong.take(10).flatMap { container.reviewLogDao.recentResults(it.noteId) }
        val acc = if (recent.isEmpty()) 0 else recent.count { it } * 100 / recent.size

        return StatsUiState(
            loading = false,
            heat = heat,
            wrong = wrong,
            buckets = buckets.toList(),
            forecast = forecast,
            totalReviews = total,
            accuracy = acc,
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(StatsViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            @Suppress("UNCHECKED_CAST")
            return StatsViewModel(container) as T
        }
    }
}
