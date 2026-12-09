package com.example.cashia.utility

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.cashia.MainActivity
import com.pesapulse.R
import java.util.Locale

object NotificationHelper {
    // v2 IDs: Android ignores importance changes on an existing channel, so the
    // informational channels moved to LOW need new IDs (old ones are deleted below).
    const val CH_DAILY = "ch_daily_digest_v2"
    const val CH_PERIODIC = "ch_periodic_summary_v2"
    const val CH_UPCOMING = "ch_upcoming_reminders"
    const val CH_OVERDUE = "ch_overdue_payments"
    const val CH_LOW_BALANCE = "ch_low_balance"
    const val CH_TARGET_NAG = "ch_monthly_target_v2"

    /** Intent extra carrying an in-app navigation route for the tapped notification. */
    const val EXTRA_ROUTE = "com.example.cashia.EXTRA_ROUTE"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Removed/superseded channels; harmless to call when absent.
        listOf("ch_weekly_summary", "ch_daily_digest", "ch_periodic_summary", "ch_monthly_target")
            .forEach { nm.deleteNotificationChannel(it) }
        listOf(
            NotificationChannel(CH_DAILY, "Daily Recap", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Evening snapshot of the day's spending & income" },
            NotificationChannel(
                CH_PERIODIC,
                "Monthly Summaries",
                NotificationManager.IMPORTANCE_LOW
            )
                .apply { description = "Report for the month that just ended" },
            NotificationChannel(
                CH_UPCOMING,
                "Upcoming Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
                .apply { description = "Alerts for upcoming due transactions" },
            NotificationChannel(CH_OVERDUE, "Overdue Payments", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Recurring alerts for payments past their due date" },
            NotificationChannel(
                CH_LOW_BALANCE,
                "Low Balance Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
                .apply {
                    description = "Warns when your M-Pesa balance drops below your threshold"
                },
            NotificationChannel(CH_TARGET_NAG, "Monthly Target", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Reminders to set a monthly spending/savings target" },
        ).forEach { nm.createNotificationChannel(it) }
    }

    /**
     * @param tag with [id], forms the unique notification key. Use a per-item tag
     * (e.g. "upcoming_<txId>") so different items never overwrite each other.
     * @return true only if the notification was actually handed to the system.
     */
    fun post(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String,
        deepLinkRoute: String? = null,
        tag: String? = null,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        val nmc = NotificationManagerCompat.from(context)
        if (!nmc.areNotificationsEnabled()) return false

        val pi = PendingIntent.getActivity(
            context, (tag?.hashCode() ?: 0) * 31 + id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                deepLinkRoute?.let { putExtra(EXTRA_ROUTE, it) }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Shown on the lock screen when the user hides sensitive content.
        val publicVersion = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_cashia)
            .setContentTitle("Cashia")
            .setContentText("Tap to view")
            .build()

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_cashia)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setPriority(
                if (channelId == CH_UPCOMING || channelId == CH_OVERDUE || channelId == CH_LOW_BALANCE)
                    NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .build()

        nmc.notify(tag, id, notification)
        return true
    }

    fun ksh(amount: Double) = "KSh ${String.format(Locale.US, "%,.0f", amount)}"
}
