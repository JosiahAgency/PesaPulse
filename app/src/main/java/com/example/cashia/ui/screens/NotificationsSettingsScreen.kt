package com.example.cashia.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashia.models.SettingsViewModel
import com.example.cashia.ui.reusedElements.PesaDialog
import com.example.cashia.ui.reusedElements.SectionCard
import com.example.cashia.ui.theme.screenContentPadding
import com.example.cashia.utility.BatteryOptimizationHelper
import com.example.cashia.utility.NotificationHelper
import com.example.cashia.utility.NotificationScheduler
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private enum class NotificationDialog { Time, Days, Threshold, Targets }

@Composable
fun NotificationsSettingsScreen(settingsViewModel: SettingsViewModel) {
    val is24Hour by settingsViewModel.use24Hour.collectAsStateWithLifecycle()
    val isDailyDigestOn by settingsViewModel.isDailyDigestEnabled.collectAsStateWithLifecycle()
    val isMonthlySummaryOn by settingsViewModel.isMonthlySummaryEnabled.collectAsStateWithLifecycle()
    val isUpcomingReminderOn by settingsViewModel.isUpcomingReminderEnabled.collectAsStateWithLifecycle()
    val upcomingReminderDays by settingsViewModel.upcomingReminderDays.collectAsStateWithLifecycle()
    val isLowBalanceOn by settingsViewModel.isLowBalanceAlertEnabled.collectAsStateWithLifecycle()
    val lowBalanceThreshold by settingsViewModel.lowBalanceThreshold.collectAsStateWithLifecycle()
    val isTargetReminderOn by settingsViewModel.isMonthlyTargetReminderEnabled.collectAsStateWithLifecycle()
    val monthlySpendingCap by settingsViewModel.monthlySpendingCap.collectAsStateWithLifecycle()
    val monthlySavingsGoal by settingsViewModel.monthlySavingsGoal.collectAsStateWithLifecycle()
    val reminderTime by settingsViewModel.reminderTime.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf<NotificationDialog?>(null) }
    val dismiss = { dialog = null }

    val context = LocalContext.current
    var isBatteryUnrestricted by remember {
        mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context))
    }
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    // Re-check on resume: the user may have just come back from system settings,
    // so the warning banners should clear immediately.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted =
                    BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
                notificationsEnabled =
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val reminderTimeText = remember(reminderTime, is24Hour) {
        val fmt = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "hh:mm a")
        val digest = LocalTime.of(reminderTime.first, reminderTime.second)
        val upcoming = LocalTime.of(
            NotificationScheduler.upcomingReminderHour(reminderTime.first), reminderTime.second
        )
        "Digest ${digest.format(fmt)} · due reminders ${upcoming.format(fmt)}"
    }

    // ── Dialogs ────────────────────────────────────────────────────────────
    when (dialog) {
        NotificationDialog.Time -> ReminderTimeDialog(
            hour = reminderTime.first,
            minute = reminderTime.second,
            is24Hour = is24Hour,
            onDismiss = dismiss,
            onConfirm = { h, m ->
                settingsViewModel.updateReminderTime(h, m)
                dismiss()
            }
        )

        NotificationDialog.Days -> NumberInputDialog(
            title = "Remind Me Before",
            message = "How many days ahead of a due date should upcoming reminders start?",
            label = "Days before",
            initial = upcomingReminderDays.toString(),
            onDismiss = dismiss,
            onSave = { text ->
                text.toIntOrNull()
                    ?.let { settingsViewModel.setUpcomingReminderDays(it.coerceIn(0, 30)) }
                dismiss()
            }
        )

        NotificationDialog.Threshold -> NumberInputDialog(
            title = "Low Balance Threshold",
            message = "Get alerted when your M-Pesa balance drops to or below this amount.",
            label = "KSh",
            initial = lowBalanceThreshold.toLong().toString(),
            onDismiss = dismiss,
            onSave = { text ->
                text.toDoubleOrNull()?.let { settingsViewModel.setLowBalanceThreshold(it) }
                dismiss()
            }
        )

        NotificationDialog.Targets -> TargetsDialog(
            cap = monthlySpendingCap,
            goal = monthlySavingsGoal,
            onDismiss = dismiss,
            onSave = { cap, goal ->
                settingsViewModel.setMonthlyTargets(cap, goal)
                dismiss()
            }
        )

        null -> Unit
    }

    // ── Content ────────────────────────────────────────────────────────────
    val showWarnings =
        !notificationsEnabled || (BatteryOptimizationHelper.isSupported && !isBatteryUnrestricted)
    val anyScheduledReminder = isDailyDigestOn || isUpcomingReminderOn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Only add the item when there is something to show, otherwise the empty
        // item still contributes a 24dp gap.
        if (showWarnings) item {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (!notificationsEnabled) {
                    SectionCard("Notifications are off") {
                        SettingsActionItem(
                            label = "Turn On Notifications",
                            subtitle = "Android is blocking Cashia's notifications, so none of the reminders below can be delivered.",
                            icon = Icons.Rounded.NotificationsOff,
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                )
                            }
                        )
                    }
                }
                if (BatteryOptimizationHelper.isSupported && !isBatteryUnrestricted) {
                    SectionCard("Reliability") {
                        SettingsActionItem(
                            label = "Fix Missed Reminders",
                            subtitle = "Battery optimization is ON for Cashia — this is the #1 reason reminders arrive late or not at all. Tap to allow background delivery.",
                            icon = Icons.Rounded.BatteryAlert,
                            onClick = {
                                BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(
                                    context
                                )
                            }
                        )
                    }
                }
            }
        }

        item {
            SectionCard("Daily & Monthly Reports") {
                SettingsToggleItem(
                    label = "Daily Payment Digest",
                    subtitle = "Evening recap of the day's spending & income.",
                    icon = Icons.Rounded.NotificationsActive,
                    checked = isDailyDigestOn,
                    onCheckedChange = settingsViewModel::setDailyDigestEnabled
                )
                SettingsToggleItem(
                    label = "Monthly Summary",
                    subtitle = "Report for the month that just ended.",
                    icon = Icons.Rounded.NotificationsActive,
                    checked = isMonthlySummaryOn,
                    onCheckedChange = settingsViewModel::setMonthlySummaryEnabled
                )
                SettingsActionItem(
                    label = "Reminder Time",
                    subtitle = reminderTimeText,
                    icon = Icons.Rounded.Schedule,
                    onClick = { dialog = NotificationDialog.Time },
                    enabled = anyScheduledReminder
                )
            }
        }

        item {
            SectionCard("Low Balance Alerts") {
                SettingsToggleItem(
                    label = "Low Balance Alerts",
                    subtitle = "Warn me when my M-Pesa balance drops too low.",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    checked = isLowBalanceOn,
                    onCheckedChange = settingsViewModel::setLowBalanceAlertEnabled
                )
                SettingsActionItem(
                    label = "Alert Threshold",
                    subtitle = NotificationHelper.ksh(lowBalanceThreshold),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    onClick = { dialog = NotificationDialog.Threshold },
                    enabled = isLowBalanceOn
                )
            }
        }

        item {
            SectionCard("Monthly Target") {
                SettingsToggleItem(
                    label = "Target Reminder",
                    subtitle = "Nag me weekly until I set a monthly target.",
                    icon = Icons.Rounded.Flag,
                    checked = isTargetReminderOn,
                    onCheckedChange = settingsViewModel::setMonthlyTargetReminderEnabled
                )
                // Targets are shared with Home/Insights, so this row stays enabled
                // even when the reminder toggle is off.
                SettingsActionItem(
                    label = "Spending Cap & Savings Goal",
                    subtitle = targetsSummary(monthlySpendingCap, monthlySavingsGoal),
                    icon = Icons.Rounded.Savings,
                    onClick = { dialog = NotificationDialog.Targets }
                )
            }
        }
    }
}

