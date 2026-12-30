package com.stepbeat.app.ui.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stepbeat.app.ui.theme.StepBeatPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ExpressiveSprings {
    val BouncyFloat = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = Spring.StiffnessMediumLow,
    )
    val QuickFloat = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium,
    )
}

/**
 * 遵循系统无障碍「减弱动态效果」(ANIMATOR_DURATION_SCALE == 0) 与省电模式兜底
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale <= 0.01f
        }.getOrDefault(false)
    }
}

/**
 * 果冻挤压弹簧按压反馈（可打断物理弹簧）
 */
fun Modifier.squishyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = ExpressiveSprings.BouncyFloat,
        label = "squishy_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * 随强度档位（Level 1 → 20）平滑过渡的色温计算：
 * 热身长春花蓝 (#9EB1F6) → 燃脂香芋紫 (#DFB5F5) → 冲刺暖杏橘 (#F2A359)
 */
fun levelTemperatureColor(level: Int): Color {
    val t = ((level - 1) / 19f).coerceIn(0f, 1f)
    return if (t < 0.5f) {
        lerp(StepBeatPalette.Periwinkle, StepBeatPalette.Lavender, t * 2f)
    } else {
        lerp(StepBeatPalette.Lavender, StepBeatPalette.ApricotOrange, (t - 0.5f) * 2f)
    }
}

/**
 * 流动正弦波浪进度条（Material 3 Expressive 风格）：
 * 波浪持续向前流动，支持绑定 SPM 动态调整流速，兼容全版本 Android 与无障碍降级。
 */
@Composable
fun WavyProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = StepBeatPalette.InkBlack,
    trackColor: Color = Color.White.copy(alpha = 0.72f),
    strokeWidth: Dp = 6.dp,
    waveAmplitude: Dp = 3.dp,
    waveLength: Dp = 24.dp,
    speedMultiplier: Float = 1f,
) {
    val reducedMotion = rememberReducedMotion()
    val clampedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.03f, 1f),
        animationSpec = ExpressiveSprings.QuickFloat,
        label = "wavy_progress",
    )
    val phase = if (reducedMotion) {
        0f
    } else {
        val duration = (1500f / speedMultiplier.coerceIn(0.5f, 3.0f)).toInt().coerceIn(450, 2600)
        val transition = rememberInfiniteTransition(label = "wavy_phase")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_rad",
        )
        p
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(strokeWidth + waveAmplitude * 2 + 4.dp),
    ) {
        val w = size.width
        val cy = size.height / 2f
        val sw = strokeWidth.toPx()
        val amp = if (reducedMotion) 0f else waveAmplitude.toPx()
        val wl = waveLength.toPx().coerceAtLeast(12f)
        val activeEndX = (w * clampedProgress).coerceIn(sw, w)

        // 未完成直线柔底轨
        drawLine(
            color = trackColor,
            start = Offset(sw / 2f, cy),
            end = Offset(w - sw / 2f, cy),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )

        // 已完成流动正弦波浪路径
        val path = Path()
        val stepPx = 3f
        var x = sw / 2f
        var first = true
        while (x <= activeEndX) {
            val y = cy + amp * sin((x / wl) * 2f * PI.toFloat() - phase)
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            x += stepPx
        }
        drawPath(
            path = path,
            color = activeColor,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * 机械滚轮式动态整数（升档向上弹跳翻滚，降档向下弹跳翻滚）
 */
@Composable
fun KineticRollingIntText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = "",
) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) {
        Text(text = "$value$suffix", style = style, color = color, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val increasing = targetState >= initialState
            val enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            ) { h -> if (increasing) h / 2 else -h / 2 } + fadeIn(tween(150))
            val exit = slideOutVertically(
                animationSpec = tween(160, easing = FastOutSlowInEasing),
            ) { h -> if (increasing) -h / 2 else h / 2 } + fadeOut(tween(130))
            ContentTransform(enter, exit)
        },
        modifier = modifier,
        label = "kinetic_rolling_int",
    ) { target ->
        Text(text = "$target$suffix", style = style, color = color, maxLines = 1)
    }
}

