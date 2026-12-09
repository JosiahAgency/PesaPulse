package com.example.cashia.utility

import com.example.cashia.ui.navigation.AppDestinations
import java.time.LocalDate
import java.time.format.DateTimeParseException

private val simpleRoutes = setOf(
    AppDestinations.Dashboard.route,
    AppDestinations.Transactions.route,
    AppDestinations.UpcomingPayments.route,
    AppDestinations.NotificationsSettings.route,
)

private val summaryPeriods = setOf("day", "month")

/** Notification extras are external input; only registered destinations are accepted. */
fun validatedNotificationRoute(route: String): String? {
    if (route in simpleRoutes) return route
    val parts = route.split('/')
    if (parts.size != 3 || parts[0] != "summary_report" || parts[1] !in summaryPeriods) return null
    return try {
        val date = LocalDate.parse(parts[2])
        if (date.toString() == parts[2]) route else null
    } catch (_: DateTimeParseException) {
        null
    }
}
