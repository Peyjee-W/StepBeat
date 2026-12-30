package com.stepbeat.app.ui.illustrations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.stepbeat.app.ui.motion.rememberReducedMotion
import com.stepbeat.app.ui.theme.StepBeatPalette

private val Ink = StepBeatPalette.InkBlack

/**
 * 图 1 左上角：戴运动帽的极简手绘爬楼人头像
 */
@Composable
fun RunnerAvatarIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 浅蓝底圆
        drawCircle(color = Color(0xFFB7C6FA), radius = w * 0.49f)
        // 肩膀 T 恤
        drawOval(
            color = Color(0xFFF5B7A5),
            topLeft = Offset(w * 0.16f, h * 0.72f),
            size = Size(w * 0.68f, h * 0.42f),
        )
        drawOval(
            color = Ink,
            topLeft = Offset(w * 0.16f, h * 0.72f),
            size = Size(w * 0.68f, h * 0.42f),
            style = stroke,
        )
        // 脸部
        drawCircle(color = Color(0xFFFFE0C8), radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.52f))
        drawCircle(color = Ink, radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.52f), style = stroke)
        // 鸭舌帽
        val capPath = Path().apply {
            moveTo(w * 0.28f, h * 0.42f)
            quadraticTo(w * 0.50f, h * 0.18f, w * 0.72f, h * 0.42f)
            close()
        }
        drawPath(capPath, color = Color.White)
        drawPath(capPath, color = Ink, style = stroke)
        // 帽檐
        drawLine(
            color = Ink,
            start = Offset(w * 0.24f, h * 0.42f),
            end = Offset(w * 0.80f, h * 0.40f),
            strokeWidth = w * 0.048f,
            cap = StrokeCap.Round,
        )
        // 眼睛与微笑
        drawCircle(color = Ink, radius = w * 0.025f, center = Offset(w * 0.43f, h * 0.52f))
        drawCircle(color = Ink, radius = w * 0.025f, center = Offset(w * 0.57f, h * 0.52f))
        val smile = Path().apply {
            moveTo(w * 0.44f, h * 0.60f)
            quadraticTo(w * 0.50f, h * 0.65f, w * 0.56f, h * 0.60f)
        }
        drawPath(smile, color = Ink, style = stroke)
    }
}

/**
 * 图 1 Hero 卡片右侧：踩阶梯奔跑的极简黑白线条小人 + 声波 + 音符 + 星光（60fps 轻盈待机踩步与悬浮动画）
 */
