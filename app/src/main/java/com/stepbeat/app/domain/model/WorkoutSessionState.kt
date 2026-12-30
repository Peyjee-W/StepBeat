package com.stepbeat.app.domain.model

import com.stepbeat.app.core.audio.SoundTimbre
import com.stepbeat.app.core.engine.LevelSpec
import com.stepbeat.app.data.repository.PresetCatalog

enum class WorkoutPhase {
    IDLE,
    RUNNING,
    PAUSED,
    ELEVATOR_BUFFER,
    FINISHED,
}

enum class PacingMode(val label: String, val shortLabel: String) {
    METRONOME("跟拍爬楼", "🎵 跟拍"),
    STEP_DRIVEN("随步打拍", "👟 随步"),
}

data class WorkoutSessionState(
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val pacingMode: PacingMode = PacingMode.METRONOME,
    val modeName: String = "自由模式",
    val landmarkId: String = PresetCatalog.DEFAULT_LANDMARK_ID,
    val buildingId: Long = 0L,
    val buildingName: String = "",
    val plannedMinuteLevels: List<Int>? = null,
    val currentLevel: Int = 8,
    val currentSpm: Int = LevelSpec.of(8).spm,
    val elapsedSeconds: Int = 0,
    val totalSteps: Int = 0,
    val completedFloors: Int = 0,
    val elevationMeters: Double = 0.0,
    val caloriesKcal: Double = 0.0,
    val minuteLevels: List<Int> = listOf(8),
    val beatPulseCount: Long = 0L,
    val lastBeatWasFloorAccent: Boolean = false,
    val bufferRemainingSeconds: Int = 0,
    val bufferTotalSeconds: Int = 45,
    val autoBufferActive: Boolean = false,
    val soundTimbre: SoundTimbre = SoundTimbre.ELECTRONIC,
    val hapticsEnabled: Boolean = true,
    val touchLocked: Boolean = false,
    val upcomingShiftNotice: String? = null,
    // 智能闭环实时状态
    val smartAlertBanner: String? = null,
    val actualSpm: Int = 0,
    val hasBarometer: Boolean = false,
    val liveHeartRateBpm: Int? = null,
    val zone2CruiseActive: Boolean = false,
    val zone2MinBpm: Int = 135,
    val zone2MaxBpm: Int = 148,
    val isZombieMode: Boolean = false,
    val zombieChaseRemainingSeconds: Int = 0,
    val ghostModeEnabled: Boolean = false,
    val ghostLabel: String? = null,
    val ghostStepDelta: Int = 0,
) {
    val currentMinuteIndex: Int
        get() = (elapsedSeconds / 60).coerceAtLeast(0)

    val formattedTime: String
        get() {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            return "%02d:%02d".format(mins, secs)
        }

    val isActiveSession: Boolean
        get() = phase == WorkoutPhase.RUNNING ||
            phase == WorkoutPhase.PAUSED ||
            phase == WorkoutPhase.ELEVATOR_BUFFER
}
