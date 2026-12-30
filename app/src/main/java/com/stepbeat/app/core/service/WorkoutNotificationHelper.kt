package com.stepbeat.app.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.stepbeat.app.MainActivity
import com.stepbeat.app.R
import com.stepbeat.app.domain.model.WorkoutPhase
import com.stepbeat.app.domain.model.WorkoutSessionState

object WorkoutNotificationHelper {
    const val CHANNEL_ID = "stepbeat_workout_channel"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildNotification(context: Context, state: WorkoutSessionState): Notification {
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_WORKOUT, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            10,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when (state.phase) {
            WorkoutPhase.ELEVATOR_BUFFER -> "乘梯缓冲中 · 剩余 ${state.bufferRemainingSeconds}s"
            WorkoutPhase.PAUSED -> "阶拍已暂停 · Level ${state.currentLevel} (${state.currentSpm} SPM)"
            else -> "阶拍运行中 · Level ${state.currentLevel} (${state.currentSpm} SPM)"
        }
        val subtitle = "已爬 ${state.completedFloors} 层 · ${state.formattedTime} · ${state.modeName}"

        val toggleAction = if (state.phase == WorkoutPhase.RUNNING) {
            NotificationCompat.Action.Builder(
                0,
                "暂停",
                servicePendingIntent(context, WorkoutForegroundService.ACTION_PAUSE, 11),
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                0,
                "继续",
                servicePendingIntent(context, WorkoutForegroundService.ACTION_RESUME, 12),
            ).build()
        }

        val bufferAction = if (state.phase == WorkoutPhase.ELEVATOR_BUFFER) {
            NotificationCompat.Action.Builder(
                0,
                "提前恢复",
                servicePendingIntent(context, WorkoutForegroundService.ACTION_RESUME, 13),
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                0,
                "乘梯缓冲",
                servicePendingIntent(context, WorkoutForegroundService.ACTION_BUFFER, 14),
            ).build()
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_stepbeat)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPending)
            .addAction(toggleAction)
            .addAction(bufferAction)
            .build()
    }

    private fun servicePendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WorkoutForegroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
