package com.example.cashia.models

import android.Manifest
import android.content.Context
import androidx.annotation.RequiresPermission
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.cashia.AppDatabase
import com.example.cashia.utility.NotificationHelper
import com.example.cashia.utility.NotificationRuntimeStore
import com.example.cashia.utility.NotificationScheduler
import com.example.cashia.utility.NotificationStream
import com.example.cashia.utility.PesaTimeConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class UpcomingReminderWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override suspend fun doWork(): Result = try {
        NotificationRuntimeStore.recordAttempt(context, NotificationStream.UPCOMING)
        run()
    } catch (e: Exception) {
        NotificationRuntimeStore.recordError(
            context,
            NotificationStream.UPCOMING,
            e.localizedMessage
        )
        Result.failure()
    } finally {
        // Queue tomorrow's run so the one-time chain never dies.
        NotificationScheduler.scheduleUpcomingReminders(context, fromWorker = true)
    }

    private suspend fun run(): Result {
        if (!PesaTimeConfiguration.isUpcomingReminderEnabled) return Result.success()

        val db = AppDatabase.getDatabase(context)
        val pending = withContext(Dispatchers.IO) { db.upcomingTransactionDao().getPendingOnce() }
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val window = PesaTimeConfiguration.upcomingReminderDaysBefore.toLong()

        val activeKeys = mutableSetOf<String>()
        var blocked = false

        pending.forEach { tx ->
            val dueDate = runCatching { LocalDate.parse(tx.dueDate) }.getOrNull() ?: return@forEach
            val daysUntil = ChronoUnit.DAYS.between(today, dueDate)
            val icon = if (tx.type == UpcomingType.INCOME) "💰" else "💸"
            val amount = NotificationHelper.ksh(tx.amount)

            if (daysUntil in 0..window) {
                val key = "up_${tx.id}_${tx.dueDate}"
                activeKeys += key
                val last = NotificationRuntimeStore.getItemNotifiedDay(context, key)
                val shouldNotify =
                    last != todayEpoch && (last < 0 || daysUntil <= 1 || daysUntil == window)
                if (shouldNotify) {
                    val whenText = when (daysUntil) {
                        0L -> "Due TODAY"
                        1L -> "Due TOMORROW"
                        else -> "Due in $daysUntil days"
                    }
                    val posted = NotificationHelper.post(
                        context,
                        id = 2000,
                        tag = "upcoming_${tx.id}",
                        channelId = NotificationHelper.CH_UPCOMING,
                        title = "⏰ ${tx.title}",
                        body = "$icon $amount • $whenText",
                        deepLinkRoute = "upcoming_payments"
                    )
                    if (posted) NotificationRuntimeStore.setItemNotifiedDay(
                        context,
                        key,
                        todayEpoch
                    )
                    else blocked = true
                }
            } else if (daysUntil < 0) {
                val key = "od_${tx.id}_${tx.dueDate}"
                activeKeys += key
                val last = NotificationRuntimeStore.getItemNotifiedDay(context, key)
                val shouldNotify = last < 0 || todayEpoch - last >= 7
                if (shouldNotify) {
                    val posted = NotificationHelper.post(
                        context,
                        id = 3000,
                        tag = "overdue_${tx.id}",
                        channelId = NotificationHelper.CH_OVERDUE,
                        title = "⚠️ ${tx.title}",
                        body = "$icon $amount • ⚠️ OVERDUE by ${abs(daysUntil)} day(s)",
                        deepLinkRoute = "upcoming_payments"
                    )
                    if (posted) NotificationRuntimeStore.setItemNotifiedDay(
                        context,
                        key,
                        todayEpoch
                    )
                    else blocked = true
                }
            }
        }

        NotificationRuntimeStore.pruneItems(context, activeKeys)
        if (blocked) NotificationRuntimeStore.recordError(
            context,
            NotificationStream.UPCOMING,
            "Notifications are blocked"
        )
        else NotificationRuntimeStore.recordSuccess(context, NotificationStream.UPCOMING)

        return Result.success()
    }

    companion object {
        const val WORK_NAME = "upcoming_reminders"

    }
}