/**
 * 轻空间微视差（3D-Aware UI）：仅前台监听加速度/重力倾斜，输出平滑阻尼 2-4dp 位移，省电无感
 */
@Composable
fun rememberGyroParallaxOffset(maxOffsetPx: Float = 10f): Offset {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    var targetX by remember { mutableStateOf(0f) }
    var targetY by remember { mutableStateOf(0f) }

    DisposableEffect(context, reducedMotion) {
        if (reducedMotion) {
            onDispose {}
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val nx = (-event.values[0] / 6f).coerceIn(-1f, 1f)
                    val ny = ((event.values[1] - 4.5f) / 6f).coerceIn(-1f, 1f)
                    targetX = nx * maxOffsetPx
                    targetY = ny * maxOffsetPx
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            if (sm != null && sensor != null) {
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                if (sm != null) sm.unregisterListener(listener)
            }
        }
    }

    val sx by animateFloatAsState(targetX, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow), label = "px")
    val sy by animateFloatAsState(targetY, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow), label = "py")
    return if (reducedMotion) Offset.Zero else Offset(sx, sy)
}

/**
 * 整层里程碑 / 新纪录 PB 迸发的极简马卡龙线条星星粒子
 */
@Composable
fun MilestoneStarBurst(
    triggerKey: Int,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey) {
        if (triggerKey > 0 && !reducedMotion) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            )
        }
    }

    if (progress.value >= 0.99f || reducedMotion) return

    val particleColors = remember {
        listOf(
            StepBeatPalette.ApricotOrange,
            StepBeatPalette.Lavender,
            StepBeatPalette.Periwinkle,
            Color.White,
            StepBeatPalette.InkBlack,
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val alpha = (1f - p).coerceIn(0f, 1f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f

        val count = 10
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * 2f * PI.toFloat() + 0.25f
            val dist = maxR * (0.28f + 0.72f * p) * if (i % 2 == 0) 1f else 0.76f
            val px = cx + cos(angle) * dist
            val py = cy + sin(angle) * dist
            val starR = (10f + (i % 3) * 4f) * (1f - 0.35f * p)
            val color = particleColors[i % particleColors.size].copy(alpha = alpha)

            // 极简 4 角星线条
            drawLine(color, Offset(px - starR, py), Offset(px + starR, py), 3.2f, StrokeCap.Round)
            drawLine(color, Offset(px, py - starR), Offset(px, py + starR), 3.2f, StrokeCap.Round)
        }
    }
}

/**
 * 打卡成功丝滑路径描边对钩（弹跳缩放 + 路径绘制动画）
 */
@Composable
fun AnimatedCheckmarkCanvas(
    modifier: Modifier = Modifier,
    strokeColor: Color = StepBeatPalette.PureWhite,
) {
    val reducedMotion = rememberReducedMotion()
    val drawProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val popScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            popScale.animateTo(1f, ExpressiveSprings.BouncyFloat)
            drawProgress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val fullPath = Path().apply {
                moveTo(w * 0.24f, h * 0.52f)
                lineTo(w * 0.43f, h * 0.70f)
                lineTo(w * 0.77f, h * 0.34f)
            }
            val pm = PathMeasure()
            pm.setPath(fullPath, false)
            val partial = Path()
            pm.getSegment(0f, pm.length * drawProgress.value, partial, true)
            drawPath(
                path = partial,
                color = strokeColor,
                style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * 实体收藏卡级 45° 柔白烫金扫光（PB 战报卡专属，克制高光，自动遵循无障碍减弱动态效果）
 */
@Composable
fun ShimmerGlintOverlay(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return
    val transition = rememberInfiniteTransition(label = "pb_shimmer_glint")
    val progress by transition.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "glint_pos",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        if (progress < -0.2f || progress > 1.3f) return@Canvas
        val w = size.width
        val h = size.height
        val cx = w * progress
        val bandW = w * 0.22f
        val glintPath = Path().apply {
            moveTo(cx - bandW, h)
            lineTo(cx, h)
            lineTo(cx + h * 0.45f, 0f)
            lineTo(cx + h * 0.45f - bandW, 0f)
            close()
        }
        drawPath(
            path = glintPath,
            color = Color.White.copy(alpha = 0.24f),
        )
    }
}
