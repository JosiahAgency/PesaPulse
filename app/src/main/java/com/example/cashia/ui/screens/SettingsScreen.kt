package com.example.cashia.ui.screens

import android.app.Application
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.cashia.models.SettingsViewModel
import com.example.cashia.ui.navigation.AppDestinations
import com.example.cashia.ui.reusedElements.PesaDialog
import com.example.cashia.ui.reusedElements.SectionCard
import com.example.cashia.ui.theme.primaryGradient
import com.example.cashia.ui.theme.screenContentPadding
import com.example.cashia.utility.BiometricAuthenticator
import com.example.cashia.utility.PesaActions
import com.example.cashia.utility.PesaTimeConfiguration
import java.time.DayOfWeek

@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onFirstDayOfWeekChange: (DayOfWeek) -> Unit,
    navController: NavController,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val appVersion = remember { PesaTimeConfiguration.getAppVersion(context) }
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.provideFactory(context.applicationContext as Application)
    )

    // ViewModel is the single source of truth for everything shown here.
    val is24Hour by settingsViewModel.use24Hour.collectAsStateWithLifecycle()
    val isBiometricEnabled by settingsViewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    val firstDayOfWeek by settingsViewModel.firstDayOfWeek.collectAsStateWithLifecycle()

    val biometricAuthenticator = remember { BiometricAuthenticator(context) }
    var showDayPicker by remember { mutableStateOf(false) }

    if (showDayPicker) {
        WeekStartDialog(
            selected = firstDayOfWeek,
            onSelect = { day ->
                PesaActions.playClick(haptic)
                onFirstDayOfWeekChange(day)
                showDayPicker = false
            },
            onDismiss = { showDayPicker = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            SectionCard(title = "Categories") {
                SettingsActionItem(
                    label = "Manage Categories",
                    subtitle = "Add or update categories",
                    icon = Icons.Rounded.Category,
                    onClick = {
                        PesaActions.playSuccess(haptic)
                        navController.navigate("categories")
                    }
                )
            }
        }

        item {
            SectionCard(title = "Appearance") {
                SettingsToggleItem(
                    label = "App Theme",
                    subtitle = "Switch between Light & Dark Modes.",
                    icon = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    checked = isDarkTheme,
                    onCheckedChange = {
                        PesaActions.playClick(haptic)
                        onToggleTheme(it)
                    }
                )
                SettingsActionItem(
                    label = "Week Starts On",
                    subtitle = firstDayOfWeek.displayName(),
                    icon = Icons.Rounded.CalendarViewWeek,
                    onClick = {
                        PesaActions.playClick(haptic)
                        showDayPicker = true
                    }
                )
                SettingsToggleItem(
                    label = "24-Hour Clock",
                    subtitle = if (is24Hour) "Time shown in 24-hour format." else "Time shown in 12-hour format.",
                    icon = Icons.Rounded.Schedule,
                    checked = is24Hour,
                    onCheckedChange = {
                        PesaActions.playClick(haptic)
                        settingsViewModel.setUse24Hour(it)
                    }
                )
            }
        }

        item {
            SectionCard(title = "Security") {
                SettingsToggleItem(
                    label = "App Lock",
                    subtitle = "Secure your financial data with biometrics or device PIN.",
                    icon = Icons.Rounded.Fingerprint,
                    checked = isBiometricEnabled,
                    onCheckedChange = { enable ->
                        PesaActions.playClick(haptic)
                        if (!enable) {
                            settingsViewModel.setBiometric(false)
                        } else {
                            // Only turn it on after the user proves they can pass the prompt.
                            (context as? FragmentActivity)?.let { activity ->
                                biometricAuthenticator.promptAuthenticator(
                                    activity = activity,
                                    onSuccess = { settingsViewModel.setBiometric(true) },
                                    onError = { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }

        item {
            SectionCard("Notifications") {
                SettingsActionItem(
                    label = "Reminders & Alerts",
                    subtitle = "Digests, upcoming/overdue payments, low balance & monthly targets",
                    icon = Icons.Rounded.NotificationsActive,
                    onClick = {
                        PesaActions.playClick(haptic)
                        navController.navigate(AppDestinations.NotificationsSettings.route)
                    }
                )
            }
        }

        item {
            SectionCard(title = "Data") {
                SettingsActionItem(
                    label = "Export Transactions",
                    subtitle = "Export your history to CSV",
                    icon = Icons.Rounded.FileDownload,
                    onClick = {
                        PesaActions.playClick(haptic)
                        navController.navigate(AppDestinations.Export.route)
                    }
                )
            }
        }

        item { AboutSection(appVersion) }
    }
}

private fun DayOfWeek.displayName() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun WeekStartDialog(
    selected: DayOfWeek,
    onSelect: (DayOfWeek) -> Unit,
    onDismiss: () -> Unit,
) {
    PesaDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CalendarViewWeek, null, tint = MaterialTheme.colorScheme.primary)
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "Week Starts On",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Transactions will be grouped starting from this day.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        Spacer(Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DayOfWeek.entries) { day ->
                val isSelected = day == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(day) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = day.displayName(),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            brush = if (isSelected) primaryGradient() else null,
                        ),
                        color = if (!isSelected) MaterialTheme.colorScheme.onSurface else Color.Unspecified
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AboutSection(appVersion: String) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }

    SectionCard(title = "About") {
        SettingsActionItem(
            label = "PesaPulse Version",
            subtitle = appVersion,
            icon = Icons.Rounded.Info,
            onClick = {
                PesaActions.playClick(haptic)
                expanded = !expanded
            },
            isExpanded = expanded
        )
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "PesaPulse is your intelligent financial heartbeat. By securely transforming M-Pesa SMS alerts into real-time visual insights, we turn your transaction history into a roadmap for wealth.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 20.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FeatureSmallBadge("Zero Manual Entry", Icons.Rounded.AutoAwesome)
                    FeatureSmallBadge("100% Offline", Icons.Rounded.Shield)
                }
                Text(
                    "By: George Josiah",
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clickable { PesaActions.playClick(haptic) },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Black,
                        brush = primaryGradient(),
                    )
                )
            }
        }
    }
}

// ── Shared row components (also used by NotificationsSettingsScreen) ────────

@Composable
fun FeatureSmallBadge(text: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}

/** Whole row is the touch target; the switch itself is display-only. */
@Composable
fun SettingsToggleItem(
    label: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsIconBox(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                checkedBorderColor = Color.Transparent,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        )
    }
}

/** [enabled] = false dims the row and ignores taps (used when its parent toggle is off). */
@Composable
fun SettingsActionItem(
    label: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isExpanded: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(16.dp)
            .alpha(if (enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsIconBox(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Light
            )
        }
        Icon(
            imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SettingsIconBox(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
