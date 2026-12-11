package com.example.cashia.ui.screens.analytics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cashia.models.AnalyticsContent
import com.example.cashia.models.CategoryTotal
import com.example.cashia.models.MpesaTransactions
import com.example.cashia.models.ResolvedCategory
import com.example.cashia.models.TrendBucket
import com.example.cashia.ui.reusedElements.GlassySurface
import com.example.cashia.ui.reusedElements.SectionLabel
import com.example.cashia.ui.reusedElements.SelectableBox
import com.example.cashia.ui.theme.LocalIncomeColor
import com.example.cashia.ui.theme.OnTrackGreen
import com.example.cashia.ui.theme.WarningOrange
import com.example.cashia.utility.PesaTimeConfiguration
import com.example.cashia.utility.RecurringMerchant
import com.example.cashia.utility.TransactionType
import com.example.cashia.utility.WeekdayPattern
import com.example.cashia.utility.formatCompactAmount
import com.example.cashia.utility.hourlyPattern
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

// ── 1. Weekday spend heatmap ──────────────────────────────────────────────
private fun heatColor(t: Float): Color = when {
    t < 0.5f -> lerp(Color(0xFF00B4D8), Color(0xFFFFD166), t / 0.5f)
    else -> lerp(Color(0xFFFFD166), Color(0xFFFA8231), (t - 0.5f) / 0.5f)
}

private data class DaySession(val label: String, val hours: IntRange, val color: Color)

private val DaySessions = listOf(
    DaySession("Dawn 🌙", 0..5, Color(0xFF9B5DE5)),
    DaySession("Morning ☀️", 6..11, Color(0xFFFFD166)),
    DaySession("Afternoon 🌤", 12..16, Color(0xFF06D6A0)),
    DaySession("Evening 🌆", 17..20, Color(0xFF118AB2)),
    DaySession("Night 🌛", 21..23, Color(0xFF6C63FF)),
)

private fun sessionColor(hour: Int) = DaySessions.first { hour in it.hours }.color