@Composable
fun HeroClimbingRunnerIllustration(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val bob: Float
    val noteFloat: Float
    val sparkleScale: Float
    if (reducedMotion) {
        bob = 0f
        noteFloat = 0f
        sparkleScale = 1f
    } else {
        val transition = rememberInfiniteTransition(label = "hero_runner_idle")
        val b by transition.animateFloat(
            initialValue = -3.5f,
            targetValue = 3.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 760, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "runner_bob",
        )
        val n by transition.animateFloat(
            initialValue = -5f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "note_float",
        )
        val s by transition.animateFloat(
            initialValue = 0.80f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 980, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sparkle_scale",
        )
        bob = b
        noteFloat = n
        sparkleScale = s
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (w * 0.018f).coerceIn(2.5f, 5f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 4 级悬浮 3D 白色台阶块
        val stepCoords = listOf(
            Offset(w * 0.10f, h * 0.80f),
            Offset(w * 0.30f, h * 0.68f),
            Offset(w * 0.52f, h * 0.56f),
            Offset(w * 0.72f, h * 0.44f),
        )
        stepCoords.forEach { origin ->
            drawFloatingStep(origin, Size(w * 0.24f, h * 0.10f), stroke)
        }

        // 小人主体（轻盈上下踩步律动）
        withTransform({ translate(top = bob) }) {
            val backLeg = Path().apply {
                moveTo(w * 0.42f, h * 0.49f)
                lineTo(w * 0.30f, h * 0.64f)
                lineTo(w * 0.22f, h * 0.76f)
            }
            val frontLeg = Path().apply {
                moveTo(w * 0.48f, h * 0.49f)
                lineTo(w * 0.60f, h * 0.48f)
                lineTo(w * 0.62f, h * 0.62f)
            }
            drawPath(backLeg, color = Ink, style = Stroke(width = lineW * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(backLeg, color = Color.White, style = Stroke(width = lineW * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(frontLeg, color = Ink, style = Stroke(width = lineW * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(frontLeg, color = Color.White, style = Stroke(width = lineW * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))

            // 黑色运动短裤
            val shorts = Path().apply {
                moveTo(w * 0.37f, h * 0.44f)
                lineTo(w * 0.52f, h * 0.44f)
                lineTo(w * 0.55f, h * 0.54f)
                lineTo(w * 0.35f, h * 0.54f)
                close()
            }
            drawPath(shorts, color = Ink)

            // 白色上衣躯干
            val torso = Path().apply {
                moveTo(w * 0.41f, h * 0.26f)
                lineTo(w * 0.55f, h * 0.26f)
                lineTo(w * 0.52f, h * 0.45f)
                lineTo(w * 0.37f, h * 0.45f)
                close()
            }
            drawPath(torso, color = Color.White)
            drawPath(torso, color = Ink, style = stroke)

            // 摆动手臂
            val backArm = Path().apply {
                moveTo(w * 0.41f, h * 0.30f)
                lineTo(w * 0.28f, h * 0.37f)
                lineTo(w * 0.23f, h * 0.44f)
            }
            val frontArm = Path().apply {
                moveTo(w * 0.54f, h * 0.30f)
                lineTo(w * 0.65f, h * 0.32f)
                lineTo(w * 0.70f, h * 0.20f)
            }
            drawPath(backArm, color = Ink, style = stroke)
            drawPath(frontArm, color = Ink, style = stroke)

            // 头部 + 发型
            drawCircle(color = Color.White, radius = w * 0.068f, center = Offset(w * 0.49f, h * 0.17f))
            drawCircle(color = Ink, radius = w * 0.068f, center = Offset(w * 0.49f, h * 0.17f), style = stroke)
            drawCircle(color = Ink, radius = w * 0.045f, center = Offset(w * 0.46f, h * 0.12f))
        }

        // 声波条（左侧 + 右侧）
        drawMiniSoundwave(Offset(w * 0.04f, h * 0.52f), w * 0.18f, h * 0.12f, lineW)
        drawMiniSoundwave(Offset(w * 0.74f, h * 0.31f), w * 0.20f, h * 0.14f, lineW)

        // 四角星光闪烁与漂浮音符
        drawSparkle(Offset(w * 0.72f, h * 0.10f), w * 0.045f * sparkleScale, stroke)
        drawSparkle(Offset(w * 0.10f, h * 0.70f), w * 0.032f * (2f - sparkleScale), stroke)
        drawMusicNote(Offset(w * 0.20f, h * 0.17f + noteFloat), w * 0.065f, lineW)
        drawMusicNote(Offset(w * 0.84f, h * 0.18f - noteFloat * 0.8f), w * 0.055f, lineW)
    }
}

/**
 * 图 1 香芋紫卡：燃脂波浪（阶梯 + 强度波浪线 + 火焰）
 */
@Composable
fun FatBurnWaveIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (w * 0.022f).coerceIn(2.5f, 4.5f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 立体阶梯折线
        val stairs = Path().apply {
            moveTo(w * 0.16f, h * 0.82f)
            lineTo(w * 0.16f, h * 0.68f)
            lineTo(w * 0.30f, h * 0.68f)
            lineTo(w * 0.30f, h * 0.54f)
            lineTo(w * 0.44f, h * 0.54f)
            lineTo(w * 0.44f, h * 0.40f)
            lineTo(w * 0.58f, h * 0.40f)
            lineTo(w * 0.58f, h * 0.26f)
            lineTo(w * 0.74f, h * 0.26f)
            lineTo(w * 0.74f, h * 0.40f)
            lineTo(w * 0.32f, h * 0.90f)
            close()
        }
        drawPath(stairs, color = Ink, style = stroke)

        // 顶部波浪线
        val wave = Path().apply {
            moveTo(w * 0.12f, h * 0.52f)
            quadraticTo(w * 0.18f, h * 0.30f, w * 0.25f, h * 0.42f)
            quadraticTo(w * 0.32f, h * 0.54f, w * 0.38f, h * 0.28f)
            quadraticTo(w * 0.45f, h * 0.12f, w * 0.52f, h * 0.26f)
        }
        drawPath(wave, color = Ink, style = stroke)

        // 右下极简火焰
        val flame = Path().apply {
            moveTo(w * 0.78f, h * 0.88f)
            cubicTo(w * 0.64f, h * 0.86f, w * 0.64f, h * 0.64f, w * 0.77f, h * 0.48f)
            cubicTo(w * 0.80f, h * 0.58f, w * 0.86f, h * 0.58f, w * 0.86f, h * 0.66f)
            cubicTo(w * 0.92f, h * 0.76f, w * 0.88f, h * 0.88f, w * 0.78f, h * 0.88f)
            close()
        }
        drawPath(flame, color = Ink, style = stroke)
    }
}

/**
 * 图 1 暖杏橘卡：东方明珠塔 + 螺旋阶梯 + 云朵
 */
@Composable
fun OrientalPearlTowerIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.58f
        val lineW = (w * 0.022f).coerceIn(2.4f, 4.2f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 塔尖天线
        drawLine(Ink, Offset(cx, h * 0.06f), Offset(cx, h * 0.24f), strokeWidth = lineW, cap = StrokeCap.Round)
        // 上球体
        drawCircle(Color(0xFFFFD6A8), radius = w * 0.065f, center = Offset(cx, h * 0.30f))
        drawCircle(Ink, radius = w * 0.065f, center = Offset(cx, h * 0.30f), style = stroke)
        // 中段塔柱
        drawRect(
            color = Color.White.copy(alpha = 0.7f),
            topLeft = Offset(cx - w * 0.032f, h * 0.365f),
            size = Size(w * 0.064f, h * 0.26f),
        )
        drawRect(
            color = Ink,
            topLeft = Offset(cx - w * 0.032f, h * 0.365f),
            size = Size(w * 0.064f, h * 0.26f),
            style = stroke,
        )
        // 下大球体
        drawCircle(Color(0xFFFFD6A8), radius = w * 0.095f, center = Offset(cx, h * 0.69f))
        drawCircle(Ink, radius = w * 0.095f, center = Offset(cx, h * 0.69f), style = stroke)
        // 三脚底座
        drawLine(Ink, Offset(cx - w * 0.05f, h * 0.77f), Offset(cx - w * 0.14f, h * 0.92f), lineW, StrokeCap.Round)
        drawLine(Ink, Offset(cx, h * 0.785f), Offset(cx, h * 0.92f), lineW, StrokeCap.Round)
        drawLine(Ink, Offset(cx + w * 0.05f, h * 0.77f), Offset(cx + w * 0.14f, h * 0.92f), lineW, StrokeCap.Round)
        drawLine(Ink, Offset(cx - w * 0.17f, h * 0.92f), Offset(cx + w * 0.17f, h * 0.92f), lineW, StrokeCap.Round)

        // 左侧环绕阶梯弧线
        val spiral = Path().apply {
            moveTo(cx - w * 0.04f, h * 0.44f)
            quadraticTo(cx - w * 0.32f, h * 0.54f, cx - w * 0.24f, h * 0.68f)
            quadraticTo(cx - w * 0.18f, h * 0.76f, cx - w * 0.08f, h * 0.76f)
        }
        drawPath(spiral, color = Ink, style = stroke)

        // 左右极简云朵
        drawCloud(Offset(w * 0.22f, h * 0.38f), w * 0.20f, stroke)
        drawCloud(Offset(w * 0.80f, h * 0.46f), w * 0.16f, stroke)
    }
}

/**
 * 图 2 脉冲卡左侧装饰：阶梯折线 + 四角星光
 */
@Composable
fun DashboardStairsDecor(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = 4.2f
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val stairs = Path().apply {
            moveTo(0f, h * 0.26f)
            lineTo(w * 0.25f, h * 0.26f)
            lineTo(w * 0.25f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.62f)
            lineTo(w * 0.75f, h * 0.62f)
            lineTo(w * 0.75f, h * 0.80f)
            lineTo(w * 0.96f, h * 0.80f)
            lineTo(w * 0.96f, h * 0.92f)
        }
        drawPath(stairs, color = Ink, style = stroke)
        drawSparkle(Offset(w * 0.62f, h * 0.22f), w * 0.12f, stroke)
        drawSparkle(Offset(w * 0.86f, h * 0.42f), w * 0.065f, stroke)
    }
}

/**
 * 图 2 脉冲卡右侧装饰：独立 5 柱步频律动声波 + 音符（每拍触发错峰跳动）
 */
@Composable
fun DashboardSoundwaveDecor(
    beatPulseCount: Long = 0L,
    isRunning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val beatAnim = remember { Animatable(0f) }

    LaunchedEffect(beatPulseCount) {
        if (beatPulseCount > 0L && isRunning && !reducedMotion) {
            beatAnim.snapTo(1f)
            beatAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = 4.5f
        val barCount = 5
        val baseFracs = listOf(0.28f, 0.56f, 0.88f, 0.62f, 0.34f)
        val startX = w * 0.12f
        val gap = (w * 0.76f) / (barCount - 1)
        val cy = h * 0.50f
        val maxHalfH = h * 0.24f

        for (i in 0 until barCount) {
            val phaseBoost = if (isRunning && !reducedMotion) {
                val wave = 0.5f + 0.5f * sin((beatPulseCount + i * 1.3f).toDouble()).toFloat()
                beatAnim.value * 0.45f * wave
            } else {
                0f
            }
            val frac = (baseFracs[i] + phaseBoost).coerceIn(0.2f, 1.15f)
            val x = startX + i * gap
            drawLine(
                color = Ink,
                start = Offset(x, cy - maxHalfH * frac),
                end = Offset(x, cy + maxHalfH * frac),
                strokeWidth = lineW,
                cap = StrokeCap.Round,
            )
        }
        drawMusicNote(Offset(w * 0.56f, h * 0.20f - beatAnim.value * 5f), w * 0.22f, lineW)
        drawMusicNote(Offset(w * 0.42f, h * 0.80f + beatAnim.value * 4f), w * 0.16f, lineW)
    }
}

/** 图 2 数据小卡极简线条图标：阶梯上升 */
@Composable
fun StairsUpLineIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.82f)
            lineTo(w * 0.38f, h * 0.82f)
            lineTo(w * 0.38f, h * 0.60f)
            lineTo(w * 0.62f, h * 0.60f)
            lineTo(w * 0.62f, h * 0.38f)
            lineTo(w * 0.86f, h * 0.38f)
        }
        drawPath(path, Ink, style = stroke)
        drawLine(Ink, Offset(w * 0.18f, h * 0.48f), Offset(w * 0.46f, h * 0.20f), w * 0.075f, StrokeCap.Round)
        drawLine(Ink, Offset(w * 0.30f, h * 0.20f), Offset(w * 0.46f, h * 0.20f), w * 0.075f, StrokeCap.Round)
        drawLine(Ink, Offset(w * 0.46f, h * 0.20f), Offset(w * 0.46f, h * 0.36f), w * 0.075f, StrokeCap.Round)
    }
}

/** 图 2 数据小卡极简线条图标：双脚印 */
@Composable
fun FootprintsLineIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawOval(Ink, Offset(w * 0.16f, h * 0.16f), Size(w * 0.26f, h * 0.42f), style = stroke)
        drawOval(Ink, Offset(w * 0.20f, h * 0.63f), Size(w * 0.18f, h * 0.16f), style = stroke)
        drawOval(Ink, Offset(w * 0.56f, h * 0.26f), Size(w * 0.26f, h * 0.42f), style = stroke)
        drawOval(Ink, Offset(w * 0.60f, h * 0.73f), Size(w * 0.18f, h * 0.16f), style = stroke)
    }
}

