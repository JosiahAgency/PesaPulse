package com.example.cashia.ui.screens.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowCircleLeft
import androidx.compose.material.icons.rounded.ArrowCircleRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashia.models.AnalyticsViewModel
import com.example.cashia.models.CategoryViewModel
import com.example.cashia.models.PeriodSelection
import com.example.cashia.models.PeriodSummary
import com.example.cashia.ui.reusedElements.EmptyStateMessage
import com.example.cashia.ui.reusedElements.GlassySurface
import com.example.cashia.ui.reusedElements.SelectableBox
import com.example.cashia.ui.reusedElements.Subtitles
import com.example.cashia.ui.theme.LocalIncomeColor
import com.example.cashia.ui.theme.screenContentPadding
import com.example.cashia.utility.PesaActions
import com.example.cashia.utility.PesaTimeConfiguration
import com.example.cashia.utility.TimeScope
import com.example.cashia.utility.TransactionType
import com.example.cashia.utility.showDatePicker
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun AnalyticsSubtitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Subtitles(text, modifier, color)
}

@Composable
fun AnalyticsScreen(
    categoryViewModel: CategoryViewModel,
    analyticsViewModel: AnalyticsViewModel
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val allCategories by categoryViewModel.allCategories.collectAsStateWithLifecycle()
    val state by analyticsViewModel.uiState.collectAsStateWithLifecycle()
    val summary by analyticsViewModel.summary.collectAsStateWithLifecycle()
    val content by analyticsViewModel.content.collectAsStateWithLifecycle()
    val budget by analyticsViewModel.monthlyBudget.collectAsStateWithLifecycle()
    val weekday by analyticsViewModel.weekdayPattern.collectAsStateWithLifecycle()
    val recurring by analyticsViewModel.recurringMerchants.collectAsStateWithLifecycle()

    val period = state.period

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "period") {
            PeriodHeader(
                period = period,
                canGoForward = state.canGoForward,
                haptic = haptic,
                onScope = analyticsViewModel::setScope,
                onPrev = { analyticsViewModel.shiftPeriod(-1) },
                onNext = { analyticsViewModel.shiftPeriod(1) },
                onCurrent = analyticsViewModel::jumpToCurrent,
                onPickStart = {
                    showDatePicker(
                        context, period.start, period.end, true,
                        analyticsViewModel::setCustomStartDate
                    )
                },
                onPickEnd = {
                    showDatePicker(
                        context, period.start, period.end, false,
                        analyticsViewModel::setCustomEndDate
                    )
                }
            )
        }

        item(key = "summary") {
            SummaryCard(
                summary = summary,
                selected = state.selectedType,
                comparisonLabel = period.comparisonLabel,
                haptic = haptic,
                onSelect = analyticsViewModel::setType
            )
        }

        if (period.scope == TimeScope.MONTH) {
            budget?.let { item(key = "budget") { MonthlyBudgetCard(it) } }
        }

        content?.let { c ->
            if (c.typeTotal > 0.0) {
                item(key = "trend") { TrendCard(c) }
                item(key = "categories") { CategoryBreakdownCard(c, allCategories, haptic) }
                if (c.type == TransactionType.EXPENSE && c.period.contains(LocalDate.now())) {
                    item(key = "burn") {
                        BurnRateCard(
                            c.transactions,
                            c.period.start,
                            c.period.end,
                            budget = if (period.scope == TimeScope.MONTH) budget?.budget?.spendingCap else null
                        )
                    }
                }
                item(key = "patterns") { PatternsSection(c, weekday, recurring, haptic) }
            } else {
                item(key = "empty") { InsightsEmptyState(c.type, c.period.label) }
            }
        }
    }
}

// ── Period header ─────────────────────────────────────────────────────────────

