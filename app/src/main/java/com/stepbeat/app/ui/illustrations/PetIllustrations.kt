package com.stepbeat.app.ui.illustrations

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.stepbeat.app.domain.model.PetAccessory
import com.stepbeat.app.domain.model.PetMood
import com.stepbeat.app.domain.model.PetSpecies
import com.stepbeat.app.domain.model.TerrariumAltitudeLayer
import com.stepbeat.app.ui.motion.ExpressiveSprings
import com.stepbeat.app.ui.motion.rememberReducedMotion
import com.stepbeat.app.ui.theme.StepBeatPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 活体线条小宠画布（Duolingo 人格化微循环）：
 * - 自然随机眨眼（2.8–4.8 秒随机间隔）+ 肚皮呼吸微起伏 + 生态箱飘云/闪烁星空/流动极光；
 * - 摸头互动（Tap-to-Pet）：轻点小狗/小猫立即眯成 ^ ^ 笑眼、弹性蹦跳、头顶冒出手绘爱心并轻脆震动。
 */
@Composable
fun PetTerrariumCanvas(
    species: PetSpecies,
    mood: PetMood,
    altitudeLayer: TerrariumAltitudeLayer,
    equipped: Set<PetAccessory>,
    showBackground: Boolean = true,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var isBlinking by remember { mutableStateOf(false) }
    var isHappySquint by remember { mutableStateOf(false) }
    val hopOffset = remember { Animatable(0f) }
    val heartProgress = remember { Animatable(1f) }

    // 自然随机眨眼循环
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2600L, 4600L))
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    // 呼吸微起伏 + 生态箱背景缓慢飘动
    val breathBob: Float
    val skyDrift: Float
    if (reducedMotion) {
        breathBob = 0f
        skyDrift = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "pet_life")
        val b by infinite.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (mood == PetMood.MISSING_YOU) 2400 else 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pet_breath",
        )
        val d by infinite.animateFloat(
            initialValue = -12f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(5200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sky_drift",
        )
        breathBob = b
        skyDrift = d
    }

    val tapModifier = if (interactive) {
        val interaction = remember { MutableInteractionSource() }
        modifier.clickable(interactionSource = interaction, indication = null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                isHappySquint = true
                launch {
                    hopOffset.snapTo(0f)
                    hopOffset.animateTo(-14f, tween(130, easing = FastOutSlowInEasing))
                    hopOffset.animateTo(0f, ExpressiveSprings.BouncyFloat)
                }
                launch {
                    heartProgress.snapTo(0f)
                    heartProgress.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
                }
                delay(720L)
                isHappySquint = false
            }
        }
    } else {
        modifier
    }

    Canvas(modifier = tapModifier) {
        val w = size.width
        val h = size.height
        val ink = StepBeatPalette.InkBlack
        val blush = Color(0xFFFFB7A8)
        val lineW = (size.minDimension * 0.026f).coerceIn(2.6f, 5.5f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 1. 垂直海拔背景层（含飘云/闪烁星空/流动极光）
        if (showBackground) {
            when (altitudeLayer) {
                TerrariumAltitudeLayer.ROOFTOP -> {
                    drawRect(color = Color(0xFFE9F0FE))
                    drawRect(Color.White.copy(alpha = 0.7f), Offset(w * 0.06f, h * 0.58f), Size(w * 0.16f, h * 0.26f))
                    drawRect(Color.White.copy(alpha = 0.7f), Offset(w * 0.78f, h * 0.52f), Size(w * 0.16f, h * 0.32f))
                    drawLine(ink.copy(alpha = 0.18f), Offset(0f, h * 0.84f), Offset(w, h * 0.84f), 2.5f)
                }
                TerrariumAltitudeLayer.CLOUDS -> {
                    drawRect(color = Color(0xFFDCE4FD))
                    drawCircle(Color.White.copy(alpha = 0.78f), radius = w * 0.13f, center = Offset(w * 0.16f + skyDrift, h * 0.28f))
                    drawCircle(Color.White.copy(alpha = 0.78f), radius = w * 0.11f, center = Offset(w * 0.27f + skyDrift, h * 0.30f))
                    drawCircle(Color.White.copy(alpha = 0.78f), radius = w * 0.14f, center = Offset(w * 0.84f - skyDrift * 0.8f, h * 0.24f))
                }
                TerrariumAltitudeLayer.STARRY -> {
                    drawRect(brush = Brush.verticalGradient(listOf(Color(0xFFC4B5FD), Color(0xFFE9D5FF))))
                    val twinkle = (0.55f + 0.45f * (skyDrift / 12f)).coerceIn(0.35f, 1f)
                    listOf(
                        Offset(w * 0.16f, h * 0.20f),
                        Offset(w * 0.84f, h * 0.18f),
                        Offset(w * 0.76f, h * 0.38f),
                        Offset(w * 0.22f, h * 0.42f),
                    ).forEachIndexed { idx, pt ->
                        val a = if (idx % 2 == 0) twinkle else (1.35f - twinkle).coerceIn(0.35f, 1f)
                        drawCircle(Color.White.copy(alpha = a), radius = 5f, center = pt)
                    }
                }
                TerrariumAltitudeLayer.AURORA -> {
                    drawRect(brush = Brush.linearGradient(listOf(Color(0xFFA7F3D0), Color(0xFF9EB1F6), Color(0xFFDFB5F5))))
                    val ribbon = Path().apply {
                        moveTo(0f, h * 0.26f + skyDrift * 0.4f)
                        quadraticTo(w * 0.35f, h * 0.10f - skyDrift * 0.5f, w * 0.65f, h * 0.28f + skyDrift * 0.4f)
                        quadraticTo(w * 0.85f, h * 0.38f, w, h * 0.18f - skyDrift * 0.3f)
                    }
                    drawPath(ribbon, Color.White.copy(alpha = 0.55f), style = Stroke(width = 16f, cap = StrokeCap.Round))
                }
            }
        }

        val cx = w * 0.50f
        val unit = size.minDimension * 0.22f
        val headY = h * 0.44f + breathBob + hopOffset.value
        val bodyY = h * 0.72f + breathBob * 0.5f + hopOffset.value

        // 摸头冒出的手绘小爱心
        if (heartProgress.value < 0.98f) {
            val hp = heartProgress.value
            val hy = headY - unit * (1.25f + hp * 0.85f)
            val hs = unit * 0.26f * (1f - 0.25f * hp)
            val hAlpha = (1f - hp).coerceIn(0f, 1f)
            val heartPath = Path().apply {
                moveTo(cx, hy + hs * 0.6f)
                cubicTo(cx - hs * 1.2f, hy - hs * 0.2f, cx - hs * 0.6f, hy - hs * 1.1f, cx, hy - hs * 0.35f)
                cubicTo(cx + hs * 0.6f, hy - hs * 1.1f, cx + hs * 1.2f, hy - hs * 0.2f, cx, hy + hs * 0.6f)
                close()
            }
            drawPath(heartPath, Color(0xFFFF7EA5).copy(alpha = hAlpha))
            drawPath(heartPath, ink.copy(alpha = hAlpha), style = Stroke(width = lineW * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // 地面柔和投影
        drawOval(
            color = ink.copy(alpha = 0.08f),
            topLeft = Offset(cx - unit * 0.95f, bodyY + unit * 0.54f),
            size = Size(unit * 1.9f, unit * 0.26f),
        )

        // 2. 摇摆小尾巴
        val tail = Path().apply {
            moveTo(cx + unit * 0.62f, bodyY + unit * 0.18f)
            if (species == PetSpecies.DOG) {
                quadraticTo(cx + unit * 1.18f, bodyY - unit * 0.05f, cx + unit * 1.02f, bodyY - unit * 0.40f)
            } else {
                cubicTo(
                    cx + unit * 1.25f,
                    bodyY + unit * 0.10f,
                    cx + unit * 1.28f,
                    bodyY - unit * 0.45f,
                    cx + unit * 0.96f,
                    bodyY - unit * 0.55f,
                )
            }
        }
        drawPath(tail, ink, style = Stroke(width = lineW * 1.25f, cap = StrokeCap.Round))

        // 3. 配饰：超人披风（绘制在身体后方）
        if (PetAccessory.CAPE in equipped) {
            val cape = Path().apply {
                moveTo(cx - unit * 0.62f, bodyY - unit * 0.35f)
                lineTo(cx + unit * 0.62f, bodyY - unit * 0.35f)
                lineTo(cx + unit * 1.38f, bodyY + unit * 0.68f)
                quadraticTo(cx, bodyY + unit * 0.80f, cx - unit * 1.38f, bodyY + unit * 0.68f)
                close()
            }
            drawPath(cape, StepBeatPalette.ApricotOrange)
            drawPath(cape, ink, style = stroke)
        }

        // 4. 软萌圆润小身体（梨形轮廓）
        val bodyPath = Path().apply {
            moveTo(cx - unit * 0.56f, bodyY - unit * 0.38f)
            quadraticTo(cx - unit * 0.84f, bodyY + unit * 0.20f, cx - unit * 0.56f, bodyY + unit * 0.60f)
            quadraticTo(cx, bodyY + unit * 0.72f, cx + unit * 0.56f, bodyY + unit * 0.60f)
            quadraticTo(cx + unit * 0.84f, bodyY + unit * 0.20f, cx + unit * 0.56f, bodyY - unit * 0.38f)
            close()
        }
        drawPath(bodyPath, Color.White)
        drawPath(bodyPath, ink, style = stroke)

        // 肚皮浅色绒毛椭圆
        drawOval(
            color = Color(0xFFF6F7FA),
            topLeft = Offset(cx - unit * 0.34f, bodyY - unit * 0.08f),
            size = Size(unit * 0.68f, unit * 0.54f),
        )

        // 小短腿肉垫
        drawOval(Color.White, Offset(cx - unit * 0.52f, bodyY + unit * 0.42f), Size(unit * 0.34f, unit * 0.24f))
        drawOval(ink, Offset(cx - unit * 0.52f, bodyY + unit * 0.42f), Size(unit * 0.34f, unit * 0.24f), style = stroke)
        drawOval(Color.White, Offset(cx + unit * 0.18f, bodyY + unit * 0.42f), Size(unit * 0.34f, unit * 0.24f))
        drawOval(ink, Offset(cx + unit * 0.18f, bodyY + unit * 0.42f), Size(unit * 0.34f, unit * 0.24f), style = stroke)

        // 双爪姿态
        when (mood) {
            PetMood.CELEBRATING -> {
                val leftPaw = Path().apply {
                    moveTo(cx - unit * 0.58f, bodyY - unit * 0.08f)
                    quadraticTo(cx - unit * 1.15f, bodyY - unit * 0.36f, cx - unit * 0.96f, bodyY - unit * 0.72f)
                }
                val rightPaw = Path().apply {
                    moveTo(cx + unit * 0.58f, bodyY - unit * 0.08f)
                    quadraticTo(cx + unit * 1.15f, bodyY - unit * 0.36f, cx + unit * 0.96f, bodyY - unit * 0.72f)
                }
                drawPath(leftPaw, ink, style = Stroke(width = lineW * 1.25f, cap = StrokeCap.Round))
                drawPath(rightPaw, ink, style = Stroke(width = lineW * 1.25f, cap = StrokeCap.Round))
            }
            PetMood.STRETCHING -> {
                val leftPaw = Path().apply {
                    moveTo(cx - unit * 0.58f, bodyY - unit * 0.02f)
                    quadraticTo(cx - unit * 1.10f, bodyY - unit * 0.12f, cx - unit * 1.18f, bodyY - unit * 0.32f)
                }
                val rightPaw = Path().apply {
                    moveTo(cx + unit * 0.58f, bodyY - unit * 0.02f)
                    quadraticTo(cx + unit * 1.05f, bodyY + unit * 0.12f, cx + unit * 0.95f, bodyY + unit * 0.28f)
                }
                drawPath(leftPaw, ink, style = Stroke(width = lineW * 1.25f, cap = StrokeCap.Round))
                drawPath(rightPaw, ink, style = Stroke(width = lineW * 1.25f, cap = StrokeCap.Round))
            }
            PetMood.MISSING_YOU -> {
                drawOval(Color.White, Offset(cx - unit * 0.44f, bodyY + unit * 0.05f), Size(unit * 0.30f, unit * 0.22f))
                drawOval(ink, Offset(cx - unit * 0.44f, bodyY + unit * 0.05f), Size(unit * 0.30f, unit * 0.22f), style = stroke)
                drawOval(Color.White, Offset(cx + unit * 0.14f, bodyY + unit * 0.05f), Size(unit * 0.30f, unit * 0.22f))
                drawOval(ink, Offset(cx + unit * 0.14f, bodyY + unit * 0.05f), Size(unit * 0.30f, unit * 0.22f), style = stroke)
            }
        }

        // 5. 耳朵（绘制在头部两侧）
        if (species == PetSpecies.DOG) {
            // 软萌垂耳（带微弧度）
            val leftEar = Path().apply {
                moveTo(cx - unit * 0.78f, headY - unit * 0.42f)
                cubicTo(
                    cx - unit * 1.38f,
                    headY - unit * 0.28f,
                    cx - unit * 1.42f,
                    headY + unit * 0.48f,
                    cx - unit * 0.96f,
                    headY + unit * 0.50f,
                )
                quadraticTo(cx - unit * 0.78f, headY + unit * 0.36f, cx - unit * 0.76f, headY - unit * 0.05f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(cx + unit * 0.78f, headY - unit * 0.42f)
                cubicTo(
                    cx + unit * 1.38f,
                    headY - unit * 0.28f,
                    cx + unit * 1.42f,
                    headY + unit * 0.48f,
                    cx + unit * 0.96f,
                    headY + unit * 0.50f,
                )
                quadraticTo(cx + unit * 0.78f, headY + unit * 0.36f, cx + unit * 0.76f, headY - unit * 0.05f)
                close()
            }
            drawPath(leftEar, Color(0xFFF6EFE7))
            drawPath(leftEar, ink, style = stroke)
            drawPath(rightEar, Color(0xFFF6EFE7))
            drawPath(rightEar, ink, style = stroke)
        } else {
            // 灵动猫耳 + 粉色内耳
            val leftEar = Path().apply {
                moveTo(cx - unit * 0.86f, headY - unit * 0.28f)
                quadraticTo(cx - unit * 0.94f, headY - unit * 1.08f, cx - unit * 0.52f, headY - unit * 1.15f)
                quadraticTo(cx - unit * 0.24f, headY - unit * 0.92f, cx - unit * 0.22f, headY - unit * 0.72f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(cx + unit * 0.86f, headY - unit * 0.28f)
                quadraticTo(cx + unit * 0.94f, headY - unit * 1.08f, cx + unit * 0.52f, headY - unit * 1.15f)
                quadraticTo(cx + unit * 0.24f, headY - unit * 0.92f, cx + unit * 0.22f, headY - unit * 0.72f)
                close()
            }
            drawPath(leftEar, Color.White)
            drawPath(leftEar, ink, style = stroke)
            drawPath(rightEar, Color.White)
            drawPath(rightEar, ink, style = stroke)
            drawCircle(blush.copy(alpha = 0.6f), radius = unit * 0.14f, center = Offset(cx - unit * 0.58f, headY - unit * 0.72f))
            drawCircle(blush.copy(alpha = 0.6f), radius = unit * 0.14f, center = Offset(cx + unit * 0.58f, headY - unit * 0.72f))
        }

        // 6. 圆润微扁可爱脸蛋（椭圆比正圆更萌）
        val headRect = Size(unit * 1.88f, unit * 1.62f)
        val headTopLeft = Offset(cx - headRect.width / 2f, headY - headRect.height / 2f)
        drawOval(Color.White, headTopLeft, headRect)
        drawOval(ink, headTopLeft, headRect, style = stroke)

        // 腮红
        drawOval(blush.copy(alpha = 0.55f), Offset(cx - unit * 0.72f, headY + unit * 0.12f), Size(unit * 0.28f, unit * 0.16f))
        drawOval(blush.copy(alpha = 0.55f), Offset(cx + unit * 0.44f, headY + unit * 0.12f), Size(unit * 0.28f, unit * 0.16f))

        // 小猫胡须 / 小狗萌嘴套
        if (species == PetSpecies.CAT) {
            drawLine(ink, Offset(cx - unit * 0.78f, headY + unit * 0.08f), Offset(cx - unit * 1.16f, headY + unit * 0.02f), lineW * 0.75f, StrokeCap.Round)
            drawLine(ink, Offset(cx - unit * 0.78f, headY + unit * 0.22f), Offset(cx - unit * 1.14f, headY + unit * 0.26f), lineW * 0.75f, StrokeCap.Round)
            drawLine(ink, Offset(cx + unit * 0.78f, headY + unit * 0.08f), Offset(cx + unit * 1.16f, headY + unit * 0.02f), lineW * 0.75f, StrokeCap.Round)
            drawLine(ink, Offset(cx + unit * 0.78f, headY + unit * 0.22f), Offset(cx + unit * 1.14f, headY + unit * 0.26f), lineW * 0.75f, StrokeCap.Round)
        } else {
            // 小狗淡奶油嘴套
            drawOval(Color(0xFFFAF6F0), Offset(cx - unit * 0.34f, headY + unit * 0.02f), Size(unit * 0.68f, unit * 0.46f))
        }

        // 7. 灵动眼睛（含白色高光点）或墨镜
        if (PetAccessory.SUNGLASSES in equipped) {
            drawRoundRect(ink, Offset(cx - unit * 0.68f, headY - unit * 0.22f), Size(unit * 0.56f, unit * 0.34f), CornerRadius(10f, 10f))
            drawRoundRect(ink, Offset(cx + unit * 0.12f, headY - unit * 0.22f), Size(unit * 0.56f, unit * 0.34f), CornerRadius(10f, 10f))
            drawLine(ink, Offset(cx - unit * 0.12f, headY - unit * 0.06f), Offset(cx + unit * 0.12f, headY - unit * 0.06f), lineW)
            // 镜片反光斜线
            drawLine(Color.White.copy(alpha = 0.65f), Offset(cx - unit * 0.52f, headY - unit * 0.14f), Offset(cx - unit * 0.38f, headY + unit * 0.02f), 3f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.65f), Offset(cx + unit * 0.28f, headY - unit * 0.14f), Offset(cx + unit * 0.42f, headY + unit * 0.02f), 3f, StrokeCap.Round)
        } else if (isHappySquint) {
            // 摸头开心 ^ ^ 笑眼
            val lEye = Path().apply {
                moveTo(cx - unit * 0.52f, headY - unit * 0.02f)
                quadraticTo(cx - unit * 0.36f, headY - unit * 0.22f, cx - unit * 0.20f, headY - unit * 0.02f)
            }
            val rEye = Path().apply {
                moveTo(cx + unit * 0.20f, headY - unit * 0.02f)
                quadraticTo(cx + unit * 0.36f, headY - unit * 0.22f, cx + unit * 0.52f, headY - unit * 0.02f)
            }
            drawPath(lEye, ink, style = stroke)
            drawPath(rEye, ink, style = stroke)
        } else if (isBlinking) {
            // 自然眨眼横线
            drawLine(ink, Offset(cx - unit * 0.48f, headY - unit * 0.06f), Offset(cx - unit * 0.24f, headY - unit * 0.06f), lineW, StrokeCap.Round)
            drawLine(ink, Offset(cx + unit * 0.24f, headY - unit * 0.06f), Offset(cx + unit * 0.48f, headY - unit * 0.06f), lineW, StrokeCap.Round)
        } else {
            val eyeR = unit * 0.125f
            drawCircle(ink, radius = eyeR, center = Offset(cx - unit * 0.36f, headY - unit * 0.06f))
            drawCircle(ink, radius = eyeR, center = Offset(cx + unit * 0.36f, headY - unit * 0.06f))
            drawCircle(Color.White, radius = eyeR * 0.36f, center = Offset(cx - unit * 0.39f, headY - unit * 0.10f))
            drawCircle(Color.White, radius = eyeR * 0.36f, center = Offset(cx + unit * 0.33f, headY - unit * 0.10f))
        }

        // 小巧椭圆鼻头 + ω 形微笑嘴
        drawOval(ink, Offset(cx - unit * 0.10f, headY + unit * 0.08f), Size(unit * 0.20f, unit * 0.14f))
        val mouth = Path().apply {
            if (mood == PetMood.MISSING_YOU) {
                moveTo(cx - unit * 0.18f, headY + unit * 0.42f)
                quadraticTo(cx, headY + unit * 0.28f, cx + unit * 0.18f, headY + unit * 0.42f)
            } else {
                moveTo(cx - unit * 0.22f, headY + unit * 0.28f)
                quadraticTo(cx - unit * 0.11f, headY + unit * 0.44f, cx, headY + unit * 0.28f)
                quadraticTo(cx + unit * 0.11f, headY + unit * 0.44f, cx + unit * 0.22f, headY + unit * 0.28f)
            }
        }
        drawPath(mouth, ink, style = Stroke(width = lineW * 0.85f, cap = StrokeCap.Round))

        // 8. 配饰：运动发带
        if (PetAccessory.HEADBAND in equipped || mood == PetMood.CELEBRATING) {
            drawRoundRect(
                color = StepBeatPalette.ApricotOrange,
                topLeft = Offset(cx - unit * 0.80f, headY - unit * 0.62f),
                size = Size(unit * 1.60f, unit * 0.24f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(cx - unit * 0.80f, headY - unit * 0.62f),
                size = Size(unit * 1.60f, unit * 0.24f),
                cornerRadius = CornerRadius(14f, 14f),
                style = stroke,
            )
        }

        // 9. 配饰：蓝牙头戴耳机
        if (PetAccessory.HEADPHONES in equipped) {
            val band = Path().apply {
                moveTo(cx - unit * 0.96f, headY - unit * 0.18f)
                quadraticTo(cx, headY - unit * 1.38f, cx + unit * 0.96f, headY - unit * 0.18f)
            }
            drawPath(band, ink, style = Stroke(width = lineW * 1.45f, cap = StrokeCap.Round))
            drawRoundRect(StepBeatPalette.Periwinkle, Offset(cx - unit * 1.14f, headY - unit * 0.30f), Size(unit * 0.30f, unit * 0.56f), CornerRadius(12f, 12f))
            drawRoundRect(ink, Offset(cx - unit * 1.14f, headY - unit * 0.30f), Size(unit * 0.30f, unit * 0.56f), CornerRadius(12f, 12f), style = stroke)
            drawRoundRect(StepBeatPalette.Periwinkle, Offset(cx + unit * 0.84f, headY - unit * 0.30f), Size(unit * 0.30f, unit * 0.56f), CornerRadius(12f, 12f))
            drawRoundRect(ink, Offset(cx + unit * 0.84f, headY - unit * 0.30f), Size(unit * 0.30f, unit * 0.56f), CornerRadius(12f, 12f), style = stroke)
        }

        // 10. 配饰：冠军奖杯
        if (PetAccessory.TROPHY in equipped) {
            val tx = cx + unit * 1.24f
            val ty = bodyY - unit * 0.52f
            val cup = Path().apply {
                moveTo(tx - unit * 0.28f, ty - unit * 0.28f)
                lineTo(tx + unit * 0.28f, ty - unit * 0.28f)
                quadraticTo(tx + unit * 0.22f, ty + unit * 0.16f, tx, ty + unit * 0.18f)
                quadraticTo(tx - unit * 0.22f, ty + unit * 0.16f, tx - unit * 0.28f, ty - unit * 0.28f)
                close()
            }
            drawPath(cup, StepBeatPalette.ApricotOrange)
            drawPath(cup, ink, style = stroke)
            drawLine(ink, Offset(tx, ty + unit * 0.18f), Offset(tx, ty + unit * 0.38f), lineW)
            drawLine(ink, Offset(tx - unit * 0.18f, ty + unit * 0.38f), Offset(tx + unit * 0.18f, ty + unit * 0.38f), lineW)
        }

        // 11. 周末全服登顶限定配饰：宇航员玻璃头盔
        if (PetAccessory.ASTRONAUT_HELMET in equipped) {
            val helmetR = unit * 1.24f
            // 半透明淡蓝玻璃面罩
            drawCircle(
                color = StepBeatPalette.Periwinkle.copy(alpha = 0.16f),
                radius = helmetR,
                center = Offset(cx, headY - unit * 0.04f),
            )
            // 外圈极简黑线头盔轮廓
            drawCircle(
                color = ink,
                radius = helmetR,
                center = Offset(cx, headY - unit * 0.04f),
                style = stroke,
            )
            // 玻璃高光弧线
            val glare = Path().apply {
                moveTo(cx - helmetR * 0.66f, headY - helmetR * 0.46f)
                quadraticTo(cx - helmetR * 0.40f, headY - helmetR * 0.78f, cx - helmetR * 0.08f, headY - helmetR * 0.76f)
            }
            drawPath(glare, Color.White.copy(alpha = 0.85f), style = Stroke(width = lineW * 1.15f, cap = StrokeCap.Round))
            // 金属颈环
            drawRoundRect(
                color = StepBeatPalette.ApricotOrange,
                topLeft = Offset(cx - unit * 0.82f, headY + unit * 0.78f),
                size = Size(unit * 1.64f, unit * 0.24f),
                cornerRadius = CornerRadius(12f, 12f),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(cx - unit * 0.82f, headY + unit * 0.78f),
                size = Size(unit * 1.64f, unit * 0.24f),
                cornerRadius = CornerRadius(12f, 12f),
                style = stroke,
            )
        }
    }
}

/**
 * 为 2×2 Glance 桌面小组件离屏渲染精致线条小宠透明 Bitmap（让桌面小组件真正展示出可爱小宠图形）
 */
object PetWidgetBitmapRenderer {
    fun renderPetAvatar(
        species: PetSpecies,
        mood: PetMood,
        equipped: Set<PetAccessory>,
        sizePx: Int = 180,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(AndroidColor.TRANSPARENT)
        val c = AndroidCanvas(bmp)
        val cx = sizePx * 0.5f
        val cy = sizePx * 0.54f
        val u = sizePx * 0.28f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = AndroidColor.parseColor("#111111")
            strokeWidth = sizePx * 0.032f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // 耳朵
        if (species == PetSpecies.DOG) {
            fillPaint.color = AndroidColor.parseColor("#F6EFE7")
            val lEar = RectF(cx - u * 1.28f, cy - u * 0.36f, cx - u * 0.72f, cy + u * 0.52f)
            val rEar = RectF(cx + u * 0.72f, cy - u * 0.36f, cx + u * 1.28f, cy + u * 0.52f)
            c.drawOval(lEar, fillPaint)
            c.drawOval(lEar, strokePaint)
            c.drawOval(rEar, fillPaint)
            c.drawOval(rEar, strokePaint)
        } else {
            fillPaint.color = AndroidColor.WHITE
            val lEar = AndroidPath().apply {
                moveTo(cx - u * 0.84f, cy - u * 0.22f)
                lineTo(cx - u * 0.62f, cy - u * 1.12f)
                lineTo(cx - u * 0.18f, cy - u * 0.68f)
                close()
            }
            val rEar = AndroidPath().apply {
                moveTo(cx + u * 0.84f, cy - u * 0.22f)
                lineTo(cx + u * 0.62f, cy - u * 1.12f)
                lineTo(cx + u * 0.18f, cy - u * 0.68f)
                close()
            }
            c.drawPath(lEar, fillPaint)
            c.drawPath(lEar, strokePaint)
            c.drawPath(rEar, fillPaint)
            c.drawPath(rEar, strokePaint)
        }

        // 圆润萌脸
        val face = RectF(cx - u * 0.94f, cy - u * 0.80f, cx + u * 0.94f, cy + u * 0.80f)
        fillPaint.color = AndroidColor.WHITE
        c.drawOval(face, fillPaint)
        c.drawOval(face, strokePaint)

        // 腮红
        fillPaint.color = AndroidColor.argb(145, 255, 183, 168)
        c.drawOval(RectF(cx - u * 0.70f, cy + u * 0.08f, cx - u * 0.42f, cy + u * 0.24f), fillPaint)
        c.drawOval(RectF(cx + u * 0.42f, cy + u * 0.08f, cx + u * 0.70f, cy + u * 0.24f), fillPaint)

        // 眼睛 + 高光
        fillPaint.color = AndroidColor.parseColor("#111111")
        c.drawCircle(cx - u * 0.34f, cy - u * 0.06f, u * 0.12f, fillPaint)
        c.drawCircle(cx + u * 0.34f, cy - u * 0.06f, u * 0.12f, fillPaint)
        fillPaint.color = AndroidColor.WHITE
        c.drawCircle(cx - u * 0.37f, cy - u * 0.10f, u * 0.045f, fillPaint)
        c.drawCircle(cx + u * 0.31f, cy - u * 0.10f, u * 0.045f, fillPaint)

        // 鼻头与 ω 嘴
        fillPaint.color = AndroidColor.parseColor("#111111")
        c.drawOval(RectF(cx - u * 0.10f, cy + u * 0.06f, cx + u * 0.10f, cy + u * 0.20f), fillPaint)
        val mouth = AndroidPath().apply {
            moveTo(cx - u * 0.20f, cy + u * 0.28f)
            quadTo(cx - u * 0.10f, cy + u * 0.42f, cx, cy + u * 0.28f)
            quadTo(cx + u * 0.10f, cy + u * 0.42f, cx + u * 0.20f, cy + u * 0.28f)
        }
        c.drawPath(mouth, strokePaint)

        // 运动发带（已打卡或佩戴时显示）
        if (PetAccessory.HEADBAND in equipped || mood == PetMood.CELEBRATING) {
            val band = RectF(cx - u * 0.80f, cy - u * 0.62f, cx + u * 0.80f, cy - u * 0.36f)
            fillPaint.color = AndroidColor.parseColor("#F2A359")
            c.drawRoundRect(band, 12f, 12f, fillPaint)
            c.drawRoundRect(band, 12f, 12f, strokePaint)
        }

        return bmp
    }
}
