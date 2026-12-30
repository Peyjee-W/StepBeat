package com.stepbeat.app.core.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.stepbeat.app.StepBeatApplication
import com.stepbeat.app.core.media.BluetoothMediaControlManager
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.domain.model.WorkoutPhase
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class WorkoutForegroundService : LifecycleService() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var startedForeground = false
    private var mediaControlManager: BluetoothMediaControlManager? = null

    private val appContainer by lazy {
        (application as StepBeatApplication).container
    }
    private val engine by lazy { appContainer.workoutEngine }

    override fun onCreate() {
        super.onCreate()
        WorkoutNotificationHelper.ensureChannel(this)
        mediaControlManager = BluetoothMediaControlManager(
            context = this,
            onStepUp = {
                val before = engine.state.value.currentLevel
                engine.stepUpLevel()
                val after = engine.state.value.currentLevel
                if (after != before) {
                    engine.previewTimbre(engine.state.value.soundTimbre, isFloorAccent = false)
                    engine.speakCoach("${after}级")
                }
            },
            onStepDown = {
                val before = engine.state.value.currentLevel
                engine.stepDownLevel()
                val after = engine.state.value.currentLevel
                if (after != before) {
                    engine.previewTimbre(engine.state.value.soundTimbre, isFloorAccent = false)
                    engine.speakCoach("${after}级")
                }
            },
            onToggleElevatorBuffer = {
                if (engine.state.value.phase == WorkoutPhase.ELEVATOR_BUFFER) {
                    engine.skipElevatorBuffer()
                    engine.speakCoach("恢复爬楼")
                } else {
                    engine.startElevatorBuffer()
                }
            },
        )
        observeStateForNotification()
        observeMediaSessionToggle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                val initialLevel = intent.getIntExtra(EXTRA_INITIAL_LEVEL, 8)
                val modeName = intent.getStringExtra(EXTRA_MODE_NAME) ?: "自由模式"
                val landmarkId = intent.getStringExtra(EXTRA_LANDMARK_ID) ?: PresetCatalog.DEFAULT_LANDMARK_ID
                val plannedArray = intent.getIntArrayExtra(EXTRA_PLANNED_LEVELS)
                promoteToForeground()
                acquireWakeLock()
                if (!engine.state.value.isActiveSession) {
                    engine.startWorkoutSession(
                        initialLevel = initialLevel,
                        modeName = modeName,
                        landmarkId = landmarkId,
                        plannedMinuteLevels = plannedArray?.toList(),
                    )
                }
            }
            ACTION_PAUSE -> engine.pauseWorkout()
            ACTION_RESUME -> engine.resumeWorkout()
            ACTION_BUFFER -> engine.startElevatorBuffer()
            ACTION_STOP -> {
                engine.finishWorkout()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                if (engine.state.value.isActiveSession) {
                    promoteToForeground()
                    acquireWakeLock()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mediaControlManager?.release()
        mediaControlManager = null
        releaseWakeLock()
        super.onDestroy()
    }

    private fun observeMediaSessionToggle() {
        lifecycleScope.launch {
            combine(
                engine.state.map { it.phase == WorkoutPhase.RUNNING || it.phase == WorkoutPhase.ELEVATOR_BUFFER },
                appContainer.preferencesStore.preferencesFlow.map { it.bluetoothMediaControlEnabled },
            ) { isWorkoutRunning, blindControlEnabled ->
                isWorkoutRunning && blindControlEnabled
            }.distinctUntilChanged().collect { shouldIntercept ->
                mediaControlManager?.setActive(shouldIntercept)
            }
        }
    }

    private fun promoteToForeground() {
        if (startedForeground) return
        val notification = WorkoutNotificationHelper.buildNotification(this, engine.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                WorkoutNotificationHelper.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(WorkoutNotificationHelper.NOTIFICATION_ID, notification)
        }
        startedForeground = true
    }

    private fun observeStateForNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        lifecycleScope.launch {
            engine.state
                .map { s ->
                    NotificationSnapshot(
                        phase = s.phase,
                        level = s.currentLevel,
                        spm = s.currentSpm,
                        floors = s.completedFloors,
                        elapsedSeconds = s.elapsedSeconds,
                        bufferRemaining = s.bufferRemainingSeconds,
                        modeName = s.modeName,
                    )
                }
                .distinctUntilChanged()
                .collect {
                    val fullState = engine.state.value
                    if (fullState.isActiveSession) {
                        if (!startedForeground) {
                            promoteToForeground()
                        }
                        manager.notify(
                            WorkoutNotificationHelper.NOTIFICATION_ID,
                            WorkoutNotificationHelper.buildNotification(this@WorkoutForegroundService, fullState),
                        )
                    } else if (fullState.phase == WorkoutPhase.FINISHED) {
                        releaseWakeLock()
                        if (startedForeground) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            startedForeground = false
                        }
                    }
                }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StepBeat::WorkoutWakeLock").apply {
            setReferenceCounted(false)
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private data class NotificationSnapshot(
        val phase: WorkoutPhase,
        val level: Int,
        val spm: Int,
        val floors: Int,
        val elapsedSeconds: Int,
        val bufferRemaining: Int,
        val modeName: String,
    )

    companion object {
        const val ACTION_START = "com.stepbeat.app.action.START"
        const val ACTION_PAUSE = "com.stepbeat.app.action.PAUSE"
        const val ACTION_RESUME = "com.stepbeat.app.action.RESUME"
        const val ACTION_BUFFER = "com.stepbeat.app.action.BUFFER"
        const val ACTION_STOP = "com.stepbeat.app.action.STOP"

        const val EXTRA_INITIAL_LEVEL = "extra_initial_level"
        const val EXTRA_MODE_NAME = "extra_mode_name"
        const val EXTRA_LANDMARK_ID = "extra_landmark_id"
        const val EXTRA_PLANNED_LEVELS = "extra_planned_levels"

        fun startWorkout(
            context: Context,
            initialLevel: Int = 8,
            modeName: String = "自由模式",
            landmarkId: String = PresetCatalog.DEFAULT_LANDMARK_ID,
            plannedMinuteLevels: List<Int>? = null,
        ) {
            val intent = Intent(context, WorkoutForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_INITIAL_LEVEL, initialLevel)
                putExtra(EXTRA_MODE_NAME, modeName)
                putExtra(EXTRA_LANDMARK_ID, landmarkId)
                if (!plannedMinuteLevels.isNullOrEmpty()) {
                    putExtra(EXTRA_PLANNED_LEVELS, plannedMinuteLevels.toIntArray())
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopWorkout(context: Context) {
            val intent = Intent(context, WorkoutForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