@Composable
fun WeekdaySpendCard(
    pattern: List<WeekdayPattern>
) {
    val max = remember(pattern) { pattern.maxOfOrNull { it.avgAmount }?.coerceAtLeast(1.0) ?: 1.0 }
    var expanded by remember { mutableStateOf(true) }

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("SPEND BY DAY OF WEEK")
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val peakDay = pattern.maxByOrNull { it.avgAmount }
                    pattern.forEach { p ->
                        val ratio = (p.avgAmount / max).toFloat()
                        val isPeak = p.day == peakDay?.day
                        val barColor =
                            if (isPeak) MaterialTheme.colorScheme.error else heatColor(ratio)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                p.day.getDisplayName(
                                    TextStyle.SHORT,
                                    LocalLocale.current.platformLocale
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                                color = if (isPeak)
                                    barColor
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(32.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(ratio)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    barColor.copy(
                                                        alpha = 0.55f
                                                    ), barColor
                                                )
                                            )
                                        )
                                )
                                if (isPeak) {
                                    Text(
                                        "peak",
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .padding(end = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 9.sp
                                    )
                                }
                            }
                            Text(
                                formatCompactAmount(p.avgAmount),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isPeak) FontWeight.Black else FontWeight.Normal,
                                color = if (isPeak)
                                    barColor
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(40.dp)
                            )
                        }
                    }

                    peakDay?.let {
                        Spacer(Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "💡 You spend most on ${
                                    it.day.getDisplayName(
                                        TextStyle.FULL,
                                        LocalLocale.current.platformLocale
                                    )
                                }s — avg ${PesaTimeConfiguration.formatCurrency(it.avgAmount)} per ${
                                    it.day.getDisplayName(
                                        TextStyle.SHORT,
                                        LocalLocale.current.platformLocale
                                    )
                                }",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── 2. Recurring merchants ────────────────────────────────────────────────

@Composable
fun RecurringMerchantsCard(
    merchants: List<RecurringMerchant>,
    type: String
) {
    if (merchants.isEmpty()) return

    var expanded by remember { mutableStateOf(true) }
    val accentColor = if (type == "expense") MaterialTheme.colorScheme.error
    else LocalIncomeColor.current

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("RECURRING PAYMENTS")
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnalyticsSubtitle("Merchants you pay in multiple months")
                    merchants.forEachIndexed { i, m ->
                        val tint = CategoryPalette[i % CategoryPalette.size]
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tint.copy(alpha = 0.06f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 10.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        m.recipient.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = tint
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        m.recipient,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    AnalyticsSubtitle(
                                        "${m.occurrences}× · last ${
                                            m.lastDate.format(
                                                DateTimeFormatter.ofPattern("dd MMM yy")
                                            )
                                        }"
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        PesaTimeConfiguration.formatCurrency(m.avgAmount),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        color = tint
                                    )
                                    AnalyticsSubtitle("avg / occurrence")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── 3. Time-of-day activity heatmap ──────────────────────────────────────

@Composable
fun TimeOfDayCard(transactions: List<MpesaTransactions>, type: String) {
    val pattern = remember(transactions, type) { hourlyPattern(transactions, type) }
    val hasData = pattern.any { it.txCount > 0 }
    if (!hasData) return

    val maxCount = remember(pattern) {
        pattern.maxOfOrNull { it.txCount }?.coerceAtLeast(1) ?: 1
    }
    var expanded by remember { mutableStateOf(true) }

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("ACTIVITY BY TIME OF DAY")
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 24 mini bars across the full width
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        pattern.forEach { hp ->
                            val ratio = hp.txCount.toFloat() / maxCount
                            val barColor = sessionColor(hp.hour)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((ratio * 48 + 4).dp)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(
                                        if (hp.txCount > 0) barColor.copy(alpha = 0.75f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                            )
                        }
                    }
                    // Hour labels at quarters
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("12am", "6am", "12pm", "6pm", "11pm").forEachIndexed { i, label ->
                            if (i > 0) Spacer(Modifier.weight(1f))
                            Text(
                                label, fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))

                    // Session summary chips
                    DaySessions.forEach { s ->
                        val sessionTxs = pattern.filter { it.hour in s.hours }
                        val count = sessionTxs.sumOf { it.txCount }
                        val total = sessionTxs.sumOf { it.totalAmount }
                        if (count == 0) return@forEach

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(s.color)
                                )
                                Text(
                                    s.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = s.color.copy(alpha = 0.15f),
                                ) {
                                    Text(
                                        "$count txn",
                                        modifier = Modifier.padding(
                                            horizontal = 8.dp,
                                            vertical = 2.dp
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = s.color
                                    )
                                }
                                Text(
                                    PesaTimeConfiguration.formatCurrency(total),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = s.color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── 4. Budget burn rate ───────────────────────────────────────────────────

@Composable
fun BurnRateCard(
    transactions: List<MpesaTransactions>,
    startDate: LocalDate,
    endDate: LocalDate,
    budget: Double? = null,
) {
    val today = LocalDate.now()
    val totalDays = remember(startDate, endDate) {
        (ChronoUnit.DAYS.between(startDate, endDate) + 1).toInt()
    }
    val elapsedDays = remember(startDate, today, endDate) {
        (ChronoUnit.DAYS.between(startDate, today.coerceAtMost(endDate)) + 1).toInt()
            .coerceAtLeast(1)
    }
    val totalSpend = remember(transactions, startDate, endDate) {
        transactions
            .filter {
                it.type == "expense" &&
                        it.reversedTxId == null &&
                        !LocalDate.parse(it.date).isBefore(startDate) &&
                        !LocalDate.parse(it.date).isAfter(endDate)
            }
            .sumOf { it.amount + it.knownFees }
    }

    if (totalSpend == 0.0) return

    val dailyRate = totalSpend / elapsedDays
    val projectedTotal = dailyRate * totalDays
    val remainingDays = (totalDays - elapsedDays).coerceAtLeast(0)
    val burnProgress = (elapsedDays.toFloat() / totalDays).coerceIn(0f, 1f)
    val pace = budget?.takeIf { it > 0 }?.let { (projectedTotal / it).toFloat() }
    val spendFraction = budget?.takeIf { it > 0 }
        ?.let { (totalSpend / it).toFloat().coerceIn(0f, 1f) } ?: burnProgress
    val colorScheme = MaterialTheme.colorScheme


    val burnColor = when {
        pace == null -> colorScheme.primary
        pace > 1f -> colorScheme.error
        pace > 0.85f -> WarningOrange
        else -> OnTrackGreen
    }


    var expanded by remember { mutableStateOf(true) }

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("BURN RATE")
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = EnterTransition.None,
                exit = ExitTransition.None
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Period progress bar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AnalyticsSubtitle(if (pace != null) "Spend vs Budget" else "Period progress")
                            AnalyticsSubtitle("Day $elapsedDays of $totalDays")
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(burnColor.copy(alpha = 0.15f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(spendFraction)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                burnColor.copy(alpha = 0.6f),
                                                burnColor
                                            )
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(burnProgress)
                                    .wrapContentWidth(Alignment.End)
                                    .width(2.dp)
                                    .background(colorScheme.onSurface.copy(alpha = 0.5f))
                            )
                        }
                    }

                    // Stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BurnStatChip(
                            label = "Daily avg",
                            value = PesaTimeConfiguration.formatCurrency(dailyRate),
                            color = colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        BurnStatChip(
                            label = "Projected total",
                            value = PesaTimeConfiguration.formatCurrency(projectedTotal),
                            color = burnColor,
                            modifier = Modifier.weight(1f)
                        )
                        BurnStatChip(
                            label = "Days left",
                            value = "$remainingDays",
                            color = colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Insight callout
                    val insight = when {
                        remainingDays == 0 -> "Period complete — you spent ${
                            PesaTimeConfiguration.formatCurrency(
                                totalSpend
                            )
                        } total."

                        pace != null && pace > 1f ->
                            "⚠️ High burn rate — at this pace you'll spend ${
                                PesaTimeConfiguration.formatCurrency(
                                    projectedTotal
                                )
                            } this period."

                        else ->
                            "At ${PesaTimeConfiguration.formatCurrency(dailyRate)}/day you'll spend ~${
                                PesaTimeConfiguration.formatCurrency(
                                    projectedTotal
                                )
                            } by end of period."
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            insight,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = burnColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BurnStatChip(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


// ── Trend (bar chart) ─────────────────────────────────────────────────────────

@Composable
fun TrendCard(content: AnalyticsContent) {
    val colors = MaterialTheme.colorScheme
    val type = content.type
    val accent = if (type == TransactionType.EXPENSE) colors.error else LocalIncomeColor.current
    val unit = if (content.monthlyBuckets) "month" else "day"

    var selected by remember(content.period, type) { mutableIntStateOf(-1) }
    val bucket = content.buckets.getOrNull(selected)

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel(if (type == TransactionType.EXPENSE) "SPENDING OVER TIME" else "INCOME OVER TIME")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    AnalyticsSubtitle(
                        if (bucket != null) bucketTitle(bucket.start, content.monthlyBuckets)
                        else "Total"
                    )
                    Text(
                        text = PesaTimeConfiguration.formatCurrency(
                            bucket?.valueFor(type) ?: content.typeTotal
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = accent
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    AnalyticsSubtitle("- - Avg per $unit")
                    Text(
                        text = PesaTimeConfiguration.formatCurrency(content.bucketAverage),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            TrendBarChart(
                buckets = content.buckets,
                type = type,
                accent = accent,
                monthly = content.monthlyBuckets,
                average = content.bucketAverage,
                selected = selected,
                onSelect = { selected = it }
            )
        }
    }
}

@Composable
private fun TrendBarChart(
    buckets: List<TrendBucket>,
    type: TransactionType,
    accent: Color,
    monthly: Boolean,
    average: Double,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val n = buckets.size
    if (n == 0) return

    val colors = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = colors.onSurfaceVariant, fontSize = 10.sp
    )
    val values = remember(buckets, type) { buckets.map { it.valueFor(type) } }
    val maxValue = remember(values) { (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0) * 1.1 }
    val labels = remember(buckets, monthly) { buckets.map { axisLabel(it.start, monthly, n) } }
    val labelEvery = if (n <= 12) 1 else ceil(n / 8.0).toInt()
    val currentSelected by rememberUpdatedState(selected)
    val gridColor = colors.onSurface.copy(alpha = 0.1f)
    val avgColor = colors.onSurfaceVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .semantics {
                contentDescription =
                    "Bar chart with $n ${if (monthly) "months" else "days"}. Tap a bar for its amount."
            }
            .pointerInput(n) {
                detectTapGestures { offset ->
                    val index = ((offset.x / size.width) * n).toInt().coerceIn(0, n - 1)
                    onSelect(if (index == currentSelected) -1 else index)
                }
            }
            .pointerInput(n) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSelect(((change.position.x / size.width) * n).toInt().coerceIn(0, n - 1))
                }
            }
    ) {
        val labelHeight = 18.dp.toPx()
        val chartH = size.height - labelHeight
        val slot = size.width / n
        val barW = (slot * 0.62f).coerceAtLeast(2.dp.toPx())
        val radius = CornerRadius((barW / 2f).coerceAtMost(4.dp.toPx()))

        drawLine(gridColor, Offset(0f, chartH), Offset(size.width, chartH), 1.dp.toPx())

        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - barW) / 2f
            val bucket = buckets[i]
            if (bucket.isFuture || v <= 0.0) {
                drawRoundRect(
                    color = accent.copy(alpha = if (bucket.isFuture) 0.08f else 0.18f),
                    topLeft = Offset(x, chartH - 2.dp.toPx()),
                    size = Size(barW, 2.dp.toPx()),
                    cornerRadius = CornerRadius(1.dp.toPx())
                )
            } else {
                val h = ((v / maxValue) * chartH).toFloat().coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = accent.copy(
                        alpha = when {
                            selected == i -> 1f
                            selected < 0 -> 0.85f
                            else -> 0.3f
                        }
                    ),
                    topLeft = Offset(x, chartH - h),
                    size = Size(barW, h),
                    cornerRadius = radius
                )
            }
        }

        if (average > 0.0) {
            val y = chartH - ((average / maxValue) * chartH).toFloat()
            drawLine(
                color = avgColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        }

        labels.forEachIndexed { i, text ->
            if (i % labelEvery != 0) return@forEachIndexed
            val layout = textMeasurer.measure(text, labelStyle)
            val x = (i * slot + slot / 2f - layout.size.width / 2f)
                .coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, chartH + 4.dp.toPx()))
        }
    }
}

