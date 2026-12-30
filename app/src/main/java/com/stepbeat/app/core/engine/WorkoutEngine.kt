package com.stepbeat.app.core.engine

import com.stepbeat.app.core.audio.MetronomeAudioPlayer
import com.stepbeat.app.core.audio.SoundTimbre
import com.stepbeat.app.core.ble.BleHeartRateManager
import com.stepbeat.app.core.haptics.HapticPulseEngine
import com.stepbeat.app.core.sensors.ClimbMotionState
import com.stepbeat.app.core.sensors.StairSensorFusionEngine
import com.stepbeat.app.core.tts.VoiceCoachManager
import com.stepbeat.app.data.datastore.UserPreferences
import com.stepbeat.app.data.datastore.UserPreferencesStore
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.domain.model.PacingMode
import com.stepbeat.app.domain.model.WorkoutPhase
import com.stepbeat.app.domain.model.WorkoutSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 阶拍智能闭环状态机核心：
 * - 传感器融合（全自动气压乘梯缓冲 / 下楼护膝警报 / 真实步频校准防摸鱼）
 * - BLE 蓝牙心率 Zone 2 ERG 自动巡航
 * - 丧尸逃生 HIIT 剧情追逐 + 拟真高空海拔声景 + 影子竞速（Ghost Mode）
 */
