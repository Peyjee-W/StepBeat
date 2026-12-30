package com.stepbeat.app.ui.illustrations

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.stepbeat.app.ui.theme.StepBeatPalette

private val ReportInk = StepBeatPalette.InkBlack

/**
 * 图 3 香芋紫战报主卡右侧：站在阶梯顶举起奖杯庆祝的极简黑白线条小人
 */
@Composable
fun TrophyCelebrationIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (w * 0.018f).coerceIn(2.4f, 4.5f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 3 级悬浮 3D 白色台阶块
        val steps = listOf(
            Offset(w * 0.08f, h * 0.84f),
            Offset(w * 0.36f, h * 0.72f),
            Offset(w * 0.64f, h * 0.60f),
        )
        steps.forEach { origin ->
            drawRoundRect(
                color = Color.White,
                topLeft = origin,
                size = Size(w * 0.28f, h * 0.11f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            drawRoundRect(
                color = ReportInk,
                topLeft = origin,
                size = Size(w * 0.28f, h * 0.11f),
                cornerRadius = CornerRadius(6f, 6f),
                style = stroke,
            )
        }

        // 双腿站姿
        val leftLeg = Path().apply {
            moveTo(w * 0.44f, h * 0.50f)
            lineTo(w * 0.36f, h * 0.66f)
            lineTo(w * 0.30f, h * 0.79f)
        }
        val rightLeg = Path().apply {
            moveTo(w * 0.52f, h * 0.50f)
            lineTo(w * 0.58f, h * 0.58f)
            lineTo(w * 0.54f, h * 0.70f)
        }
        drawPath(leftLeg, ReportInk, style = Stroke(width = lineW * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(leftLeg, Color.White, style = Stroke(width = lineW * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightLeg, ReportInk, style = Stroke(width = lineW * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightLeg, Color.White, style = Stroke(width = lineW * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // 黑色短裤
        val shorts = Path().apply {
            moveTo(w * 0.39f, h * 0.44f)
            lineTo(w * 0.55f, h * 0.44f)
            lineTo(w * 0.57f, h * 0.54f)
            lineTo(w * 0.38f, h * 0.54f)
            close()
        }
        drawPath(shorts, ReportInk)

        // 白色上衣
        val torso = Path().apply {
            moveTo(w * 0.40f, h * 0.27f)
            lineTo(w * 0.55f, h * 0.27f)
            lineTo(w * 0.54f, h * 0.45f)
            lineTo(w * 0.39f, h * 0.45f)
            close()
        }
        drawPath(torso, Color.White)
        drawPath(torso, ReportInk, style = stroke)

        // 高举双臂
        val leftArm = Path().apply {
            moveTo(w * 0.40f, h * 0.31f)
            lineTo(w * 0.25f, h * 0.26f)
            lineTo(w * 0.20f, h * 0.16f)
        }
        val rightArm = Path().apply {
            moveTo(w * 0.55f, h * 0.30f)
            lineTo(w * 0.66f, h * 0.24f)
            lineTo(w * 0.68f, h * 0.18f)
        }
        drawPath(leftArm, ReportInk, style = stroke)
        drawPath(rightArm, ReportInk, style = stroke)

        // 头部与鸭舌帽
        drawCircle(Color.White, radius = w * 0.072f, center = Offset(w * 0.47f, h * 0.18f))
        drawCircle(ReportInk, radius = w * 0.072f, center = Offset(w * 0.47f, h * 0.18f), style = stroke)
        drawLine(ReportInk, Offset(w * 0.40f, h * 0.14f), Offset(w * 0.58f, h * 0.12f), lineW, StrokeCap.Round)

        // 右手高举奖杯
        val cup = Path().apply {
            moveTo(w * 0.58f, h * 0.06f)
            lineTo(w * 0.78f, h * 0.06f)
            quadraticTo(w * 0.76f, h * 0.18f, w * 0.68f, h * 0.19f)
            quadraticTo(w * 0.60f, h * 0.18f, w * 0.58f, h * 0.06f)
            close()
        }
        drawPath(cup, Color.White)
        drawPath(cup, ReportInk, style = stroke)
        drawLine(ReportInk, Offset(w * 0.68f, h * 0.19f), Offset(w * 0.68f, h * 0.24f), lineW, StrokeCap.Round)
        drawLine(ReportInk, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.74f, h * 0.24f), lineW, StrokeCap.Round)

        // 庆祝彩带与星光
        val starCenter = Offset(w * 0.25f, h * 0.44f)
        val r = w * 0.04f
        val star = Path().apply {
            moveTo(starCenter.x, starCenter.y - r)
            quadraticTo(starCenter.x, starCenter.y, starCenter.x + r, starCenter.y)
            quadraticTo(starCenter.x, starCenter.y, starCenter.x, starCenter.y + r)
            quadraticTo(starCenter.x, starCenter.y, starCenter.x - r, starCenter.y)
            close()
        }
        drawPath(star, Color.White)
        drawPath(star, ReportInk, style = stroke)

        drawCircle(ReportInk, radius = w * 0.018f, center = Offset(w * 0.84f, h * 0.34f), style = stroke)
        drawCircle(ReportInk, radius = w * 0.015f, center = Offset(w * 0.15f, h * 0.32f), style = stroke)
    }
}