/** 图 2 数据小卡极简线条图标：山峰高度 */
@Composable
fun MountainLineIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val mountain = Path().apply {
            moveTo(w * 0.10f, h * 0.80f)
            lineTo(w * 0.38f, h * 0.34f)
            lineTo(w * 0.54f, h * 0.56f)
            lineTo(w * 0.68f, h * 0.26f)
            lineTo(w * 0.90f, h * 0.80f)
            close()
        }
        drawPath(mountain, Ink, style = stroke)
    }
}

/** 图 2 数据小卡极简线条图标：火焰热量 */
@Composable
fun FlameLineIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val outer = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.22f, h * 0.86f, w * 0.18f, h * 0.54f, w * 0.48f, h * 0.16f)
            cubicTo(w * 0.54f, h * 0.32f, w * 0.68f, h * 0.34f, w * 0.70f, h * 0.46f)
            cubicTo(w * 0.82f, h * 0.62f, w * 0.76f, h * 0.88f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(outer, Ink, style = stroke)
    }
}

// =========================================================================
// Internal Canvas Drawing Primitives
// =========================================================================

private fun DrawScope.drawFloatingStep(origin: Offset, stepSize: Size, stroke: Stroke) {
    drawRoundRect(
        color = Color.White,
        topLeft = origin,
        size = stepSize,
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawRoundRect(
        color = Ink,
        topLeft = origin,
        size = stepSize,
        cornerRadius = CornerRadius(6f, 6f),
        style = stroke,
    )
}

private fun DrawScope.drawMiniSoundwave(origin: Offset, width: Float, maxHeight: Float, strokeWidth: Float) {
    val heights = floatArrayOf(0.28f, 0.55f, 0.36f, 0.92f, 0.62f, 1.0f, 0.48f, 0.72f, 0.30f)
    val gap = width / heights.size
    heights.forEachIndexed { idx, ratio ->
        val x = origin.x + idx * gap
        val halfH = (maxHeight * ratio) / 2f
        drawLine(
            color = Ink,
            start = Offset(x, origin.y - halfH),
            end = Offset(x, origin.y + halfH),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, stroke: Stroke) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = Color.White)
    drawPath(path, color = Ink, style = stroke)
}

private fun DrawScope.drawMusicNote(center: Offset, scale: Float, strokeWidth: Float) {
    drawCircle(color = Ink, radius = scale * 0.28f, center = Offset(center.x - scale * 0.22f, center.y + scale * 0.35f))
    drawLine(
        color = Ink,
        start = Offset(center.x, center.y + scale * 0.30f),
        end = Offset(center.x, center.y - scale * 0.55f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Ink,
        start = Offset(center.x, center.y - scale * 0.55f),
        end = Offset(center.x + scale * 0.48f, center.y - scale * 0.35f),
        strokeWidth = strokeWidth * 1.2f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawCloud(center: Offset, width: Float, stroke: Stroke) {
    val h = width * 0.45f
    val path = Path().apply {
        moveTo(center.x - width * 0.45f, center.y + h * 0.3f)
        quadraticTo(center.x - width * 0.50f, center.y - h * 0.25f, center.x - width * 0.15f, center.y - h * 0.2f)
        quadraticTo(center.x, center.y - h * 0.6f, center.x + width * 0.22f, center.y - h * 0.18f)
        quadraticTo(center.x + width * 0.52f, center.y - h * 0.15f, center.x + width * 0.45f, center.y + h * 0.3f)
        close()
    }
    drawPath(path, color = Color.White.copy(alpha = 0.75f))
    drawPath(path, color = Ink, style = stroke)
}
