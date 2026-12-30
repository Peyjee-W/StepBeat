package com.stepbeat.app.core.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

enum class ClimbMotionState {
    IDLE,
    CLIMBING_UP,
    FLAT_WALKING,
    DESCENDING,
}

data class SensorFusionSnapshot(
    val hasBarometer: Boolean = false,
    val pressureHpa: Float = 0f,
    val verticalSpeedMps: Float = 0f,     // >0 上升, <0 下降
    val isWalking: Boolean = false,
    val actualSpm: Int = 0,
    val motionState: ClimbMotionState = ClimbMotionState.IDLE,
    val elevatorDetected: Boolean = false,
    val stairDescentDetected: Boolean = false,
    val climbingResumed: Boolean = false,
)

/**
 * 气压计 (TYPE_PRESSURE) + 加速度计融合感知引擎（V3.5.1 精准爬楼过滤版）：
 * 1. 低通滤波 + 施密特触发迟滞 + 460ms 不应期：彻底解决「上一个台阶计两步」的双峰误触发；
 * 2. 气压海拔爬升门控：有气压计的设备仅在「确认向上爬升（verticalSpeed >= +0.07 m/s 或 3.5s 净升 >= +0.16m）」
 *    时触发随步打拍，彻底屏蔽「平地走路」与「步行下楼」误计步；
 * 3. 全自动乘梯缓冲、下楼护膝警报与真实步频监测。
 */
