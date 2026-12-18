package com.example.cashia.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cashia.daos.TransactionDao
import com.example.cashia.utility.MonthlyBudget
import com.example.cashia.utility.PesaTimeConfiguration
import com.example.cashia.utility.RecurringMerchant
import com.example.cashia.utility.TimeScope
import com.example.cashia.utility.TransactionType
import com.example.cashia.utility.WeekdayPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class BudgetProgress(
    val budget: MonthlyBudget,
    val spent: Double,
    val netSaved: Double,
    val unknownFeeCount: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val dao: TransactionDao
) : ViewModel() {

    private val _type = MutableStateFlow(TransactionType.EXPENSE)
    private val _period = MutableStateFlow(
        PeriodSelection.around(
            TimeScope.MONTH, LocalDate.now(), PesaTimeConfiguration.firstDayOfWeek
        )
    )

    private fun stateOf(type: TransactionType, period: PeriodSelection) = AnalyticsUiState(
        selectedType = type,
        period = period,
        canGoForward = period.end.isBefore(LocalDate.now())
    )

    val uiState: StateFlow<AnalyticsUiState> = combine(_type, _period, ::stateOf)
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            stateOf(_type.value, _period.value)
        )

    /** Month budget headline; only shown by the UI in month view. */
    val monthlyBudget: StateFlow<BudgetProgress?> =
        combine(_period, PesaTimeConfiguration.changes) { p, _ -> YearMonth.from(p.start) }
            .flatMapLatest { month ->
                dao.getRangeSpendFlow(
                    month.atDay(1).toString(), month.atEndOfMonth().toString()
                ).map { row ->
                    BudgetProgress(
                        PesaTimeConfiguration.getMonthlyBudget(month),
                        row.spent,
                        row.earned - row.spent,
                        row.unknownFeeCount
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Income, spending and the comparable previous window, summed in SQL. */
    val summary: StateFlow<PeriodSummary?> = _period
        .flatMapLatest { p ->
            val (prevStart, prevEnd) = p.comparisonRange(LocalDate.now())
            combine(
                dao.getRangeSpendFlow(p.start.toString(), p.end.toString()),
                dao.getRangeSpendFlow(prevStart.toString(), prevEnd.toString())
            ) { cur, prev ->
                PeriodSummary(
                    period = p,
                    income = cur.earned,
                    spent = cur.spent,
                    unknownFeeCount = cur.unknownFeeCount,
                    prevIncome = prev.earned,
                    prevSpent = prev.spent
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The period travels with its rows, so a range change never pairs new dates with old data. */
    private val rows = _period.flatMapLatest { p ->
        dao.getTransactionsInRange(p.start.toString(), p.end.toString()).map { p to it }
    }

    /** Trend bars + category breakdown. `null` until the first result. */
    val content: StateFlow<AnalyticsContent?> = combine(rows, _type) { (period, txs), type ->
        buildContent(period, txs, type)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val weekdayPattern: StateFlow<List<WeekdayPattern>> = combine(_type, _period) { t, p -> t to p }
        .flatMapLatest { (type, p) ->
            dao.getWeekdaySpendPattern(
                type.name.lowercase(), p.start.toString(), p.end.toString()
            )
        }
        .map { rows ->
            val byDow = rows.associateBy { it.dow }
            DayOfWeek.entries.map { dow ->
                val row = byDow[dow.value % 7] // SQLite %w: 0 = Sunday
                WeekdayPattern(
                    day = dow,
                    avgAmount = if (row == null || row.activeDays == 0) 0.0
                    else row.totalAmount / row.activeDays,
                    txCount = row?.txCount ?: 0
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurringMerchants: StateFlow<List<RecurringMerchant>> =
        combine(_type, _period) { t, p -> t to p }
            .flatMapLatest { (type, p) ->
                dao.getRecurringMerchants(
                    type.name.lowercase(), p.start.toString(), p.end.toString(),
                    minMonths = 2, limit = 8
                )
            }
            .map { rows ->
                rows.map { row ->
                    RecurringMerchant(
                        recipient = row.recipient.trim(),
                        avgAmount = row.totalAmount / row.occurrences,
                        occurrences = row.occurrences,
                        lastDate = LocalDate.parse(row.lastDate),
                        totalAmount = row.totalAmount
                    )
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ── Content building (pure, runs on Dispatchers.Default) ──────────────────

    private fun buildContent(
        period: PeriodSelection,
        txs: List<MpesaTransactions>,
        type: TransactionType,
    ): AnalyticsContent {
        val today = LocalDate.now()
        val typeKey = type.name.lowercase()
        fun amountOf(tx: MpesaTransactions): Double =
            if (tx.type == "expense") tx.amount + tx.knownFees else tx.amount

        // A reversed expense is cancelled out, so it isn't counted.
        val counted = txs.filter { !(it.type == "expense" && it.reversedTxId != null) }

        // Trend buckets: days, or months once the range is long.
        val monthly = period.dayCount > MONTHLY_BUCKET_MIN_DAYS
        val income = HashMap<LocalDate, Double>()
        val expense = HashMap<LocalDate, Double>()
        for (tx in counted) {
            val d = runCatching { LocalDate.parse(tx.date) }.getOrNull() ?: continue
            val key = if (monthly) d.withDayOfMonth(1) else d
            when (tx.type) {
                "income" -> income.merge(key, tx.amount) { a, b -> a + b }
                "expense" -> expense.merge(key, tx.amount + tx.knownFees) { a, b -> a + b }
            }
        }
        val starts: List<LocalDate> =
            if (monthly) generateSequence(YearMonth.from(period.start)) { it.plusMonths(1) }
                .takeWhile { !it.isAfter(YearMonth.from(period.end)) }
                .map { it.atDay(1) }.toList()
            else generateSequence(period.start) { it.plusDays(1) }
                .takeWhile { !it.isAfter(period.end) }.toList()
        val buckets = starts.map {
            TrendBucket(it, income[it] ?: 0.0, expense[it] ?: 0.0, isFuture = it.isAfter(today))
        }
        val elapsed = buckets.filter { !it.isFuture }
        val average =
            if (elapsed.isEmpty()) 0.0 else elapsed.sumOf { it.valueFor(type) } / elapsed.size

        // Categories: top N, everything else merged into one bucket.
        val typed = counted.filter { it.type == typeKey }
        val total = typed.sumOf { amountOf(it) }
        val groups = typed.groupBy { it.category }
            .map { (id, list) ->
                CategoryTotal(
                    id = id,
                    amount = list.sumOf { amountOf(it) },
                    share = 0f,
                    count = list.size,
                    transactions = list.sortedByDescending { it.timestamp }
                )
            }
            .sortedByDescending { it.amount }
        val limited =
            if (groups.size <= TOP_CATEGORIES + 1) groups
            else groups.take(TOP_CATEGORIES) + groups.drop(TOP_CATEGORIES).let { rest ->
                CategoryTotal(
                    id = CategoryTotal.REST_ID,
                    amount = rest.sumOf { it.amount },
                    share = 0f,
                    count = rest.sumOf { it.count },
                    transactions = rest.flatMap { it.transactions }
                        .sortedByDescending { it.timestamp }
                )
            }
        val categories = limited.map {
            it.copy(share = if (total > 0.0) (it.amount / total).toFloat() else 0f)
        }

        return AnalyticsContent(
            period = period,
            type = type,
            transactions = txs,
            typeTransactions = typed,
            buckets = buckets,
            monthlyBuckets = monthly,
            typeTotal = total,
            bucketAverage = average,
            categories = categories
        )
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    fun setType(type: TransactionType) {
        _type.value = type
    }

    fun setScope(scope: TimeScope) = _period.update { current ->
        if (scope == current.scope) return@update current
        if (scope == TimeScope.CUSTOM) return@update current.copy(scope = scope)
        // Keep the user's place: re-scope around today if they're on the current period,
        // otherwise around the start of what they were looking at.
        val today = LocalDate.now()
        val anchor = if (current.contains(today)) today else current.start
        PeriodSelection.around(scope, anchor, PesaTimeConfiguration.firstDayOfWeek)
    }

    fun shiftPeriod(direction: Int) = _period.update { current ->
        val next = current.shifted(direction)
        if (direction > 0 && next.start.isAfter(LocalDate.now())) current else next
    }

    fun jumpToCurrent() = _period.update {
        PeriodSelection.around(it.scope, LocalDate.now(), PesaTimeConfiguration.firstDayOfWeek)
    }

    fun setCustomStartDate(date: LocalDate) = _period.update {
        PeriodSelection(TimeScope.CUSTOM, date, maxOf(date, it.end))
    }

    fun setCustomEndDate(date: LocalDate) = _period.update {
        PeriodSelection(TimeScope.CUSTOM, minOf(it.start, date), date)
    }

    companion object {
        private const val MONTHLY_BUCKET_MIN_DAYS = 93L
        private const val TOP_CATEGORIES = 6

        fun provideFactory(dao: TransactionDao): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AnalyticsViewModel(dao) as T
            }
    }
}
