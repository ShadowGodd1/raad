package com.adnan.akos.core

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Daily, device-protected housekeeping that runs without unlocking the encrypted database.
 *
 * DEK limitation: the database key (DEK) is only unwrapped by the user's passcode/biometric (or the
 * device keystore when App Lock is off), so background work cannot open Raad's SQLCipher database.
 * This worker therefore only touches NotificationHelper's device-protected cache files. Database-
 * dependent cleanup (trash purge, 30-day schedule rebuild, draining pending notifications/actions
 * into the Notification Centre) still runs on app open/unlock from AppViewModel.
 */
class MaintenanceWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { runMaintenance(applicationContext) }
            .onFailure { Log.w(TAG, "Daily maintenance failed", it) }
        return Result.success()
    }

    companion object {
        private const val TAG = "AKOS"

        /** Unique periodic work name used by AppViewModel; KEEP leaves an existing schedule untouched. */
        const val UNIQUE_NAME = "akos_daily_maintenance"

        /** Same grace window NotificationHelper.runCatchUp uses before treating a reminder as expired. */
        private const val EXPIRY_GRACE_MS = 5_000L

        /**
         * Best-effort maintenance. Every step is isolated so one failure never skips the others, and
         * nothing here opens the encrypted database or requires the DEK. Pending notification/action
         * queues are left to the app's normal foreground drain so this worker never races with it.
         */
        fun runMaintenance(ctx: Context) {
            val app = ctx.applicationContext
            runCatching { pruneExpiredAlerts(app) }.onFailure { Log.w(TAG, "Pruning expired alerts failed", it) }
            runCatching { refreshCachedPrayerCountdown(app) }.onFailure { Log.w(TAG, "Refreshing prayer countdown failed", it) }
        }

        /** Removes alerts and snoozes whose fire time passed more than five seconds ago from the DP cache. */
        private fun pruneExpiredAlerts(ctx: Context) {
            val cutoff = D.now() - EXPIRY_GRACE_MS
            val alerts = NotificationHelper.loadAlerts(ctx)
            val activeAlerts = alerts.filter { it.fireAt > cutoff }
            if (activeAlerts.size != alerts.size) NotificationHelper.saveAlerts(ctx, activeAlerts)
            val snoozes = NotificationHelper.loadSnoozes(ctx)
            val activeSnoozes = snoozes.filter { it.fireAt > cutoff }
            if (activeSnoozes.size != snoozes.size) NotificationHelper.saveSnoozes(ctx, activeSnoozes)
        }

        /**
         * Re-posts or cancels the silent ongoing prayer countdown from cached data only, and only when a
         * countdown cache exists. refreshPrayerCountdown never opens the database.
         */
        private fun refreshCachedPrayerCountdown(ctx: Context) {
            if (NotificationHelper.loadCountdown(ctx).isEmpty()) return
            NotificationHelper.refreshPrayerCountdown(ctx)
        }
    }
}
