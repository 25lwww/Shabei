package io.mnemo.app.data.repo

import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.CoinReason
import io.mnemo.app.data.entity.CheckIn
import io.mnemo.app.data.entity.CoinLedger
import io.mnemo.app.util.Dates
import io.mnemo.app.util.QuoteOf
import java.time.LocalDate

data class CheckInResult(
    val alreadyDone: Boolean,
    val coinsAwarded: Int,
    val streak: Int,
    val quote: String,
)

/**
 * 打卡与金币。
 *
 * - 完成一组复习即当日打卡；当天重复完成不再给币
 * - 金币 = 基础 10 + 连击加成（连续天数每多 1 天 +2，封顶 +30）
 * - 补打卡成本 = 50 + 25 × 历史上补过几次（越补越贵，但不会到补不起）
 * 余额永远由 coin_ledger 求和得出，不另存冗余数字。
 */
class CheckInRepository(private val container: AppContainer) {

    suspend fun checkInToday(now: Long = System.currentTimeMillis()): CheckInResult =
        container.database.withTransaction {
            val date = Dates.millisToDate(now).toString()
            val existing = container.checkInDao.getByDate(date)
            if (existing != null) {
                return@withTransaction CheckInResult(
                    alreadyDone = true,
                    coinsAwarded = 0,
                    streak = existing.streakAfter,
                    quote = QuoteOf.theDay(date),
                )
            }

            val recent = container.checkInDao.recentDates(date, 120)
            // 先算"加上今天"之后的连续天数
            val streak = Dates.streak(recent + date, Dates.millisToDate(now))
            val bonus = ((streak - 1) * 2).coerceIn(0, 30)
            val coins = 10 + bonus

            container.checkInDao.insert(
                CheckIn(date = date, at = now, coins = coins, backfill = false, streakAfter = streak),
            )
            container.coinDao.insert(
                CoinLedger(at = now, delta = coins, reason = CoinReason.CHECKIN, note = date),
            )
            CheckInResult(
                alreadyDone = false,
                coinsAwarded = coins,
                streak = streak,
                quote = QuoteOf.theDay(date),
            )
        }

    /** 补某一天。成本按已补次数递增；余额不够就不动。 */
    suspend fun backfill(date: LocalDate, now: Long = System.currentTimeMillis()): Result<CheckInResult> =
        runCatching {
            container.database.withTransaction {
                val key = date.toString()
                require(key < Dates.today().toString()) { "只能补今天以前的" }
                require(container.checkInDao.getByDate(key) == null) { "这天已经打过了" }

                val backfilled = container.checkInDao.countBackfill()
                val cost = 50 + 25 * backfilled
                val balance = container.coinDao.balance()
                require(balance >= cost) { "金币不够：要 $cost，现有 $balance" }

                container.coinDao.insert(
                    CoinLedger(at = now, delta = -cost, reason = CoinReason.BACKFILL_SPEND, note = key),
                )
                val recent = container.checkInDao.recentDates(key, 120)
                val streak = Dates.streak(recent + key, date)
                container.checkInDao.insert(
                    CheckIn(date = key, at = now, coins = 0, backfill = true, streakAfter = streak),
                )
                CheckInResult(false, 0, streak, QuoteOf.theDay(key))
            }
        }

    suspend fun balance(): Int = container.coinDao.balance()

    suspend fun backfillCost(): Int = 50 + 25 * container.checkInDao.countBackfill()
}