@Composable
private fun PeriodHeader(
    period: PeriodSelection,
    canGoForward: Boolean,
    haptic: HapticFeedback,
    onScope: (TimeScope) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isCurrent = remember(period) { period.contains(LocalDate.now()) }

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { PesaActions.playClick(haptic); onPrev() }) {
                    Icon(
                        Icons.Rounded.ArrowCircleLeft,
                        "Previous period",
                        tint = colors.onSurfaceVariant
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = period.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        color = colors.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCurrent) {
                        Text(
                            text = "Back to current",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            modifier = Modifier.clickable { PesaActions.playClick(haptic); onCurrent() }
                        )
                    }
                }
                IconButton(
                    onClick = { PesaActions.playClick(haptic); onNext() },
                    enabled = canGoForward
                ) {
                    Icon(
                        Icons.Rounded.ArrowCircleRight,
                        "Next period",
                        tint = colors.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TimeScope.WEEK to "Week",
                    TimeScope.MONTH to "Month",
                    TimeScope.YEAR to "Year",
                    TimeScope.CUSTOM to "Custom",
                ).forEach { (scope, label) ->
                    val isSelected = period.scope == scope
                    SelectableBox(haptic, isSelected, { onScope(scope) }, Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colors.onPrimary
                            else colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (period.scope == TimeScope.CUSTOM) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DatePill("FROM", period.start, Modifier.weight(1f), onPickStart)
                    DatePill("TO", period.end, Modifier.weight(1f), onPickEnd)
                }
            }
        }
    }
}

@Composable
private fun DatePill(label: String, date: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.primary.copy(alpha = 0.08f),
        border = BorderStroke(0.5.dp, colors.primary.copy(alpha = 0.3f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            AnalyticsSubtitle(label)
            Text(
                text = date.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

// ── Summary ───────────────────────────────────────────────────────────────────

@Composable
private fun SummaryCard(
    summary: PeriodSummary?,
    selected: TransactionType,
    comparisonLabel: String,
    haptic: HapticFeedback,
    onSelect: (TransactionType) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "Spent",
                    amount = summary?.spent,
                    change = summary?.spentChange,
                    upIsGood = false,
                    comparisonLabel = comparisonLabel,
                    color = colors.error,
                    isSelected = selected == TransactionType.EXPENSE,
                    onClick = { PesaActions.playClick(haptic); onSelect(TransactionType.EXPENSE) }
                )
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    label = "Income",
                    amount = summary?.income,
                    change = summary?.incomeChange,
                    upIsGood = true,
                    comparisonLabel = comparisonLabel,
                    color = LocalIncomeColor.current,
                    isSelected = selected == TransactionType.INCOME,
                    onClick = { PesaActions.playClick(haptic); onSelect(TransactionType.INCOME) }
                )
            }

            if (summary != null) {
                val net = summary.net
                val netColor = if (net >= 0) LocalIncomeColor.current else colors.error
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnalyticsSubtitle("Net (income − spending)")
                    Text(
                        text = (if (net >= 0) "+" else "−") +
                                PesaTimeConfiguration.formatCurrency(abs(net)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = netColor
                    )
                }
                if (summary.unknownFeeCount > 0) {
                    val n = summary.unknownFeeCount
                    Text(
                        text = "Fees missing on $n ${if (n == 1) "transaction" else "transactions"}, so totals are incomplete.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(
    modifier: Modifier,
    label: String,
    amount: Double?,
    change: Float?,
    upIsGood: Boolean,
    comparisonLabel: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) color.copy(alpha = 0.12f)
        else colors.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(
            if (isSelected) 1.5.dp else 0.5.dp,
            if (isSelected) color.copy(alpha = 0.4f) else colors.onSurface.copy(alpha = 0.06f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) color else colors.onSurfaceVariant
            )
            Text(
                text = amount?.let { PesaTimeConfiguration.formatCurrency(it) } ?: "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isSelected) color else colors.onSurface,
                maxLines = 1
            )
            DeltaLabel(change, upIsGood, comparisonLabel)
        }
    }
}

@Composable
private fun DeltaLabel(change: Float?, upIsGood: Boolean, comparisonLabel: String) {
    val colors = MaterialTheme.colorScheme
    if (change == null) {
        Text(
            "No comparison",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
        return
    }
    val pct = abs(change * 100).roundToInt()
    val arrow = when {
        pct == 0 -> "•"
        change > 0 -> "▲"
        else -> "▼"
    }
    val color = when {
        pct == 0 -> colors.onSurfaceVariant
        (change > 0) == upIsGood -> LocalIncomeColor.current
        else -> colors.error
    }
    Text(
        text = "$arrow $pct% $comparisonLabel",
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 2
    )
}

@Composable
private fun InsightsEmptyState(selectedType: TransactionType, periodLabel: String) {
    val typeLabel = selectedType.name.lowercase()
    val switchTo = if (selectedType == TransactionType.EXPENSE) "Income" else "Spent"
    EmptyStateMessage(
        title = "No $typeLabel data",
        message = "No $typeLabel transactions found for $periodLabel. " +
                "Try another period or switch to $switchTo above.",
        emoji = if (selectedType == TransactionType.EXPENSE) "💸" else "💰"
    )
}
