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

data class SensorFusionSnapshot(
    val hasBarometer: Boolean = false,
    val pressureHpa: Float = 0f,
    val verticalSpeedMps: Float = 0f,     // >0 上升, <0 下降
    val isWalking: Boolean = false,
    val actualSpm: Int = 0,
    val elevatorDetected: Boolean = false,
    val stairDescentDetected: Boolean = false,
    val climbingResumed: Boolean = false,
)

/**
 * 气压计 (TYPE_PRESSURE) + 加速度计融合感知引擎：
 * 1. 全自动乘梯检测：步态静止 + 气压在 2s 内急速升高（垂直速度 <= -1.15 m/s）
 * 2. 乘梯结束自动恢复：步态恢复 + 气压开始下降（垂直速度 >= +0.16 m/s）
 * 3. 下楼护膝警报：高频冲击步态 + 气压持续升高（垂直速度 -0.90..-0.14 m/s 持续 >= 3.5s）
 * 4. 真实步频监测：滑动 10s 窗口计算实际迈步 SPM，用于防摸鱼与温柔降档保护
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

    /** 实时迈步回调（用于「随步打拍」模式：人每爬一个台阶立即触发一次节拍发声与计步） */
    @Volatile
    var onRealStepDetected: ((liveSpm: Int) -> Unit)? = null

    private var activeClients = 0

    // 气压平滑海拔窗口 (timestampMs, altitudeMeters)
    private val altitudeWindow = ArrayDeque<Pair<Long, Float>>()
    private var smoothedAltitude: Float? = null
    private var lastPressureHpa: Float = 0f

    // 步态峰值与冲击监测
    private val stepTimestampsMs = ArrayDeque<Long>()
    private var lastStepPeakMs = 0L
    private var lastHighImpactMs = 0L
    private var descentStartMs = 0L
    private var gravityEstimate = 9.81f
    private var prevAccelMag = 0f

    fun start() {
        activeClients++
        if (activeClients > 1) return
        altitudeWindow.clear()
        stepTimestampsMs.clear()
        smoothedAltitude = null
        lastStepPeakMs = 0L
        lastHighImpactMs = 0L
        descentStartMs = 0L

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
                val alt = smoothedAltitude?.let { it * 0.82f + rawAlt * 0.18f } ?: rawAlt
                smoothedAltitude = alt

                altitudeWindow.addLast(nowMs to alt)
                while (altitudeWindow.isNotEmpty() && nowMs - altitudeWindow.first().first > 2400L) {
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

                // 简易自适应步峰检测（最小步间隔 260ms，最大支持 ~230 SPM）
                if (prevAccelMag < 1.9f && dynamicMag >= 1.9f && nowMs - lastStepPeakMs >= 260L) {
                    lastStepPeakMs = nowMs
                    stepTimestampsMs.addLast(nowMs)
                    if (dynamicMag >= 4.2f) {
                        lastHighImpactMs = nowMs
                    }
                    val instantSpm = if (stepTimestampsMs.size >= 2) {
                        val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(0.6)
                        (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(24, 180)
                    } else {
                        60
                    }
                    onRealStepDetected?.invoke(instantSpm)
                }
                prevAccelMag = dynamicMag

                while (stepTimestampsMs.isNotEmpty() && nowMs - stepTimestampsMs.first() > 10_000L) {
                    stepTimestampsMs.removeFirst()
                }
                evaluateFusion(nowMs)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun evaluateFusion(nowMs: Long) {
        val verticalSpeed = if (altitudeWindow.size >= 2) {
            val first = altitudeWindow.first()
            val last = altitudeWindow.last()
            val dtSec = ((last.first - first.first) / 1000f).coerceAtLeast(0.5f)
            (last.second - first.second) / dtSec
        } else {
            0f
        }

        val isWalking = (nowMs - lastStepPeakMs) <= 2200L && stepTimestampsMs.size >= 2
        val actualSpm = if (stepTimestampsMs.size >= 3) {
            val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
            (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(0, 200)
        } else {
            0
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

        _snapshot.value = SensorFusionSnapshot(
            hasBarometer = hasBarometer,
            pressureHpa = lastPressureHpa,
            verticalSpeedMps = verticalSpeed,
            isWalking = isWalking,
            actualSpm = actualSpm,
            elevatorDetected = elevatorDetected,
            stairDescentDetected = stairDescentDetected,
            climbingResumed = climbingResumed,
        )
    }
}
