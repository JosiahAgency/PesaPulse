package com.example.cashia.ui.screens.summary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashia.models.CategoryViewModel
import com.example.cashia.models.ReportPeriod
import com.example.cashia.models.SummaryReportUiState
import com.example.cashia.models.SummaryReportViewModel
import com.example.cashia.ui.reusedElements.GlassySurface
import com.example.cashia.ui.reusedElements.SectionLabel
import com.example.cashia.ui.theme.LocalIncomeColor
import com.example.cashia.ui.theme.WarningOrange
import com.example.cashia.ui.theme.screenContentPadding
import com.example.cashia.utility.PesaActions
import com.example.cashia.utility.PesaTimeConfiguration
import kotlin.math.abs

/**
 * Detailed view of one daily or monthly summary — the screen that summary
 * notifications deep-link into. Prev/next chevrons and the Day/Month chips
 * make past periods browsable in-app.
 */

private val ChartPalette = listOf(
    Color(0xFF2196F3), Color(0xFF8B5CF6), Color(0xFFF59E0B),
    Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF6366F1),
)
private val OtherSliceColor = Color(0xFF94A8C4)

@Composable
fun SummaryReportScreen(
    viewModel: SummaryReportViewModel,
    categoryViewModel: CategoryViewModel,
) {
    val haptic = LocalHapticFeedback.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allCategories by categoryViewModel.allCategories.collectAsStateWithLifecycle()
    val categoryDisplay = remember(allCategories) {
        allCategories.associate { it.id to "${it.emoji} ${it.label}" }
    }
    val hasUnknownFees = remember(state.transactions) {
        state.transactions.any { it.type == "expense" && it.transactionCost == null }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "picker") {
            PeriodPicker(
                state = state,
                onPeriodChange = { PesaActions.playClick(haptic); viewModel.setPeriod(it) },
                onPrevious = { PesaActions.playClick(haptic); viewModel.previous() },
                onNext = { PesaActions.playClick(haptic); viewModel.next() },
            )
        }
        item(key = "hero") { HeroCard(state) }
        if (hasUnknownFees) item(key = "unknown_fees") { UnknownFeesChip() }
        if (state.prevIncome != 0.0 || state.prevExpenses != 0.0) {
            item(key = "comparison") { ComparisonCard(state) }
        }
        if (state.categorySpends.isNotEmpty()) {
            item(key = "categories") { CategoryDonutCard(state, categoryDisplay) }
        }
        if (state.topMerchants.isNotEmpty()) {
            item(key = "merchants") { TopRecipientsCard(state) }
        }
        if (state.txCount == 0) {
            item(key = "empty") {
                Text(
                    text = "🌿 No M-Pesa activity in this period",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp)
                )
            }
        }
    }
}

// ── Sections ─────────────────────────────────────────────────────────────────