private fun targetsSummary(cap: Double?, goal: Double?): String = when {
    cap == null && goal == null -> "Not set yet"
    else -> listOfNotNull(
        cap?.let { "Cap ${NotificationHelper.ksh(it)}" },
        goal?.let { "Goal ${NotificationHelper.ksh(it)}" },
    ).joinToString(" · ")
}

// ── Dialog building blocks ─────────────────────────────────────────────────

@Composable
private fun DialogHeader(title: String, message: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    )
    Spacer(Modifier.height(8.dp))
    Text(
        message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun DialogActions(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "Save",
    confirmEnabled: Boolean = true,
) {
    Spacer(Modifier.height(12.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
    }
}

/** Digits-only input (days, KSh threshold). Save is disabled while the field is empty. */
@Composable
private fun NumberInputDialog(
    title: String,
    message: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    PesaDialog(onDismissRequest = onDismiss, modifier = Modifier.fillMaxWidth()) {
        DialogHeader(title, message)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.filter(Char::isDigit) },
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
        DialogActions(
            onCancel = onDismiss,
            onConfirm = { onSave(text) },
            confirmEnabled = text.isNotBlank()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val state =
        rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = is24Hour)
    PesaDialog(onDismissRequest = onDismiss) {
        TimePicker(state = state)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("Confirm") }
        }
    }
}

/** Blank field = "clear this target" (null), which the ViewModel and dialog copy rely on. */
@Composable
private fun TargetsDialog(
    cap: Double?,
    goal: Double?,
    onDismiss: () -> Unit,
    onSave: (Double?, Double?) -> Unit,
) {
    var capText by remember { mutableStateOf(cap.toInputText()) }
    var goalText by remember { mutableStateOf(goal.toInputText()) }
    val valid = capText.isValidTarget() && goalText.isValidTarget()
    val month = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"))

    PesaDialog(onDismissRequest = onDismiss, modifier = Modifier.fillMaxWidth()) {
        DialogHeader(
            title = "Monthly Target - $month",
            message = "Shared with Home and Insights for this month. Leave a field blank to clear it."
        )
        OutlinedTextField(
            value = capText,
            onValueChange = { capText = it },
            label = { Text("Spending cap (KSh)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = goalText,
            onValueChange = { goalText = it },
            label = { Text("Savings goal (KSh)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
        DialogActions(
            onCancel = onDismiss,
            onConfirm = { onSave(capText.toDoubleOrNull(), goalText.toDoubleOrNull()) },
            confirmEnabled = valid
        )
    }
}

private fun Double?.toInputText(): String =
    this?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""

private fun String.isValidTarget(): Boolean =
    isBlank() || toDoubleOrNull()?.let { it.isFinite() && it > 0 } == true