class WorkoutEngine(
    private val preferencesStore: UserPreferencesStore,
    private val audioPlayer: MetronomeAudioPlayer,
    private val haptics: HapticPulseEngine,
    private val voiceCoach: VoiceCoachManager,
    private val sensorFusion: StairSensorFusionEngine,
    private val bleHeartRate: BleHeartRateManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(WorkoutSessionState(hasBarometer = sensorFusion.hasBarometer))
    val state: StateFlow<WorkoutSessionState> = _state.asStateFlow()

    @Volatile
    private var prefs: UserPreferences = UserPreferences()

    private val clock = PrecisionClock(onBeat = ::handleBeatTick)
    private var secondTickerJob: Job? = null
    private var lastAnnouncedFloorMilestone = 0

    // 智能闭环计时器与防抖变量
    private var lastKneeAlertElapsedSec = -999
    private var slowPaceStreakSec = 0
    private var hrLowStreakSec = 0
    private var hrHighStreakSec = 0
    private var zombiePreChaseLevel = 8
    private var lastWindElevationBucket = 0
    private var ghostStepsPerSec = 0.0
    private var lastGhostAnnounceSec = 0
    private var bannerClearAtSec = 0

    init {
        scope.launch {
            preferencesStore.preferencesFlow.collect { latest ->
                prefs = latest
                audioPlayer.setTimbre(latest.soundTimbre)
                _state.update { current ->
                    current.copy(
                        soundTimbre = latest.soundTimbre,
                        hapticsEnabled = latest.hapticsEnabled,
                        zone2CruiseActive = latest.zone2CruiseEnabled,
                        zone2MinBpm = latest.zone2MinBpm,
                        zone2MaxBpm = latest.zone2MaxBpm,
                        bufferTotalSeconds = if (current.phase == WorkoutPhase.ELEVATOR_BUFFER) {
                            current.bufferTotalSeconds
                        } else {
                            latest.defaultBufferSeconds
                        },
                    )
                }
            }
        }
        scope.launch {
            bleHeartRate.state.collect { hr ->
                _state.update { it.copy(liveHeartRateBpm = hr.currentBpm) }
            }
        }
        sensorFusion.onRealStepDetected = { liveSpm ->
            handleRealStepInStepDrivenMode(liveSpm)
        }
    }

    fun startWorkoutSession(
        initialLevel: Int = 8,
        modeName: String = "自由模式",
        landmarkId: String = PresetCatalog.DEFAULT_LANDMARK_ID,
        buildingId: Long = 0L,
        buildingName: String = "",
        plannedMinuteLevels: List<Int>? = null,
        isZombieMode: Boolean = false,
        ghostAvgSpm: Int? = null,
        ghostLabel: String? = null,
        pacingMode: PacingMode = PacingMode.METRONOME,
    ) {
        val cleanPlan = plannedMinuteLevels?.takeIf { it.isNotEmpty() }
            ?.map { it.coerceIn(LevelSpec.MIN_LEVEL, LevelSpec.MAX_LEVEL) }
        val startLevel = cleanPlan?.first() ?: initialLevel
        val spec = LevelSpec.of(startLevel)

        lastAnnouncedFloorMilestone = 0
        lastKneeAlertElapsedSec = -999
        slowPaceStreakSec = 0
        hrLowStreakSec = 0
        hrHighStreakSec = 0
        lastWindElevationBucket = 0
        lastGhostAnnounceSec = 0
        bannerClearAtSec = 0
        ghostStepsPerSec = if (ghostAvgSpm != null && ghostAvgSpm > 0) ghostAvgSpm / 60.0 else 0.0

        audioPlayer.setTimbre(prefs.soundTimbre)
        sensorFusion.start()

        _state.value = WorkoutSessionState(
            phase = WorkoutPhase.RUNNING,
            pacingMode = pacingMode,
            modeName = modeName,
            landmarkId = landmarkId,
            buildingId = buildingId,
            buildingName = buildingName,
            plannedMinuteLevels = cleanPlan,
            currentLevel = spec.level,
            currentSpm = if (pacingMode == PacingMode.STEP_DRIVEN) 0 else spec.spm,
            elapsedSeconds = 0,
            totalSteps = 0,
            completedFloors = 0,
            elevationMeters = 0.0,
            caloriesKcal = 0.0,
            minuteLevels = listOf(spec.level),
            beatPulseCount = 0L,
            lastBeatWasFloorAccent = false,
            bufferRemainingSeconds = 0,
            bufferTotalSeconds = prefs.defaultBufferSeconds,
            autoBufferActive = false,
            soundTimbre = prefs.soundTimbre,
            hapticsEnabled = prefs.hapticsEnabled,
            touchLocked = false,
            upcomingShiftNotice = null,
            smartAlertBanner = when {
                pacingMode == PacingMode.STEP_DRIVEN -> "👟 随步打拍模式：按你的节奏爬楼，每迈 1 阶自动打 1 拍"
                isZombieMode -> "🧟 丧尸逃生模式已启动：注意身后动静！"
                ghostAvgSpm != null -> "👻 影子竞速已启动：目标均速 $ghostAvgSpm SPM"
                prefs.zone2CruiseEnabled -> "❤️ Zone 2 心率巡航已开启 (${prefs.zone2MinBpm}-${prefs.zone2MaxBpm} BPM)"
                else -> null
            },
            hasBarometer = sensorFusion.hasBarometer,
            liveHeartRateBpm = bleHeartRate.state.value.currentBpm,
            zone2CruiseActive = prefs.zone2CruiseEnabled,
            zone2MinBpm = prefs.zone2MinBpm,
            zone2MaxBpm = prefs.zone2MaxBpm,
            isZombieMode = isZombieMode,
            zombieChaseRemainingSeconds = 0,
            ghostModeEnabled = ghostAvgSpm != null,
            ghostLabel = ghostLabel,
            ghostStepDelta = 0,
        )
        bannerClearAtSec = 6

        if (pacingMode == PacingMode.METRONOME) {
            clock.start(spec.intervalNanos)
        } else {
            clock.stop()
        }
        startSecondTicker()
        if (prefs.voiceCoachEnabled) {
            val intro = when {
                pacingMode == PacingMode.STEP_DRIVEN -> "已开启随步打拍模式，按自己的节奏爬楼，每迈一步自动打一拍"
                isZombieMode -> "丧尸逃生模式已启动，保持警惕，听节奏向上攀登"
                ghostAvgSpm != null -> "影子竞速开始，准备超越历史最佳的自己"
                else -> "开始${modeName}，当前等级 ${spec.level}"
            }
            voiceCoach.speak(intro)
        }
    }

    /** 运动中无缝切换「🎵 跟拍爬楼」与「👟 随步打拍」模式 */
    fun setPacingMode(mode: PacingMode) {
        val current = _state.value
        if (current.pacingMode == mode) return
        val spec = LevelSpec.of(current.currentLevel)
        _state.update { s ->
            s.copy(
                pacingMode = mode,
                currentSpm = if (mode == PacingMode.METRONOME) spec.spm else s.actualSpm,
                smartAlertBanner = if (mode == PacingMode.STEP_DRIVEN) {
                    "👟 已切换为随步打拍：每爬 1 个台阶自动打 1 拍"
                } else {
                    "🎵 已切换为跟拍模式：跟随 Level ${spec.level} (${spec.spm} SPM) 节拍"
                },
            )
        }
        bannerClearAtSec = current.elapsedSeconds + 4
        if (current.phase == WorkoutPhase.RUNNING) {
            if (mode == PacingMode.METRONOME) {
                clock.start(spec.intervalNanos)
            } else {
                clock.stop()
            }
        }
        if (prefs.voiceCoachEnabled) {
            voiceCoach.speak(if (mode == PacingMode.STEP_DRIVEN) "已切换为随步打拍模式" else "已切换为跟拍模式")
        }
    }

    /** 随步模式下支持手动点按记一阶（手持极稳或桌面测试时也能立刻打拍记步） */
    fun recordManualStep() {
        val s = _state.value
        if (s.phase != WorkoutPhase.RUNNING) return
        val liveSpm = s.actualSpm.takeIf { it > 0 } ?: s.currentSpm.takeIf { it > 0 } ?: 60
        handleRealStepInStepDrivenMode(liveSpm)
    }

    private fun handleRealStepInStepDrivenMode(liveSpm: Int) {
        val snapshot = _state.value
        if (snapshot.phase != WorkoutPhase.RUNNING || snapshot.pacingMode != PacingMode.STEP_DRIVEN) return
        val derivedLevel = closestLevelForSpm(liveSpm)
        _state.update { s ->
            val updatedMinutes = s.minuteLevels.toMutableList()
            val idx = s.currentMinuteIndex
            while (updatedMinutes.size <= idx) updatedMinutes.add(derivedLevel)
            updatedMinutes[idx] = derivedLevel
            s.copy(
                currentSpm = liveSpm,
                currentLevel = derivedLevel,
                minuteLevels = updatedMinutes,
            )
        }
        handleBeatTick()
    }

    private fun closestLevelForSpm(spm: Int): Int {
        var best = LevelSpec.MIN_LEVEL
        var bestDiff = Int.MAX_VALUE
        for (lvl in LevelSpec.MIN_LEVEL..LevelSpec.MAX_LEVEL) {
            val diff = abs(LevelSpec.of(lvl).spm - spm)
            if (diff < bestDiff) {
                bestDiff = diff
                best = lvl
            }
        }
        return best
    }

    fun stepUpLevel() = changeLevel(_state.value.currentLevel + 1)

    fun stepDownLevel() = changeLevel(_state.value.currentLevel - 1)

    fun changeLevel(targetLevel: Int) {
        val current = _state.value
        val clamped = targetLevel.coerceIn(LevelSpec.MIN_LEVEL, LevelSpec.MAX_LEVEL)
        if (clamped == current.currentLevel) return
        val spec = LevelSpec.of(clamped)
        _state.update { s ->
            val updatedMinutes = s.minuteLevels.toMutableList()
            val idx = s.currentMinuteIndex
            while (updatedMinutes.size <= idx) {
                updatedMinutes.add(spec.level)
            }
            updatedMinutes[idx] = spec.level
            s.copy(
                currentLevel = spec.level,
                currentSpm = spec.spm,
                minuteLevels = updatedMinutes,
            )
        }
        if (current.phase == WorkoutPhase.RUNNING && current.pacingMode == PacingMode.METRONOME) {
            clock.updateIntervalNanos(spec.intervalNanos)
        }
    }

    fun pauseWorkout() {
        if (_state.value.phase != WorkoutPhase.RUNNING && _state.value.phase != WorkoutPhase.ELEVATOR_BUFFER) return
        clock.stop()
        _state.update {
            it.copy(
                phase = WorkoutPhase.PAUSED,
                bufferRemainingSeconds = 0,
                autoBufferActive = false,
                upcomingShiftNotice = null,
            )
        }
    }

    fun resumeWorkout(fromAutoSensor: Boolean = false) {
        val current = _state.value
        if (current.phase != WorkoutPhase.PAUSED && current.phase != WorkoutPhase.ELEVATOR_BUFFER) return
        val spec = LevelSpec.of(current.currentLevel)
        _state.update {
            it.copy(
                phase = WorkoutPhase.RUNNING,
                bufferRemainingSeconds = 0,
                autoBufferActive = false,
                smartAlertBanner = if (fromAutoSensor) "🚀 检测到重新爬楼，已自动无缝恢复节奏" else it.smartAlertBanner,
            )
        }
        if (fromAutoSensor) {
            bannerClearAtSec = current.elapsedSeconds + 5
            if (prefs.voiceCoachEnabled) {
                voiceCoach.speak("检测到重新攀登，已自动恢复节奏")
            }
        }
        if (current.pacingMode == PacingMode.METRONOME) {
            clock.start(spec.intervalNanos)
        } else {
            clock.stop()
        }
        if (secondTickerJob?.isActive != true) {
            startSecondTicker()
        }
    }

    fun startElevatorBuffer(durationSeconds: Int = prefs.defaultBufferSeconds, autoTriggered: Boolean = false) {
        val current = _state.value
        if (current.phase != WorkoutPhase.RUNNING && current.phase != WorkoutPhase.PAUSED) return
        val safeDuration = durationSeconds.coerceIn(15, 120)
        clock.stop()
        _state.update {
            it.copy(
                phase = WorkoutPhase.ELEVATOR_BUFFER,
                bufferTotalSeconds = safeDuration,
                bufferRemainingSeconds = safeDuration,
                autoBufferActive = autoTriggered,
                upcomingShiftNotice = null,
                smartAlertBanner = if (autoTriggered) "🛗 气压传感器检测到乘梯下行，已自动暂停" else it.smartAlertBanner,
            )
        }
        if (secondTickerJob?.isActive != true) {
            startSecondTicker()
        }
        if (prefs.voiceCoachEnabled) {
            val msg = if (autoTriggered) "检测到乘梯下行，已自动暂停节拍" else "进入乘梯缓冲 $safeDuration 秒"
            voiceCoach.speak(msg)
        }
    }

    fun skipElevatorBuffer() {
        if (_state.value.phase != WorkoutPhase.ELEVATOR_BUFFER) return
        resumeWorkout()
    }

    fun cycleSoundTimbre() {
        val next = _state.value.soundTimbre.next()
        audioPlayer.setTimbre(next)
        _state.update { it.copy(soundTimbre = next) }
        scope.launch { preferencesStore.updateTimbre(next) }
    }

    fun previewTimbre(timbre: SoundTimbre, isFloorAccent: Boolean = false) {
        if (isFloorAccent) {
            audioPlayer.previewTimbre(timbre, isFloorAccent = true)
            if (prefs.hapticsEnabled) haptics.pulse(isFloorAccent = true)
            return
        }
        // 左右脚音色不同（音游电子鼓点/木鱼）时，单次试听自动连奏「左脚 → 右脚」两拍，一次听全！
        audioPlayer.setTimbre(timbre)
        audioPlayer.playBeat(isFloorAccent = false, isRightFoot = false)
        if (prefs.hapticsEnabled) haptics.pulse(isFloorAccent = false)
        if (timbre == SoundTimbre.ELECTRO_GROOVE || timbre == SoundTimbre.WOODBLOCK) {
            scope.launch {
                delay(280L)
                audioPlayer.playBeat(isFloorAccent = false, isRightFoot = true)
                if (prefs.hapticsEnabled) haptics.pulse(isFloorAccent = false)
            }
        }
    }

    fun playStretchChime() {
        audioPlayer.playStretchChime()
        if (prefs.hapticsEnabled) {
            haptics.pulse(isFloorAccent = false)
        }
    }

    fun speakCoach(message: String) {
        if (prefs.voiceCoachEnabled) {
            voiceCoach.speak(message)
        }
    }

    /** 供设置页「传感器与音效一键自测」调用 */
    fun testKneeGuardAlert() {
        audioPlayer.playCountdownBeep()
        if (prefs.hapticsEnabled) haptics.pulse(isFloorAccent = true)
        voiceCoach.speak("检测到正在步行下楼，为了保护膝盖，建议改乘电梯哦")
    }

    fun testAltitudeWind() {
        audioPlayer.playAltitudeWind()
    }

    fun testZombieAlarm() {
        audioPlayer.playZombieAlarm()
        if (prefs.hapticsEnabled) haptics.pulse(isFloorAccent = true)
        voiceCoach.speak("警告！身后楼梯间发现丧尸靠近，立即冲刺30秒甩开它！")
    }

    /** 共爬房间收到搭子「拍一拍加油」：触发轻微双震动 + 语音播报 + 顶部激励横幅 */
    fun handleBuddyPat(fromNickname: String, message: String) {
        if (prefs.hapticsEnabled) haptics.doublePatPulse()
        if (prefs.voiceCoachEnabled) voiceCoach.speak(message)
        showSmartBanner("👏 $message", _state.value.elapsedSeconds + 6)
    }

    fun toggleZone2Cruise(enabled: Boolean) {
        scope.launch { preferencesStore.updateSmartClosedLoop(zone2Cruise = enabled) }
        _state.update {
            it.copy(
                zone2CruiseActive = enabled,
                smartAlertBanner = if (enabled) "❤️ Zone 2 心率巡航已开启 (${prefs.zone2MinBpm}-${prefs.zone2MaxBpm} BPM)" else "已关闭心率自动巡航",
            )
        }
        bannerClearAtSec = _state.value.elapsedSeconds + 4
    }

    fun setTouchLocked(locked: Boolean) {
        _state.update { it.copy(touchLocked = locked) }
    }

    fun finishWorkout() {
        clock.stop()
        sensorFusion.stop()
        secondTickerJob?.cancel()
        secondTickerJob = null
        _state.update {
            it.copy(
                phase = WorkoutPhase.FINISHED,
                bufferRemainingSeconds = 0,
                autoBufferActive = false,
                touchLocked = false,
                upcomingShiftNotice = null,
                zombieChaseRemainingSeconds = 0,
            )
        }
    }

    fun resetToIdle() {
        clock.stop()
        sensorFusion.stop()
        secondTickerJob?.cancel()
        secondTickerJob = null
        _state.value = WorkoutSessionState(
            soundTimbre = prefs.soundTimbre,
            hapticsEnabled = prefs.hapticsEnabled,
            bufferTotalSeconds = prefs.defaultBufferSeconds,
            hasBarometer = sensorFusion.hasBarometer,
            liveHeartRateBpm = bleHeartRate.state.value.currentBpm,
            zone2CruiseActive = prefs.zone2CruiseEnabled,
            zone2MinBpm = prefs.zone2MinBpm,
            zone2MaxBpm = prefs.zone2MaxBpm,
        )
    }

    private fun handleBeatTick() {
        val snapshot = _state.value
        if (snapshot.phase != WorkoutPhase.RUNNING) return

        val nextSteps = snapshot.totalSteps + 1
        val stepsPerFloor = prefs.stepsPerFloor.coerceAtLeast(1)
        val isFloorAccent = (nextSteps % stepsPerFloor) == 0
        val isRightFoot = (nextSteps % 2) == 0
        val newFloors = nextSteps / stepsPerFloor
        val newElevation = nextSteps * prefs.stepHeightMeters
        // 随步模式下严格按每爬升 1 阶真实做功累加热量（静止/平地绝不虚增热量）
        val stepKcalIncrement = if (snapshot.pacingMode == PacingMode.STEP_DRIVEN) {
            (prefs.weightKg * 9.81 * prefs.stepHeightMeters) / (4184.0 * 0.24) + 0.04
        } else {
            0.0
        }

        audioPlayer.playBeat(isFloorAccent = isFloorAccent, isRightFoot = isRightFoot)
        if (prefs.hapticsEnabled) {
            haptics.pulse(isFloorAccent)
        }

        _state.update { current ->
            current.copy(
                totalSteps = nextSteps,
                completedFloors = newFloors,
                elevationMeters = newElevation,
                caloriesKcal = current.caloriesKcal + stepKcalIncrement,
                beatPulseCount = current.beatPulseCount + 1L,
                lastBeatWasFloorAccent = isFloorAccent,
            )
        }

        if (isFloorAccent && newFloors > 0 && newFloors % 10 == 0 && newFloors != lastAnnouncedFloorMilestone) {
            lastAnnouncedFloorMilestone = newFloors
            if (prefs.voiceCoachEnabled) {
                voiceCoach.speak("已完成 $newFloors 层，保持节奏")
            }
        }
    }

    private fun startSecondTicker() {
        secondTickerJob?.cancel()
        secondTickerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val s = _state.value
                val sensor = sensorFusion.snapshot.value

                when (s.phase) {
                    WorkoutPhase.RUNNING -> {
                        val nextElapsed = s.elapsedSeconds + 1

                        // 1. 传感器融合：全自动乘梯检测
                        if (prefs.autoElevatorEnabled && sensor.elevatorDetected) {
                            startElevatorBuffer(durationSeconds = prefs.defaultBufferSeconds, autoTriggered = true)
                            continue
                        }

                        // 2. 传感器融合：下楼护膝警报（45 秒冷却）
                        if (prefs.kneeGuardEnabled && sensor.stairDescentDetected && (nextElapsed - lastKneeAlertElapsedSec) >= 45) {
                            lastKneeAlertElapsedSec = nextElapsed
                            showSmartBanner("🦵 检测到步行下楼，为保护膝盖建议改乘电梯哦！", nextElapsed + 8)
                            if (prefs.voiceCoachEnabled) {
                                voiceCoach.speak("检测到正在步行下楼，为了保护膝盖，建议改乘电梯哦")
                            }
                        }

                        // 2.5 随步模式下实时给出拐弯平台/平地/下楼过滤提示，且停止爬楼后实时 SPM 回落为 0
                        if (s.pacingMode == PacingMode.STEP_DRIVEN && sensor.hasBarometer) {
                            when (sensor.motionState) {
                                ClimbMotionState.LANDING_TURN -> {
                                    showSmartBanner("↩️ 楼梯间拐弯平台（已自动过滤平地转弯步数）", nextElapsed + 2)
                                }
                                ClimbMotionState.FLAT_WALKING -> {
                                    showSmartBanner("🚶 平地行走中（已自动过滤，开始上楼即打拍）", nextElapsed + 2)
                                }
                                ClimbMotionState.DESCENDING -> {
                                    showSmartBanner("⬇️ 检测到步行下楼（已自动屏蔽计步）", nextElapsed + 2)
                                }
                                ClimbMotionState.IDLE -> {
                                    if (s.currentSpm > 0) {
                                        _state.update { it.copy(currentSpm = 0) }
                                    }
                                }
                                ClimbMotionState.CLIMBING_UP -> Unit
                            }
                        }

                        // 3. 传感器融合：真实步频校准与温柔降档保护（仅跟拍模式启用）
                        if (s.pacingMode == PacingMode.METRONOME &&
                            prefs.paceCalibrationEnabled &&
                            sensor.isWalking &&
                            sensor.actualSpm >= 22 &&
                            s.zombieChaseRemainingSeconds == 0
                        ) {
                            if (s.currentSpm - sensor.actualSpm >= 10) {
                                slowPaceStreakSec++
                                if (slowPaceStreakSec >= 10) {
                                    slowPaceStreakSec = 0
                                    if (s.currentLevel > LevelSpec.MIN_LEVEL) {
                                        stepDownLevel()
                                        showSmartBanner("⚡ 实测步频 ${sensor.actualSpm} SPM，已温柔降 1 档保护", nextElapsed + 6)
                                        if (prefs.voiceCoachEnabled) {
                                            voiceCoach.speak("检测到步频偏慢，已为您温柔降一档，保持呼吸")
                                        }
                                    }
                                }
                            } else {
                                slowPaceStreakSec = 0
                            }
                        } else {
                            slowPaceStreakSec = 0
                        }

                        // 4. 模拟心率生理响应 + Zone 2 ERG 自动巡航
                        if (bleHeartRate.state.value.simulatedMode) {
                            val targetSteadyHr = 102 + s.currentLevel * 4
                            val curHr = bleHeartRate.state.value.currentBpm ?: 125
                            val stepDelta = when {
                                targetSteadyHr > curHr -> 1
                                targetSteadyHr < curHr -> -1
                                else -> 0
                            }
                            bleHeartRate.updateSimulatedBpm(curHr + stepDelta)
                        }
                        val liveHr = bleHeartRate.state.value.currentBpm
                        if (s.pacingMode == PacingMode.METRONOME && prefs.zone2CruiseEnabled && liveHr != null && s.zombieChaseRemainingSeconds == 0) {
                            when {
                                liveHr < prefs.zone2MinBpm -> {
                                    hrLowStreakSec++
                                    hrHighStreakSec = 0
                                    if (hrLowStreakSec >= 20 && s.currentLevel < LevelSpec.MAX_LEVEL) {
                                        hrLowStreakSec = 0
                                        val nextLvl = s.currentLevel + 1
                                        changeLevel(nextLvl)
                                        showSmartBanner("❤️ 心率 $liveHr 偏低，Zone 2 巡航自动升至 Level $nextLvl", nextElapsed + 6)
                                        if (prefs.voiceCoachEnabled) {
                                            voiceCoach.speak("心率偏低，为您悄悄升至等级 $nextLvl")
                                        }
                                    }
                                }
                                liveHr > prefs.zone2MaxBpm + 4 -> {
                                    hrHighStreakSec++
                                    hrLowStreakSec = 0
                                    if (hrHighStreakSec >= 15 && s.currentLevel > LevelSpec.MIN_LEVEL) {
                                        hrHighStreakSec = 0
                                        val nextLvl = s.currentLevel - 1
                                        changeLevel(nextLvl)
                                        showSmartBanner("❤️ 心率 $liveHr 过高，Zone 2 巡航自动降 1 档", nextElapsed + 6)
                                        if (prefs.voiceCoachEnabled) {
                                            voiceCoach.speak("心率偏高，自动降一档保护有氧区间")
                                        }
                                    }
                                }
                                else -> {
                                    hrLowStreakSec = 0
                                    hrHighStreakSec = 0
                                }
                            }
                        }

                        // 5. 丧尸逃生 HIIT 剧情追逐（每 90 秒触发一次 30 秒冲刺）
                        var nextZombieRemaining = s.zombieChaseRemainingSeconds
                        if (s.isZombieMode) {
                            if (nextZombieRemaining > 0) {
                                nextZombieRemaining--
                                if (nextZombieRemaining == 0) {
                                    changeLevel(zombiePreChaseLevel)
                                    showSmartBanner("✅ 成功甩开丧尸！已恢复安全巡航配速", nextElapsed + 6)
                                    if (prefs.voiceCoachEnabled) {
                                        voiceCoach.speak("太棒了，已成功甩开丧尸，调整呼吸恢复节奏")
                                    }
                                }
                            } else if (nextElapsed > 0 && nextElapsed % 90 == 0) {
                                zombiePreChaseLevel = s.currentLevel
                                nextZombieRemaining = 30
                                val sprintLevel = (s.currentLevel + 5).coerceAtMost(16)
                                changeLevel(sprintLevel)
                                audioPlayer.playZombieAlarm()
                                showSmartBanner("🧟 警报！身后丧尸逼近！立即冲刺 30 秒！", nextElapsed + 30)
                                if (prefs.voiceCoachEnabled) {
                                    voiceCoach.speak("警告！身后楼梯间发现丧尸靠近，立即冲刺30秒甩开它！")
                                }
                            }
                        }

                        // 6. 拟真海拔声景（爬升超过 30m 后每增加 25m 轻拂一次高空风声）
                        if (prefs.altitudeSoundscapeEnabled && s.elevationMeters >= 30.0) {
                            val bucket = (s.elevationMeters / 25.0).toInt()
                            if (bucket > lastWindElevationBucket) {
                                lastWindElevationBucket = bucket
                                audioPlayer.playAltitudeWind()
                            }
                        }

                        // 7. 影子竞速（Ghost Mode）实时步差与语音刺激
                        var ghostDelta = s.ghostStepDelta
                        if (s.ghostModeEnabled && ghostStepsPerSec > 0.0) {
                            val ghostExpectedSteps = (ghostStepsPerSec * nextElapsed).toInt()
                            ghostDelta = s.totalSteps - ghostExpectedSteps
                            if (nextElapsed - lastGhostAnnounceSec >= 45) {
                                lastGhostAnnounceSec = nextElapsed
                                if (prefs.voiceCoachEnabled) {
                                    val msg = when {
                                        ghostDelta > 0 -> "你目前领先历史记录 $ghostDelta 级台阶，保持住！"
                                        ghostDelta < 0 -> "你落后历史记录 ${abs(ghostDelta)} 级台阶，加速追上去！"
                                        else -> "你与历史记录并驾齐驱，继续保持！"
                                    }
                                    voiceCoach.speak(msg)
                                }
                            }
                        }

                        // 8. 热量积分（跟拍按秒积分，随步模式已按每阶真实做功积分）+ 预设/自定义课程自动换档
                        val kcalPerSecond = if (s.pacingMode == PacingMode.METRONOME) {
                            val vo2 = 3.5 + 0.2 * s.currentSpm + 1.8 * s.currentSpm * prefs.stepHeightMeters
                            prefs.weightKg * (vo2 / 1000.0) * 5.0 / 60.0
                        } else {
                            0.0
                        }

                        val plan = s.plannedMinuteLevels
                        if (plan != null && nextElapsed >= plan.size * 60) {
                            _state.update { cur ->
                                cur.copy(
                                    elapsedSeconds = nextElapsed,
                                    caloriesKcal = cur.caloriesKcal + kcalPerSecond,
                                )
                            }
                            if (prefs.voiceCoachEnabled) {
                                voiceCoach.speak("太棒了，已完成${s.modeName}全部训练")
                            }
                            finishWorkout()
                            continue
                        }

                        val secInMin = nextElapsed % 60
                        val minuteIdx = nextElapsed / 60
                        var shiftNotice: String? = s.upcomingShiftNotice
                        var autoTargetLevel: Int? = null

                        if (plan != null && nextZombieRemaining == 0) {
                            val nextMinIdx = minuteIdx + 1
                            if (secInMin in 57..59 && nextMinIdx < plan.size) {
                                val nextPlanned = plan[nextMinIdx]
                                if (nextPlanned != s.currentLevel) {
                                    val countdown = 60 - secInMin
                                    shiftNotice = "${countdown} 秒后切换至 Level $nextPlanned"
                                    if (secInMin == 57) {
                                        audioPlayer.playCountdownBeep()
                                        if (prefs.voiceCoachEnabled) {
                                            val verb = if (nextPlanned > s.currentLevel) "加速" else "降速"
                                            voiceCoach.speak("3秒后${verb}至等级 $nextPlanned")
                                        }
                                    }
                                }
                            } else if (secInMin == 0 && minuteIdx < plan.size) {
                                shiftNotice = null
                                val scheduled = plan[minuteIdx]
                                if (scheduled != s.currentLevel) {
                                    autoTargetLevel = scheduled
                                }
                            } else {
                                shiftNotice = null
                            }
                        }

                        val effectiveLevel = autoTargetLevel ?: _state.value.currentLevel
                        val effectiveSpec = LevelSpec.of(effectiveLevel)
                        val updatedMinutes = if (minuteIdx >= s.minuteLevels.size) {
                            s.minuteLevels + effectiveLevel
                        } else if (autoTargetLevel != null) {
                            s.minuteLevels.toMutableList().apply { this[minuteIdx] = effectiveLevel }
                        } else {
                            s.minuteLevels
                        }

                        val activeBanner = if (bannerClearAtSec in 1..nextElapsed) null else _state.value.smartAlertBanner

                        _state.update { cur ->
                            cur.copy(
                                elapsedSeconds = nextElapsed,
                                currentLevel = effectiveSpec.level,
                                currentSpm = effectiveSpec.spm,
                                caloriesKcal = cur.caloriesKcal + kcalPerSecond,
                                minuteLevels = updatedMinutes,
                                upcomingShiftNotice = shiftNotice,
                                actualSpm = sensor.actualSpm,
                                zombieChaseRemainingSeconds = nextZombieRemaining,
                                ghostStepDelta = ghostDelta,
                                smartAlertBanner = activeBanner,
                            )
                        }
                        if (autoTargetLevel != null) {
                            clock.updateIntervalNanos(effectiveSpec.intervalNanos)
                        }
                    }

                    WorkoutPhase.ELEVATOR_BUFFER -> {
                        // 全自动乘梯缓冲中，一旦气压+步态检测到重新爬楼，立即无缝自动恢复！
                        if (s.autoBufferActive && sensor.climbingResumed) {
                            resumeWorkout(fromAutoSensor = true)
                            continue
                        }
                        val nextRemaining = s.bufferRemainingSeconds - 1
                        if (nextRemaining in 1..3) {
                            audioPlayer.playCountdownBeep()
                            if (prefs.hapticsEnabled) {
                                haptics.pulse(isFloorAccent = false)
                            }
                            if (nextRemaining == 3 && prefs.voiceCoachEnabled) {
                                voiceCoach.speak("准备恢复爬楼，3，2，1")
                            }
                        }
                        if (nextRemaining <= 0) {
                            resumeWorkout()
                        } else {
                            _state.update { cur -> cur.copy(bufferRemainingSeconds = nextRemaining) }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun showSmartBanner(text: String, clearAtElapsedSec: Int) {
        bannerClearAtSec = clearAtElapsedSec
        _state.update { it.copy(smartAlertBanner = text) }
    }
}
