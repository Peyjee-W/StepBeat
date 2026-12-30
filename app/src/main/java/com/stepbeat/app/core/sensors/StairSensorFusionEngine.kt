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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

enum class ClimbMotionState(val label: String) {
    IDLE("静止"),
    CLIMBING_UP("真实上楼中"),
    LANDING_TURN("楼梯间拐弯平台"),
    FLAT_WALKING("平地行走"),
    DESCENDING("步行下楼"),
}

data class SensorFusionSnapshot(
    val hasBarometer: Boolean = false,
    val hasGyroscope: Boolean = false,
    val pressureHpa: Float = 0f,
    val verticalSpeedMps: Float = 0f,     // >0 上升, <0 下降（Kalman 滤波输出）
    val turnAngleDeg: Float = 0f,         // 1.8 秒内绕竖直轴累计转弯角度（识别 90°/180° 拐弯）
    val isWalking: Boolean = false,
    val actualSpm: Int = 0,
    val motionState: ClimbMotionState = ClimbMotionState.IDLE,
    val elevatorDetected: Boolean = false,
    val stairDescentDetected: Boolean = false,
    val climbingResumed: Boolean = false,
)

/**
 * 工业级四传感器融合台阶计数引擎（V3.6.0）：
 *
 * 1. **重力轴垂直投影（Gravity-Projected Vertical Acceleration）+ 硬件步态传感器（TYPE_STEP_DETECTOR）**：
 *    将线性加速度点乘单位重力向量得到纯大地竖直方向加速度 a_vert，剥离甩手、晃动与横移干扰；
 *    配合低通滤波 + 施密特迟滞触发 + 430ms 不应期，彻底杜绝「上一阶计两步」。
 *
 * 2. **二维卡尔曼气压高度滤波器（1D Altitude-Velocity Kalman Filter）**：
 *    对气压计海拔做状态估计 [altitude, verticalVelocity]，有效滤除楼道穿堂风、开关门气压脉冲与量化抖动。
 *
 * 3. **陀螺仪竖直偏航角拐弯平台识别（Gyroscope Yaw Landing-Turn Filter）**：
 *    将陀螺仪角速度投影至大地竖直轴，积分 1.8s 滑动窗口转角：
 *    检测到 90°/180° 楼梯间拐弯（累计转角 >= 52° 或瞬时角速度 >= 1.05 rad/s）时，
 *    自动进入 `LANDING_TURN` 状态屏蔽拐弯平台上的 2~4 步平地步数，转弯结束重新爬升后无缝恢复！
 *
 * 4. **滞回状态机 + 起步首阶补偿（Hysteresis + Pending Step Flush）**：
 *    刚迈上第一两级台阶时气压尚未完全响应，先暂存最多 2 步待确认步；
 *    气压确认真实爬升瞬间立刻补齐首阶不漏计；若为平地走、下楼或拐弯平台则自动丢弃。
 */
