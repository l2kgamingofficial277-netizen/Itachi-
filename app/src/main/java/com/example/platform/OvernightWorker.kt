package com.example.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import java.util.concurrent.TimeUnit

/**
 * Android-compliant WorkManager job for scheduled routines and strictly non-destructive
 * Overnight Autonomous Draft Mode notifications. Respects battery & network limits.
 */
class ItachiRoutineWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Itachi Scheduled Routine"
        val details = inputData.getString(KEY_DETAILS)
            ?: "Review pending tasks and overnight drafts inside Project Itachi Mobile."
        showNotification(title, details)
        return Result.success()
    }

    private fun showNotification(title: String, body: String) {
        val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Itachi Routines & Reports",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            mgr.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        mgr.notify((System.currentTimeMillis() and 0xFFFF).toInt(), notification)
    }

    companion object {
        const val CHANNEL_ID = "itachi_routines"
        const val KEY_TITLE = "routine_title"
        const val KEY_DETAILS = "routine_details"

        fun scheduleReminder(context: Context, id: String, title: String, details: String, delayMinutes: Long) {
            val req = OneTimeWorkRequestBuilder<ItachiRoutineWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_TITLE to title, KEY_DETAILS to details))
                .addTag("itachi_reminder_$id")
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }

        fun scheduleDailyBriefing(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork("itachi_daily_briefing")
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val req = PeriodicWorkRequestBuilder<ItachiRoutineWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_TITLE to "Itachi Daily Briefing Ready",
                        KEY_DETAILS to "Open Dashboard to review pending tasks, memories, and overnight draft report."
                    )
                )
                .build()
            wm.enqueueUniquePeriodicWork("itachi_daily_briefing", ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun cancelAllScheduled(context: Context) {
            WorkManager.getInstance(context).cancelAllWork()
        }
    }
}
