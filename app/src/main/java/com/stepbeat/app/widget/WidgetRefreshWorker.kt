package com.stepbeat.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        try {
            LandmarkPetWidget().updateAll(context)
            WeeklyCheckInWidget().updateAll(context)
        } catch (_: Exception) {
        }
    }

    fun scheduleMidnightRefresh(context: Context) {
        val now = LocalDateTime.now()
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay().plusMinutes(1)
        val initialDelayMinutes = Duration.between(now, nextMidnight).toMinutes().coerceAtLeast(1L)

        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "stepbeat_midnight_widget_refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}
