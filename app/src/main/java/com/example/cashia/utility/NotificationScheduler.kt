package com.example.cashia.utility

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.cashia.models.DailyDigestWorker
import com.example.cashia.models.MonthlySummaryWorker
import com.example.cashia.models.MonthlyTargetReminderWorker
import com.example.cashia.models.UpcomingReminderWorker
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * All summary notifications are self-chaining one-time work: each run enqueues
 * the next occurrence at an exact wall-clock time. (PeriodicWorkRequest drifts
 * after doze deferrals, so it isn't used here.)
 */
object NotificationScheduler {

    private const val MIN_DELAY_MS = 1_000L

    fun isDailyChainNeeded() =
        PesaTimeConfiguration.isDailyDigestEnabled || PesaTimeConfiguration.isLowBalanceAlertEnabled

    fun scheduleAll(context: Context) {
        if (PesaTimeConfiguration.isDailyDigestEnabled) scheduleDailyDigest(
            context,
            keepExisting = true
        )
        if (PesaTimeConfiguration.isMonthlySummaryEnabled) scheduleMonthly(
            context,
            keepExisting = true
        )
        if (PesaTimeConfiguration.isUpcomingReminderEnabled) scheduleUpcomingReminders(
            context,
            keepExisting = true
        )
        if (PesaTimeConfiguration.isMonthlyTargetReminderEnabled) scheduleMonthlyTargetReminder(
            context,
            keepExisting = true
        )
    }

    /**
     * [fromWorker] must be true when called from inside the worker itself:
     * REPLACE would cancel the running instance, APPEND_OR_REPLACE chains after it.
     */
    fun scheduleDailyDigest(
        context: Context,
        fromWorker: Boolean = false,
        keepExisting: Boolean = false
    ) {
        if (!isDailyChainNeeded()) return
        enqueue<DailyDigestWorker>(
            context, DailyDigestWorker.WORK_NAME, NotificationStream.DAILY,
            millisUntil(PesaTimeConfiguration.reminderHour, PesaTimeConfiguration.reminderMinute),
            fromWorker, keepExisting
        )
    }

    /** Upcoming reminders run one hour before the digest so they land first. */
    fun upcomingReminderHour(digestHour: Int) = (digestHour - 1).coerceAtLeast(0)
    fun scheduleMonthly(
        context: Context,
        fromWorker: Boolean = false,
        keepExisting: Boolean = false
    ) {
        if (!PesaTimeConfiguration.isMonthlySummaryEnabled) return
        enqueue<MonthlySummaryWorker>(
            context, MonthlySummaryWorker.WORK_NAME, NotificationStream.MONTHLY,
            millisUntilFirstOfNextMonth(), fromWorker, keepExisting
        )
    }

    fun scheduleUpcomingReminders(
        context: Context,
        fromWorker: Boolean = false,
        keepExisting: Boolean = false
    ) {
        if (!PesaTimeConfiguration.isUpcomingReminderEnabled) return
        // Run 1 hour before the main digest so reminders land first
        val h = upcomingReminderHour(PesaTimeConfiguration.reminderHour)
        enqueue<UpcomingReminderWorker>(
            context, UpcomingReminderWorker.WORK_NAME, NotificationStream.UPCOMING,
            millisUntil(h, PesaTimeConfiguration.reminderMinute), fromWorker, keepExisting
        )
    }

    /** Weekly check at the user's reminder time; nags only while no target is set (see the worker). */
    fun scheduleMonthlyTargetReminder(
        context: Context,
        fromWorker: Boolean = false,
        keepExisting: Boolean = false
    ) {
        if (!PesaTimeConfiguration.isMonthlyTargetReminderEnabled) return
        enqueue<MonthlyTargetReminderWorker>(
            context, MonthlyTargetReminderWorker.WORK_NAME, NotificationStream.TARGET,
            millisUntilNextWeekAtReminderTime(), fromWorker, keepExisting
        )
    }

    private fun policy(fromWorker: Boolean, keepExisting: Boolean) = when {
        fromWorker -> ExistingWorkPolicy.APPEND_OR_REPLACE
        keepExisting -> ExistingWorkPolicy.KEEP
        else -> ExistingWorkPolicy.REPLACE
    }

    private inline fun <reified W : ListenableWorker> enqueue(
        context: Context,
        workName: String,
        stream: NotificationStream,
        delayMs: Long,
        fromWorker: Boolean,
        keepExisting: Boolean,
    ) {
        val policy = policy(fromWorker, keepExisting)
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName,
            policy,
            OneTimeWorkRequestBuilder<W>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
        )
        // With KEEP the existing request wins, so don't overwrite its recorded time
        // unless nothing valid is recorded.
        val now = System.currentTimeMillis()
        if (policy != ExistingWorkPolicy.KEEP ||
            NotificationRuntimeStore.getStatus(context, stream).nextRunAt <= now
        ) {
            NotificationRuntimeStore.recordNextRun(context, stream, now + delayMs)
        }
    }

    // ── Scheduling helpers ─────────────────────────────────────────────────
    /** Millis from now until the clock next hits hour:minute. */
    private fun millisUntil(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate()
            .atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        // 5s guard: if the worker ever runs marginally early, don't re-target the same minute.
        if (!target.isAfter(now.plusSeconds(5))) target = target.plusDays(1)
        return Duration.between(now, target).toMillis().coerceAtLeast(MIN_DELAY_MS)
    }

    private fun millisUntilFirstOfNextMonth(): Long {
        val now = LocalDateTime.now()
        val target = LocalDate.now().withDayOfMonth(1).plusMonths(1).atTime(9, 0)
        return Duration.between(now, target).toMillis().coerceAtLeast(MIN_DELAY_MS)
    }

    private fun millisUntilNextWeekAtReminderTime(): Long {
        val now = LocalDateTime.now()
        val target = now.toLocalDate().plusDays(7).atTime(
            LocalTime.of(
                PesaTimeConfiguration.reminderHour.coerceIn(0, 23),
                PesaTimeConfiguration.reminderMinute.coerceIn(0, 59)
            )
        )
        return Duration.between(now, target).toMillis().coerceAtLeast(MIN_DELAY_MS)
    }
}