private fun axisLabel(date: LocalDate, monthly: Boolean, count: Int): String = when {
    monthly -> date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    count <= 7 -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    else -> date.dayOfMonth.toString()
}

private fun bucketTitle(date: LocalDate, monthly: Boolean): String =
    date.format(
        DateTimeFormatter.ofPattern(
            if (monthly) "MMMM yyyy" else "EEE, d MMM yyyy",
            Locale.getDefault()
        )
    )

// ── Category breakdown ────────────────────────────────────────────────────────

private val CategoryPalette = listOf(
    Color(0xFF6C63FF), Color(0xFFFF6584), Color(0xFF43E97B),
    Color(0xFFFA8231), Color(0xFF00B4D8), Color(0xFFFFD166),
)

@Composable
fun CategoryBreakdownCard(
    content: AnalyticsContent,
    allCategories: List<ResolvedCategory>,
    haptic: HapticFeedback,
) {
    val colors = MaterialTheme.colorScheme
    val categoryMap = remember(allCategories) { allCategories.associateBy { it.id } }
    var expandedId by remember(content.period, content.type) { mutableStateOf<String?>(null) }
    val maxAmount = content.categories.maxOfOrNull { it.amount }?.coerceAtLeast(1.0) ?: 1.0
    val restColor = colors.onSurfaceVariant
    fun colorFor(index: Int, cat: CategoryTotal) =
        if (cat.isRest) restColor else CategoryPalette[index % CategoryPalette.size]

    GlassySurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionLabel(if (content.type == TransactionType.EXPENSE) "WHERE IT WENT" else "WHERE IT CAME FROM")

            // One bar showing how the total splits across categories.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                content.categories.forEachIndexed { i, cat ->
                    Box(
                        modifier = Modifier
                            .weight(cat.share.coerceAtLeast(0.01f))
                            .fillMaxHeight()
                            .background(colorFor(i, cat))
                    )
                }
            }

            content.categories.forEachIndexed { index, cat ->
                val resolved = categoryMap[cat.id]
                val color = colorFor(index, cat)
                val isExpanded = expandedId == cat.id
                val label = if (cat.isRest) "Other categories" else resolved?.label ?: cat.id
                val emoji = if (cat.isRest) "⋯" else resolved?.emoji ?: "📦"

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !cat.isRest) {
                            expandedId = if (isExpanded) null else cat.id
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(emoji, fontSize = 16.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = colors.onSurfaceVariant,
                                overflow = TextOverflow.Ellipsis
                            )
                            AnalyticsSubtitle(
                                "${percentText(cat.share)} · ${cat.count} " +
                                        if (cat.count == 1) "transaction" else "transactions"
                            )
                        }
                        Text(
                            text = PesaTimeConfiguration.formatCurrency(cat.amount),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.15f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(
                                    (cat.amount / maxAmount).toFloat().coerceIn(0.02f, 1f)
                                )
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        cat.transactions.take(5).forEach { tx ->
                            CategoryTransactionRow(tx = tx, accentColor = color, haptic)
                        }
                        if (cat.transactions.size > 5) {
                            AnalyticsSubtitle("+${cat.transactions.size - 5} more in this period")
                        }
                    }
                }
            }
        }
    }
}

private fun percentText(share: Float): String {
    val pct = share * 100f
    return if (pct > 0f && pct < 1f) "<1%" else "${pct.roundToInt()}%"
}

// ── Patterns: one card at a time ──────────────────────────────────────────────

@Composable
fun PatternsSection(
    content: AnalyticsContent,
    weekday: List<WeekdayPattern>,
    recurring: List<RecurringMerchant>,
    haptic: HapticFeedback,
) {
    val colors = MaterialTheme.colorScheme
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val typeKey = content.type.name.lowercase()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("PATTERNS")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Weekday", "Time of day", "Recurring").forEachIndexed { i, label ->
                val isSelected = tab == i
                SelectableBox(haptic, isSelected, { tab = i }, Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) colors.onPrimary
                        else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        when (tab) {
            0 -> WeekdaySpendCard(weekday)
            1 -> TimeOfDayCard(content.typeTransactions, typeKey)
            else -> if (recurring.isEmpty()) {
                GlassySurface(modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.padding(20.dp)) {
                        AnalyticsSubtitle("No payments repeat across multiple months in this period.")
                    }
                }
            } else RecurringMerchantsCard(recurring, typeKey)
        }
    }
}