class StairSensorFusionEngine(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)
    private val accelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasBarometer: Boolean = pressureSensor != null

    private val _snapshot = MutableStateFlow(SensorFusionSnapshot(hasBarometer = hasBarometer))
    val snapshot: StateFlow<SensorFusionSnapshot> = _snapshot.asStateFlow()

    /** 仅在确认「真实向上爬台阶」时触发的实时迈步回调 */
    @Volatile
    var onRealStepDetected: ((liveSpm: Int) -> Unit)? = null

    private var activeClients = 0

    // 气压平滑海拔窗口 (timestampMs, altitudeMeters) —— 3.5 秒窗口兼顾灵敏度与抗抖动
    private val altitudeWindow = ArrayDeque<Pair<Long, Float>>()
    private var smoothedAltitude: Float? = null
    private var lastPressureHpa: Float = 0f

    // 步态施密特触发器状态（防 1 阶计 2 步）
    private val stepTimestampsMs = ArrayDeque<Long>()
    private var lastStepPeakMs = 0L
    private var lastHighImpactMs = 0L
    private var descentStartMs = 0L
    private var gravityEstimate = 9.81f
    private var smoothedDynamicMag = 0f
    private var stepTriggerArmed = true

    fun start() {
        activeClients++
        if (activeClients > 1) return
        altitudeWindow.clear()
        stepTimestampsMs.clear()
        smoothedAltitude = null
        lastStepPeakMs = 0L
        lastHighImpactMs = 0L
        descentStartMs = 0L
        smoothedDynamicMag = 0f
        stepTriggerArmed = true

        pressureSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        accelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        if (activeClients <= 0) return
        activeClients--
        if (activeClients > 0) return
        sensorManager.unregisterListener(this)
        _snapshot.value = SensorFusionSnapshot(hasBarometer = hasBarometer)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (activeClients <= 0) return
        val nowMs = SystemClock.elapsedRealtime()

        when (event.sensor.type) {
            Sensor.TYPE_PRESSURE -> {
                val pressureHpa = event.values[0]
                lastPressureHpa = pressureHpa
                val rawAlt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, pressureHpa)
                val alt = smoothedAltitude?.let { it * 0.80f + rawAlt * 0.20f } ?: rawAlt
                smoothedAltitude = alt

                altitudeWindow.addLast(nowMs to alt)
                while (altitudeWindow.isNotEmpty() && nowMs - altitudeWindow.first().first > 3500L) {
                    altitudeWindow.removeFirst()
                }
                evaluateFusion(nowMs)
            }

            Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_ACCELEROMETER -> {
                val rawMag = sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2],
                )
                val dynamicMag = if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    gravityEstimate = gravityEstimate * 0.92f + rawMag * 0.08f
                    abs(rawMag - gravityEstimate)
                } else {
                    rawMag
                }

                // 低通滤波平滑，滤除蹬地+落脚双峰高频抖动
                smoothedDynamicMag = smoothedDynamicMag * 0.70f + dynamicMag * 0.30f

                // 施密特触发迟滞：先回落到 1.15 以下重新上膛，再上穿 2.15 且距上次 >= 460ms 才计 1 步
                if (smoothedDynamicMag < STEP_REARM_THRESHOLD) {
                    stepTriggerArmed = true
                }

                var detectedValidUpwardStep = false
                if (stepTriggerArmed &&
                    smoothedDynamicMag >= STEP_PEAK_THRESHOLD &&
                    nowMs - lastStepPeakMs >= MIN_STEP_INTERVAL_MS
                ) {
                    stepTriggerArmed = false
                    lastStepPeakMs = nowMs
                    stepTimestampsMs.addLast(nowMs)
                    if (dynamicMag >= 4.2f) {
                        lastHighImpactMs = nowMs
                    }
                    detectedValidUpwardStep = true
                }

                while (stepTimestampsMs.isNotEmpty() && nowMs - stepTimestampsMs.first() > 10_000L) {
                    stepTimestampsMs.removeFirst()
                }

                val snap = evaluateFusion(nowMs)

                // 气压海拔爬升门控：有气压计时，只有「确认正在上楼」才打拍记步，彻底屏蔽下楼和平地走路！
                if (detectedValidUpwardStep) {
                    val allowClimbBeat = if (hasBarometer) {
                        snap.motionState == ClimbMotionState.CLIMBING_UP
                    } else {
                        true
                    }
                    if (allowClimbBeat) {
                        val instantSpm = if (stepTimestampsMs.size >= 2) {
                            val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(0.8)
                            (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(24, 155)
                        } else {
                            60
                        }
                        onRealStepDetected?.invoke(instantSpm)
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun evaluateFusion(nowMs: Long): SensorFusionSnapshot {
        val (verticalSpeed, altitudeDelta) = if (altitudeWindow.size >= 2) {
            val first = altitudeWindow.first()
            val last = altitudeWindow.last()
            val dtSec = ((last.first - first.first) / 1000f).coerceAtLeast(0.6f)
            val delta = last.second - first.second
            (delta / dtSec) to delta
        } else {
            0f to 0f
        }

        val isWalking = (nowMs - lastStepPeakMs) <= 2200L && stepTimestampsMs.size >= 2
        val actualSpm = if (stepTimestampsMs.size >= 3) {
            val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
            (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(0, 180)
        } else {
            0
        }

        // 三态运动识别：上楼 / 下楼 / 平地走 / 静止
        val motionState = when {
            !isWalking -> ClimbMotionState.IDLE
            !hasBarometer -> ClimbMotionState.CLIMBING_UP
            verticalSpeed <= -0.07f || altitudeDelta <= -0.16f -> ClimbMotionState.DESCENDING
            verticalSpeed >= 0.07f || altitudeDelta >= 0.16f -> ClimbMotionState.CLIMBING_UP
            else -> ClimbMotionState.FLAT_WALKING
        }

        // 1. 全自动乘梯判定：未迈步 + 气压急速升高（快速下降 <= -1.15 m/s）
        val elevatorDetected = hasBarometer && !isWalking && verticalSpeed <= -1.15f

        // 2. 出电梯恢复攀登判定：恢复迈步 + 气压下降（垂直上升 >= +0.16 m/s）
        val climbingResumed = isWalking && (!hasBarometer || verticalSpeed >= 0.16f)

        // 3. 步行下楼护膝警报：正在迈步（含冲击）+ 持续下降 (-0.95 .. -0.14 m/s) 超过 3.5 秒
        val descendingByFoot = hasBarometer && isWalking && verticalSpeed in -0.95f..-0.14f
        if (descendingByFoot) {
            if (descentStartMs == 0L) descentStartMs = nowMs
        } else {
            descentStartMs = 0L
        }
        val highImpactRecent = (nowMs - lastHighImpactMs) <= 4000L
        val stairDescentDetected = descendingByFoot && highImpactRecent && (nowMs - descentStartMs) >= 3500L

        val snap = SensorFusionSnapshot(
            hasBarometer = hasBarometer,
            pressureHpa = lastPressureHpa,
            verticalSpeedMps = verticalSpeed,
            isWalking = isWalking,
            actualSpm = actualSpm,
            motionState = motionState,
            elevatorDetected = elevatorDetected,
            stairDescentDetected = stairDescentDetected,
            climbingResumed = climbingResumed,
        )
        _snapshot.value = snap
        return snap
    }

    companion object {
        private const val STEP_PEAK_THRESHOLD = 2.15f
        private const val STEP_REARM_THRESHOLD = 1.15f
        private const val MIN_STEP_INTERVAL_MS = 460L
    }
}