class StairSensorFusionEngine(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val pressureSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)
    private val gravitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val linearAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val stepDetectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    val hasBarometer: Boolean = pressureSensor != null
    val hasGyroscope: Boolean = gyroSensor != null

    private val _snapshot = MutableStateFlow(
        SensorFusionSnapshot(hasBarometer = hasBarometer, hasGyroscope = hasGyroscope),
    )
    val snapshot: StateFlow<SensorFusionSnapshot> = _snapshot.asStateFlow()

    /** 仅在确认「真实向上爬台阶（且非拐弯平台）」时触发的实时迈步回调 */
    @Volatile
    var onRealStepDetected: ((liveSpm: Int) -> Unit)? = null

    private var activeClients = 0

    // 重力向量（用于垂直加速度投影 & 陀螺仪大地竖直偏航角投影）
    private var gx = 0f
    private var gy = 9.81f
    private var gz = 0f
    private var hasGravityFix = false

    // 二维卡尔曼气压高度滤波器状态 [altMeters, velMps]
    private var kfInitialized = false
    private var kfAlt = 0f
    private var kfVel = 0f
    private var kfP00 = 1f
    private var kfP01 = 0f
    private var kfP10 = 0f
    private var kfP11 = 1f
    private var lastBaroMs = 0L
    private var lastPressureHpa = 0f
    private val altitudeWindow = ArrayDeque<Pair<Long, Float>>()

    // 陀螺仪竖直偏航转弯检测（1.8 秒滑窗积分）
    private var lastGyroMs = 0L
    private val yawSamples = ArrayDeque<Pair<Long, Float>>() // (timestampMs, deltaRad)
    private var turnSuppressUntilMs = 0L
    private var currentTurnAngleDeg = 0f

    // 垂直加速度步峰检测 + 硬件 StepDetector 融合
    private val stepTimestampsMs = ArrayDeque<Long>()
    private var lastStepPeakMs = 0L
    private var lastHighImpactMs = 0L
    private var descentStartMs = 0L
    private var smoothedVertAccel = 0f
    private var stepTriggerArmed = true

    // 状态滞回与起步首阶补偿缓冲（最多暂存 2 步，避免每段楼梯前 1~2 阶因气压延迟漏计）
    private var isClimbingLatched = false
    private val pendingStartStepsMs = ArrayDeque<Long>()

    fun start() {
        activeClients++
        if (activeClients > 1) return

        altitudeWindow.clear()
        yawSamples.clear()
        stepTimestampsMs.clear()
        pendingStartStepsMs.clear()

        kfInitialized = false
        kfAlt = 0f
        kfVel = 0f
        kfP00 = 1f
        kfP01 = 0f
        kfP10 = 0f
        kfP11 = 1f
        lastBaroMs = 0L
        lastGyroMs = 0L
        turnSuppressUntilMs = 0L
        currentTurnAngleDeg = 0f
        lastStepPeakMs = 0L
        lastHighImpactMs = 0L
        descentStartMs = 0L
        smoothedVertAccel = 0f
        stepTriggerArmed = true
        isClimbingLatched = false
        hasGravityFix = false

        pressureSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        gravitySensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (linearAccelSensor != null) {
            sensorManager.registerListener(this, linearAccelSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        // 若无独立重力或线性加速度传感器，注册原始加速度计兜底
        if (gravitySensor == null || linearAccelSensor == null) {
            rawAccelSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        gyroSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        // 硬件步态传感器（若系统已授权 ACTIVITY_RECOGNITION 则生效，未授权静默忽略）
        runCatching {
            stepDetectorSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST) }
        }
    }

    fun stop() {
        if (activeClients <= 0) return
        activeClients--
        if (activeClients > 0) return
        sensorManager.unregisterListener(this)
        _snapshot.value = SensorFusionSnapshot(hasBarometer = hasBarometer, hasGyroscope = hasGyroscope)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (activeClients <= 0) return
        val nowMs = SystemClock.elapsedRealtime()

        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY -> {
                gx = event.values[0]
                gy = event.values[1]
                gz = event.values[2]
                hasGravityFix = true
            }

            Sensor.TYPE_PRESSURE -> {
                lastPressureHpa = event.values[0]
                val rawAlt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, lastPressureHpa)
                updateBaroKalman(rawAlt, nowMs)
                altitudeWindow.addLast(nowMs to kfAlt)
                while (altitudeWindow.isNotEmpty() && nowMs - altitudeWindow.first().first > BARO_WINDOW_MS) {
                    altitudeWindow.removeFirst()
                }
                val snap = evaluateFusion(nowMs)
                if (snap.motionState == ClimbMotionState.CLIMBING_UP && pendingStartStepsMs.isNotEmpty()) {
                    flushPendingStartSteps(nowMs)
                }
            }

            Sensor.TYPE_GYROSCOPE -> {
                if (lastGyroMs > 0L) {
                    val dt = ((nowMs - lastGyroMs) / 1000f).coerceIn(0.001f, 0.25f)
                    val (ux, uy, uz) = unitGravity()
                    // 投影到大地竖直轴的偏航角速度（不受手机横竖屏/揣兜姿态影响）
                    val yawRateRad = event.values[0] * ux + event.values[1] * uy + event.values[2] * uz
                    val deltaRad = yawRateRad * dt
                    yawSamples.addLast(nowMs to deltaRad)
                    while (yawSamples.isNotEmpty() && nowMs - yawSamples.first().first > TURN_WINDOW_MS) {
                        yawSamples.removeFirst()
                    }
                    var netRad = 0f
                    for (pair in yawSamples) netRad += pair.second
                    currentTurnAngleDeg = abs(netRad) * (180f / PI.toFloat())

                    // 检测到楼梯间 90°/180° 拐弯（累计转角 >= 52° 或急转弯角速度 >= 1.10 rad/s）
                    if (currentTurnAngleDeg >= TURN_ANGLE_THRESHOLD_DEG || abs(yawRateRad) >= TURN_RATE_THRESHOLD_RAD) {
                        turnSuppressUntilMs = nowMs + TURN_COOLDOWN_MS
                        pendingStartStepsMs.clear()
                    }
                }
                lastGyroMs = nowMs
            }

            Sensor.TYPE_STEP_DETECTOR -> {
                // 硬件传感器中枢检测到真实一步，统一进入融合防抖与爬升门控
                onCandidateStepImpulse(nowMs, isHighImpact = false)
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val (ux, uy, uz) = unitGravity()
                val vertAccel = event.values[0] * ux + event.values[1] * uy + event.values[2] * uz
                val totalMag = sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2],
                )
                processVerticalAccel(nowMs, vertAccel, totalMag)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (!hasGravityFix) {
                    gx = gx * 0.90f + event.values[0] * 0.10f
                    gy = gy * 0.90f + event.values[1] * 0.10f
                    gz = gz * 0.90f + event.values[2] * 0.10f
                }
                if (linearAccelSensor == null) {
                    val linX = event.values[0] - gx
                    val linY = event.values[1] - gy
                    val linZ = event.values[2] - gz
                    val (ux, uy, uz) = unitGravity()
                    val vertAccel = linX * ux + linY * uy + linZ * uz
                    val totalMag = sqrt(linX * linX + linY * linY + linZ * linZ)
                    processVerticalAccel(nowMs, vertAccel, totalMag)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun unitGravity(): Triple<Float, Float, Float> {
        val norm = sqrt(gx * gx + gy * gy + gz * gz)
        return if (norm > 1.0f) {
            Triple(gx / norm, gy / norm, gz / norm)
        } else {
            Triple(0f, 1f, 0f)
        }
    }

    /** 二维卡尔曼滤波：[altitude, verticalVelocity]，平滑气压噪声同时保留敏捷爬升响应 */
    private fun updateBaroKalman(measuredAlt: Float, nowMs: Long) {
        if (!kfInitialized) {
            kfInitialized = true
            kfAlt = measuredAlt
            kfVel = 0f
            lastBaroMs = nowMs
            return
        }
        val dt = ((nowMs - lastBaroMs) / 1000f).coerceIn(0.02f, 1.5f)
        lastBaroMs = nowMs

        // 1. Predict
        val predAlt = kfAlt + kfVel * dt
        val predVel = kfVel
        val qAlt = 0.008f * dt
        val qVel = 0.035f * dt
        val p00 = kfP00 + dt * (kfP10 + kfP01) + dt * dt * kfP11 + qAlt
        val p01 = kfP01 + dt * kfP11
        val p10 = kfP10 + dt * kfP11
        val p11 = kfP11 + qVel

        // 2. Update (barometer measurement noise variance R)
        val rMeas = 0.14f
        val innovation = measuredAlt - predAlt
        val s = p00 + rMeas
        val k0 = p00 / s
        val k1 = p10 / s

        kfAlt = predAlt + k0 * innovation
        kfVel = predVel + k1 * innovation
        kfP00 = (1f - k0) * p00
        kfP01 = (1f - k0) * p01
        kfP10 = p10 - k1 * p00
        kfP11 = p11 - k1 * p01
    }

    private fun processVerticalAccel(nowMs: Long, rawVertAccel: Float, totalDynamicMag: Float) {
        // 低通平滑大地竖直加速度（保留踩阶推起主波，滤除落脚二次高频抖动）
        smoothedVertAccel = smoothedVertAccel * 0.68f + abs(rawVertAccel) * 0.32f

        if (smoothedVertAccel < VERT_REARM_THRESHOLD) {
            stepTriggerArmed = true
        }

        if (stepTriggerArmed &&
            smoothedVertAccel >= VERT_PEAK_THRESHOLD &&
            nowMs - lastStepPeakMs >= MIN_STEP_INTERVAL_MS
        ) {
            stepTriggerArmed = false
            onCandidateStepImpulse(nowMs, isHighImpact = totalDynamicMag >= 4.2f)
        }
    }

    private fun onCandidateStepImpulse(nowMs: Long, isHighImpact: Boolean) {
        if (nowMs - lastStepPeakMs < MIN_STEP_INTERVAL_MS) return
        lastStepPeakMs = nowMs
        stepTimestampsMs.addLast(nowMs)
        if (isHighImpact) {
            lastHighImpactMs = nowMs
        }
        while (stepTimestampsMs.isNotEmpty() && nowMs - stepTimestampsMs.first() > 10_000L) {
            stepTimestampsMs.removeFirst()
        }

        val snap = evaluateFusion(nowMs)

        // 1. 楼梯间拐弯平台或下楼：严格屏蔽计步并清空待确认缓冲
        if (snap.motionState == ClimbMotionState.LANDING_TURN || snap.motionState == ClimbMotionState.DESCENDING) {
            pendingStartStepsMs.clear()
            return
        }

        // 2. 确认正在上楼（或无气压计兜底）：立即触发 1 拍 1 步
        if (!hasBarometer || snap.motionState == ClimbMotionState.CLIMBING_UP) {
            flushPendingStartSteps(nowMs)
            emitVerifiedStep()
            return
        }

        // 3. 平地/刚起步（气压尚有 1~1.5s 延迟）：暂存最多 2 步待确认，若 2.2s 内确认上楼则自动补齐不漏首阶
        pendingStartStepsMs.addLast(nowMs)
        while (pendingStartStepsMs.size > MAX_PENDING_START_STEPS) {
            pendingStartStepsMs.removeFirst()
        }
        while (pendingStartStepsMs.isNotEmpty() && nowMs - pendingStartStepsMs.first() > PENDING_STEP_TTL_MS) {
            pendingStartStepsMs.removeFirst()
        }
    }

    private fun flushPendingStartSteps(nowMs: Long) {
        while (pendingStartStepsMs.isNotEmpty()) {
            val ts = pendingStartStepsMs.removeFirst()
            if (nowMs - ts <= PENDING_STEP_TTL_MS) {
                emitVerifiedStep()
            }
        }
    }

    private fun emitVerifiedStep() {
        val instantSpm = if (stepTimestampsMs.size >= 2) {
            val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(0.8)
            (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(24, 150)
        } else {
            60
        }
        onRealStepDetected?.invoke(instantSpm)
    }

    private fun evaluateFusion(nowMs: Long): SensorFusionSnapshot {
        val altitudeDelta = if (altitudeWindow.size >= 2) {
            altitudeWindow.last().second - altitudeWindow.first().second
        } else {
            0f
        }
        val verticalSpeed = kfVel

        val isWalking = (nowMs - lastStepPeakMs) <= 2200L && stepTimestampsMs.size >= 2
        val isTurning = hasGyroscope && nowMs <= turnSuppressUntilMs

        val actualSpm = if (stepTimestampsMs.size >= 3) {
            val spanSec = ((stepTimestampsMs.last() - stepTimestampsMs.first()) / 1000.0).coerceAtLeast(1.0)
            (((stepTimestampsMs.size - 1) / spanSec) * 60.0).toInt().coerceIn(0, 175)
        } else {
            0
        }

        // 上楼滞回锁存（Hysteresis）：进入门槛 0.08 m/s 或净升 0.16m，退出门槛 0.02 m/s 或拐弯/下楼
        if (!hasBarometer) {
            isClimbingLatched = isWalking
        } else if (!isWalking || isTurning || verticalSpeed <= -0.06f || altitudeDelta <= -0.15f) {
            isClimbingLatched = false
        } else if (verticalSpeed >= 0.08f || altitudeDelta >= 0.16f) {
            isClimbingLatched = true
        } else if (verticalSpeed < 0.02f && altitudeDelta < 0.08f) {
            isClimbingLatched = false
        }

        val motionState = when {
            !isWalking -> ClimbMotionState.IDLE
            isTurning -> ClimbMotionState.LANDING_TURN
            hasBarometer && (verticalSpeed <= -0.06f || altitudeDelta <= -0.15f) -> ClimbMotionState.DESCENDING
            isClimbingLatched -> ClimbMotionState.CLIMBING_UP
            else -> ClimbMotionState.FLAT_WALKING
        }

        // 1. 全自动乘梯判定：未迈步 + 气压急速升高（快速下降 <= -1.15 m/s）
        val elevatorDetected = hasBarometer && !isWalking && verticalSpeed <= -1.15f

        // 2. 出电梯恢复攀登判定：恢复迈步 + 气压下降（垂直上升 >= +0.14 m/s）
        val climbingResumed = isWalking && !isTurning && (!hasBarometer || verticalSpeed >= 0.14f)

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
            hasGyroscope = hasGyroscope,
            pressureHpa = lastPressureHpa,
            verticalSpeedMps = verticalSpeed,
            turnAngleDeg = currentTurnAngleDeg,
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
        private const val BARO_WINDOW_MS = 3200L
        private const val TURN_WINDOW_MS = 1800L
        private const val TURN_ANGLE_THRESHOLD_DEG = 52f
        private const val TURN_RATE_THRESHOLD_RAD = 1.10f
        private const val TURN_COOLDOWN_MS = 1250L

        private const val VERT_PEAK_THRESHOLD = 1.75f
        private const val VERT_REARM_THRESHOLD = 0.85f
        private const val MIN_STEP_INTERVAL_MS = 430L

        private const val MAX_PENDING_START_STEPS = 2
        private const val PENDING_STEP_TTL_MS = 2200L
    }
}