@Composable
private fun PeriodPicker(
    state: SummaryReportUiState,
    onPeriodChange: (ReportPeriod) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.period == ReportPeriod.DAY,
                onClick = { onPeriodChange(ReportPeriod.DAY) },
                label = { Text("Daily") },
            )
            FilterChip(
                selected = state.period == ReportPeriod.MONTH,
                onClick = { onPeriodChange(ReportPeriod.MONTH) },
                label = { Text("Monthly") },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous period",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = state.label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onNext, enabled = state.canGoNext) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Next period",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeroCard(state: SummaryReportUiState) {
    val incomeColor = LocalIncomeColor.current
    val expenseColor = MaterialTheme.colorScheme.error
    val positive = state.net >= 0

    GlassySurface(modifier = Modifier.fillMaxWidth(), glow = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "Net",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${if (positive) "+" else "−"}${
                        PesaTimeConfiguration.formatCurrency(abs(state.net))
                    }",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                    color = if (positive) incomeColor else expenseColor
                )
                Text(
                    text = "${state.txCount} transaction${if (state.txCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowBar(state.income, state.expenses, incomeColor, expenseColor)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AmountBlock("Income", state.income, incomeColor, Modifier.weight(1f))
                AmountBlock("Expenses", state.expenses, expenseColor, Modifier.weight(1f))
            }

            if (state.transactionCost > 0) {
                Text(
                    text = "${PesaTimeConfiguration.formatCurrency(state.transactionCost)} in known fees",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun FlowBar(income: Double, expenses: Double, incomeColor: Color, expenseColor: Color) {
    val total = income + expenses
    val shape = RoundedCornerShape(50)
    if (total <= 0.0) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        return
    }
    val incomeShare by animateFloatAsState((income / total).toFloat(), tween(700), label = "flow")
    Row(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(shape)
    ) {
        if (incomeShare > 0.001f) {
            Box(
                Modifier
                    .weight(incomeShare)
                    .fillMaxHeight()
                    .background(incomeColor)
            )
        }
        if (incomeShare < 0.999f) {
            Box(
                Modifier
                    .weight(1f - incomeShare)
                    .fillMaxHeight()
                    .background(expenseColor)
            )
        }
    }
}

@Composable
private fun AmountBlock(
    label: String, amount: Double, color: Color, modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            PesaTimeConfiguration.formatCurrency(amount),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UnknownFeesChip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WarningOrange.copy(alpha = 0.14f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⚠️", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(10.dp))
        Text(
            "Totals exclude unknown fees and may understate spending.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ComparisonCard(state: SummaryReportUiState) {
    GlassySurface(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SectionLabel("vs ${state.prevLabel}")
            CompareBars("Income", state.income, state.prevIncome, higherIsBetter = true)
            CompareBars("Expenses", state.expenses, state.prevExpenses, higherIsBetter = false)
        }
    }
}

@Composable
private fun CompareBars(label: String, current: Double, previous: Double, higherIsBetter: Boolean) {
    val delta = current - previous
    val improved = if (higherIsBetter) delta >= 0 else delta <= 0
    val tone = if (improved) LocalIncomeColor.current else MaterialTheme.colorScheme.error
    val pct = if (previous > 0) abs(delta / previous * 100) else null
    val max = maxOf(current, previous, 1.0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = buildString {
                    append(if (delta >= 0) "▲ " else "▼ ")
                    append(PesaTimeConfiguration.formatCurrency(abs(delta)))
                    pct?.let { append("  ${"%.0f".format(it)}%") }
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = tone,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(tone.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        ValueBar("Now", current, (current / max).toFloat(), tone)
        ValueBar("Before", previous, (previous / max).toFloat(), MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun ValueBar(tag: String, amount: Double, fraction: Float, color: Color) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "bar")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(44.dp)
        )
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (animated > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(animated.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            PesaTimeConfiguration.formatCurrency(amount),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

private data class Slice(val label: String, val amount: Double, val color: Color)

@Composable
private fun CategoryDonutCard(state: SummaryReportUiState, categoryDisplay: Map<String, String>) {
    val total = state.expenses
    val slices = remember(state.categorySpends, categoryDisplay, total) {
        val top = state.categorySpends.mapIndexed { i, s ->
            Slice(
                categoryDisplay[s.categoryId] ?: prettify(s.categoryId),
                s.amount,
                ChartPalette[i % ChartPalette.size]
            )
        }
        val rest = total - top.sumOf { it.amount }
        if (rest > 1.0) top + Slice("Other", rest, OtherSliceColor) else top
    }

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionLabel("Where it went")
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                DonutChart(slices, total)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                slices.forEach { s ->
                    val pct = if (total > 0) s.amount / total * 100 else 0.0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(s.color)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            s.label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${"%.0f".format(pct)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            PesaTimeConfiguration.formatCurrency(s.amount),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutChart(slices: List<Slice>, total: Double) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(if (started) 1f else 0f, tween(900), label = "donut")

    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 24.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            var start = -90f
            val gap = if (slices.size > 1) 3f else 0f
            slices.forEach { s ->
                val sweep = if (total > 0) (s.amount / total).toFloat() * 360f * progress else 0f
                drawArc(
                    color = s.color,
                    startAngle = start,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Spent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                PesaTimeConfiguration.formatCurrency(total),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopRecipientsCard(state: SummaryReportUiState) {
    val max = state.topMerchants.maxOf { it.amount }.coerceAtLeast(1.0)

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionLabel("Top recipients")
            state.topMerchants.forEachIndexed { i, m ->
                val color = ChartPalette[i % ChartPalette.size]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${i + 1}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                            color = color
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                m.recipient,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                PesaTimeConfiguration.formatCurrency(m.amount),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(
                                        (m.amount / max).toFloat().coerceIn(0.02f, 1f)
                                    )
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        }
                        Text(
                            "${m.count} payment${if (m.count == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            state.biggestExpense?.let { tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WarningOrange.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "🔝 Biggest: ${tx.recipient}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        PesaTimeConfiguration.formatCurrency(tx.amount),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

private fun prettify(raw: String) =
    raw.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
