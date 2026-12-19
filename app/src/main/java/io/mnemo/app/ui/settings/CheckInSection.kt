package io.mnemo.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.AppContainer
import io.mnemo.app.ui.theme.LocalMnemoExtras
import io.mnemo.app.util.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import io.mnemo.app.receiver.StreakWidget

/**
 * 补打卡：只列最近 14 天里缺的，点一下花金币补上。
 * 成本随补过次数递增；补完刷新一次本地状态（连续天数按原日期重算）。
 */
@Composable
fun CheckInSection(
    container: AppContainer,
    scope: CoroutineScope,
    onMessage: (String) -> Unit,
) {
    val today = Dates.today()
    val extras = LocalMnemoExtras.current
    var refresh by remember { mutableIntStateOf(0) }

    val snapshot by produceState(initialValue = Triple(emptyList<String>(), 0, 50), today, refresh) {
        val checked = container.checkInDao.observeRecent(40).first().map { it.date }.toHashSet()
        val missing = (1..14)
            .map { today.minusDays(it.toLong()) }
            .filter { it.toString() !in checked }
            .sorted()
        value = Triple(missing.map { it.toString() }, container.coinDao.balance(), container.checkInRepository.backfillCost())
    }
    val (missing, balance, cost) = snapshot

    Text(
        "余额 $balance 金币 · 补一次 $cost 金币（每补一次涨 25）",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (missing.isEmpty()) {
        Text(
            "最近 14 天没有缺口。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
        return
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(missing) { key ->
            val afford = balance >= cost
            Row(
                modifier = Modifier
                    .background(
                        if (afford) extras.coin.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable(enabled = afford) {
                        scope.launch {
                            val r = container.checkInRepository.backfill(LocalDate.parse(key))
                            onMessage(
                                r.fold(
                                    { "已补 $key，连续 ${it.streak} 天" },
                                    { it.message ?: "补打卡失败" },
                                ),
                            )
                            refresh++
                            StreakWidget.refresh(container.context)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    LocalDate.parse(key).format(DateTimeFormatter.ofPattern("M/d")),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
    Text(
        "点日期即可补；余额不够时不可点。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
    )
}
