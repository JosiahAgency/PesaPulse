package com.example.cashia.models

import com.example.cashia.utility.TimeScope
import com.example.cashia.utility.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** One selected window. All navigation and comparison rules live here. */
data class PeriodSelection(val scope: TimeScope, val start: LocalDate, val end: LocalDate) {

    val dayCount: Long get() = ChronoUnit.DAYS.between(start, end) + 1

    fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)

    val label: String
        get() = when (scope) {
            TimeScope.DAY -> start.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy"))
            TimeScope.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            TimeScope.YEAR -> start.year.toString()
            TimeScope.WEEK, TimeScope.CUSTOM ->
                "${start.format(DateTimeFormatter.ofPattern("d MMM"))} – " +
                        end.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
        }

    val comparisonLabel: String
        get() = when (scope) {
            TimeScope.DAY -> "vs yesterday"
            TimeScope.WEEK -> "vs last week"
            TimeScope.MONTH -> "vs last month"
            TimeScope.YEAR -> "vs last year"
            TimeScope.CUSTOM -> "vs previous period"
        }

    fun shifted(direction: Int): PeriodSelection {
        val d = direction.toLong()
        return when (scope) {
            TimeScope.DAY -> copy(start = start.plusDays(d), end = end.plusDays(d))
            TimeScope.WEEK -> copy(start = start.plusWeeks(d), end = end.plusWeeks(d))
            TimeScope.MONTH -> YearMonth.from(start).plusMonths(d)
                .let { copy(start = it.atDay(1), end = it.atEndOfMonth()) }

            TimeScope.YEAR -> copy(
                start = LocalDate.of(start.year + direction, 1, 1),
                end = LocalDate.of(start.year + direction, 12, 31)
            )

            TimeScope.CUSTOM -> copy(
                start = start.plusDays(dayCount * d), end = end.plusDays(dayCount * d)
            )
        }
    }

    /**
     * The window to compare against. While the period is still running, the previous window is
     * cut to the same number of elapsed days, so "this month so far" isn't compared with a full
     * last month.
     */
    fun comparisonRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val prev = shifted(-1)
        if (!contains(today)) return prev.start to prev.end
        val elapsed = ChronoUnit.DAYS.between(start, today)
        return prev.start to minOf(prev.end, prev.start.plusDays(elapsed))
    }

    companion object {
        fun around(scope: TimeScope, anchor: LocalDate, firstDay: DayOfWeek): PeriodSelection =
            when (scope) {
                TimeScope.DAY -> PeriodSelection(scope, anchor, anchor)
                TimeScope.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(firstDay))
                    .let { PeriodSelection(scope, it, it.plusDays(6)) }

                TimeScope.MONTH -> YearMonth.from(anchor)
                    .let { PeriodSelection(scope, it.atDay(1), it.atEndOfMonth()) }

                TimeScope.YEAR -> PeriodSelection(
                    scope, LocalDate.of(anchor.year, 1, 1), LocalDate.of(anchor.year, 12, 31)
                )

                TimeScope.CUSTOM -> PeriodSelection(scope, anchor.withDayOfMonth(1), anchor)
            }
    }
}

data class AnalyticsUiState(
    val selectedType: TransactionType,
    val period: PeriodSelection,
    val canGoForward: Boolean,
)

data class PeriodSummary(
    val period: PeriodSelection,
    val income: Double,
    val spent: Double,
    val unknownFeeCount: Int,
    val prevIncome: Double,
    val prevSpent: Double,
) {
    val net: Double get() = income - spent
    val incomeChange: Float? get() = change(income, prevIncome)
    val spentChange: Float? get() = change(spent, prevSpent)

    private fun change(cur: Double, prev: Double): Float? =
        if (prev <= 0.0) null else ((cur - prev) / prev).toFloat()
}

/** One bar: a day, or a month when the range is long. */
data class TrendBucket(
    val start: LocalDate,
    val income: Double,
    val expense: Double,
    val isFuture: Boolean,
) {
    fun valueFor(type: TransactionType) =
        if (type == TransactionType.INCOME) income else expense
}

data class CategoryTotal(
    val id: String,
    val amount: Double,
    val share: Float,
    val count: Int,
    val transactions: List<MpesaTransactions>,
) {
    val isRest: Boolean get() = id == REST_ID

    companion object {
        const val REST_ID = "__rest__"
    }
}

data class AnalyticsContent(
    val period: PeriodSelection,
    val type: TransactionType,
    val transactions: List<MpesaTransactions>,      // everything in the window, for BurnRateCard
    val typeTransactions: List<MpesaTransactions>,  // selected type, reversals excluded
    val buckets: List<TrendBucket>,
    val monthlyBuckets: Boolean,
    val typeTotal: Double,
    val bucketAverage: Double,
    val categories: List<CategoryTotal>,
)
