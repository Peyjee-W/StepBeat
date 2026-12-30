package com.stepbeat.app.ui.illustrations

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.stepbeat.app.ui.theme.StepBeatPalette

private val LInk = StepBeatPalette.InkBlack

/**
 * 按地标 ID 分发专属极简黑白手绘矢量插画（7 种地标与垂直世界各不相同）
 */
@Composable
fun LandmarkIllustration(
    landmarkId: String,
    modifier: Modifier = Modifier,
) {
    when (landmarkId) {
        "oriental_pearl" -> OrientalPearlTowerIllustration(modifier)
        "taipei_101" -> Taipei101Illustration(modifier)
        "eiffel_tower" -> EiffelTowerIllustration(modifier)
        "burj_khalifa" -> BurjKhalifaIllustration(modifier)
        "mount_everest" -> MountEverestIllustration(modifier)
        "mariana_trench" -> MarianaTrenchIllustration(modifier)
        "space_elevator" -> SpaceElevatorIllustration(modifier)
        else -> OrientalPearlTowerIllustration(modifier)
    }
}

/** 台北 101：标志性 8 层竹节倒梯形叠塔 + 尖顶 */
@Composable
fun Taipei101Illustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 塔尖
        drawLine(LInk, Offset(cx, h * 0.05f), Offset(cx, h * 0.18f), lineW, StrokeCap.Round)
        drawRect(Color(0xFFDCE4FD), Offset(cx - w * 0.06f, h * 0.18f), Size(w * 0.12f, h * 0.07f))
        drawRect(LInk, Offset(cx - w * 0.06f, h * 0.18f), Size(w * 0.12f, h * 0.07f), style = stroke)

        // 5 节标志性倒梯形竹节层
        val segCount = 5
        val segTop = h * 0.25f
        val segH = (h * 0.52f) / segCount
        for (i in 0 until segCount) {
            val y0 = segTop + i * segH
            val y1 = y0 + segH
            val topHalf = w * (0.14f + i * 0.012f)
            val botHalf = w * (0.10f + i * 0.012f)
            val p = Path().apply {
                moveTo(cx - topHalf, y0)
                lineTo(cx + topHalf, y0)
                lineTo(cx + botHalf, y1)
                lineTo(cx - botHalf, y1)
                close()
            }
            drawPath(p, color = if (i % 2 == 0) Color(0xFFE9F0FE) else Color.White)
            drawPath(p, color = LInk, style = stroke)
        }

        // 稳重梯形裙楼底座
        val base = Path().apply {
            moveTo(cx - w * 0.16f, h * 0.77f)
            lineTo(cx + w * 0.16f, h * 0.77f)
            lineTo(cx + w * 0.24f, h * 0.93f)
            lineTo(cx - w * 0.24f, h * 0.93f)
            close()
        }
        drawPath(base, Color(0xFFDFB5F5).copy(alpha = 0.55f))
        drawPath(base, LInk, style = stroke)
        drawLine(LInk, Offset(w * 0.18f, h * 0.93f), Offset(w * 0.82f, h * 0.93f), lineW, StrokeCap.Round)
    }
}

/** 埃菲尔铁塔：经典 A 字弧形塔身 + 底部拱门 + 双层观景台 */
@Composable
fun EiffelTowerIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 天线尖顶
        drawLine(LInk, Offset(cx, h * 0.06f), Offset(cx, h * 0.16f), lineW, StrokeCap.Round)

        // 外轮廓弧形塔身
        val tower = Path().apply {
            moveTo(cx - w * 0.03f, h * 0.16f)
            quadraticTo(cx - w * 0.07f, h * 0.58f, cx - w * 0.30f, h * 0.92f)
            lineTo(cx - w * 0.16f, h * 0.92f)
            quadraticTo(cx, h * 0.72f, cx + w * 0.16f, h * 0.92f)
            lineTo(cx + w * 0.30f, h * 0.92f)
            quadraticTo(cx + w * 0.07f, h * 0.58f, cx + w * 0.03f, h * 0.16f)
            close()
        }
        drawPath(tower, Color(0xFFFDEEE0))
        drawPath(tower, LInk, style = stroke)

        // 两层横梁观景台
        drawLine(LInk, Offset(cx - w * 0.14f, h * 0.54f), Offset(cx + w * 0.14f, h * 0.54f), lineW * 1.15f, StrokeCap.Round)
        drawLine(LInk, Offset(cx - w * 0.22f, h * 0.72f), Offset(cx + w * 0.22f, h * 0.72f), lineW * 1.15f, StrokeCap.Round)
        // 内部斜交叉桁架线条
        drawLine(LInk, Offset(cx - w * 0.06f, h * 0.35f), Offset(cx + w * 0.09f, h * 0.54f), lineW * 0.8f, StrokeCap.Round)
        drawLine(LInk, Offset(cx + w * 0.06f, h * 0.35f), Offset(cx - w * 0.09f, h * 0.54f), lineW * 0.8f, StrokeCap.Round)
        drawLine(LInk, Offset(w * 0.14f, h * 0.92f), Offset(w * 0.86f, h * 0.92f), lineW, StrokeCap.Round)
    }
}

/** 哈利法塔：阶梯式螺旋退台超细针尖摩天塔 */
@Composable
fun BurjKhalifaIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 超长针尖
        drawLine(LInk, Offset(cx, h * 0.04f), Offset(cx, h * 0.24f), lineW, StrokeCap.Round)

        // 阶梯状逐级退台塔体
        val tiers = listOf(
            Triple(0.05f, 0.24f, 0.42f),
            Triple(0.10f, 0.40f, 0.58f),
            Triple(0.16f, 0.56f, 0.75f),
            Triple(0.24f, 0.72f, 0.92f),
        )
        tiers.forEachIndexed { idx, (halfWFrac, topFrac, botFrac) ->
            val left = cx - w * halfWFrac
            val width = w * halfWFrac * 2f
            val top = h * topFrac
            val height = h * (botFrac - topFrac)
            drawRect(
                color = if (idx % 2 == 0) Color(0xFF9EB1F6).copy(alpha = 0.45f) else Color.White,
                topLeft = Offset(left, top),
                size = Size(width, height),
            )
            drawRect(LInk, Offset(left, top), Size(width, height), style = stroke)
        }
        drawLine(LInk, Offset(cx, h * 0.24f), Offset(cx, h * 0.92f), lineW * 0.85f, StrokeCap.Round)
        drawLine(LInk, Offset(w * 0.16f, h * 0.92f), Offset(w * 0.84f, h * 0.92f), lineW, StrokeCap.Round)
    }
}

/** 珠穆朗玛峰：雄伟雪顶双峰 + 峰顶小红旗 */
@Composable
fun MountEverestIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 主雪峰
        val peak = Path().apply {
            moveTo(w * 0.10f, h * 0.88f)
            lineTo(w * 0.48f, h * 0.22f)
            lineTo(w * 0.88f, h * 0.88f)
            close()
        }
        drawPath(peak, Color(0xFFE9F0FE))
        drawPath(peak, LInk, style = stroke)

        // 雪冠锯齿线
        val snowCap = Path().apply {
            moveTo(w * 0.48f, h * 0.22f)
            lineTo(w * 0.36f, h * 0.43f)
            lineTo(w * 0.44f, h * 0.40f)
            lineTo(w * 0.50f, h * 0.46f)
            lineTo(w * 0.59f, h * 0.42f)
            close()
        }
        drawPath(snowCap, Color.White)
        drawPath(snowCap, LInk, style = stroke)

        // 右侧副峰
        val sidePeak = Path().apply {
            moveTo(w * 0.54f, h * 0.88f)
            lineTo(w * 0.76f, h * 0.48f)
            lineTo(w * 0.94f, h * 0.88f)
            close()
        }
        drawPath(sidePeak, Color(0xFFDCE4FD))
        drawPath(sidePeak, LInk, style = stroke)

        // 峰顶冲顶小旗帜
        drawLine(LInk, Offset(w * 0.48f, h * 0.22f), Offset(w * 0.48f, h * 0.08f), lineW, StrokeCap.Round)
        val flag = Path().apply {
            moveTo(w * 0.48f, h * 0.08f)
            lineTo(w * 0.65f, h * 0.13f)
            lineTo(w * 0.48f, h * 0.18f)
            close()
        }
        drawPath(flag, StepBeatPalette.ApricotOrange)
        drawPath(flag, LInk, style = stroke)
    }
}

/** 马里亚纳海沟→海面：深海波浪 + 峭壁海沟 + 上升气泡 */
@Composable
fun MarianaTrenchIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 顶部海面波浪
        val wave = Path().apply {
            moveTo(w * 0.08f, h * 0.24f)
            quadraticTo(w * 0.24f, h * 0.14f, w * 0.40f, h * 0.24f)
            quadraticTo(w * 0.56f, h * 0.34f, w * 0.72f, h * 0.24f)
            quadraticTo(w * 0.82f, h * 0.18f, w * 0.92f, h * 0.24f)
        }
        drawPath(wave, LInk, style = stroke)

        // V 形深海沟壁
        val leftWall = Path().apply {
            moveTo(w * 0.10f, h * 0.44f)
            lineTo(w * 0.28f, h * 0.48f)
            lineTo(w * 0.40f, h * 0.90f)
            lineTo(w * 0.10f, h * 0.90f)
            close()
        }
        val rightWall = Path().apply {
            moveTo(w * 0.90f, h * 0.44f)
            lineTo(w * 0.72f, h * 0.48f)
            lineTo(w * 0.60f, h * 0.90f)
            lineTo(w * 0.90f, h * 0.90f)
            close()
        }
        drawPath(leftWall, Color(0xFF9EB1F6).copy(alpha = 0.5f))
        drawPath(leftWall, LInk, style = stroke)
        drawPath(rightWall, Color(0xFF9EB1F6).copy(alpha = 0.5f))
        drawPath(rightWall, LInk, style = stroke)

        // 向上逃生的气泡与小箭头
        drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.76f))
        drawCircle(LInk, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.76f), style = stroke)
        drawCircle(Color.White, radius = w * 0.055f, center = Offset(w * 0.46f, h * 0.56f))
        drawCircle(LInk, radius = w * 0.055f, center = Offset(w * 0.46f, h * 0.56f), style = stroke)
        drawCircle(StepBeatPalette.ApricotOrange, radius = w * 0.045f, center = Offset(w * 0.54f, h * 0.39f))
        drawCircle(LInk, radius = w * 0.045f, center = Offset(w * 0.54f, h * 0.39f), style = stroke)
    }
}

/** 太空电梯→空间站：地球弧线 + 天际缆绳 + 轨道空间站 */
@Composable
fun SpaceElevatorIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val lineW = (w * 0.032f).coerceIn(2.2f, 4.0f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 底部地球弧面
        val earth = Path().apply {
            moveTo(w * 0.12f, h * 0.90f)
            quadraticTo(cx, h * 0.70f, w * 0.88f, h * 0.90f)
            close()
        }
        drawPath(earth, Color(0xFFEBF7F0))
        drawPath(earth, LInk, style = stroke)

        // 太空电梯直通缆绳
        drawLine(LInk, Offset(cx, h * 0.78f), Offset(cx, h * 0.28f), lineW, StrokeCap.Round)

        // 爬升轿厢
        drawRect(StepBeatPalette.ApricotOrange, Offset(cx - w * 0.07f, h * 0.50f), Size(w * 0.14f, h * 0.12f))
        drawRect(LInk, Offset(cx - w * 0.07f, h * 0.50f), Size(w * 0.14f, h * 0.12f), style = stroke)

        // 顶部空间站主体 + 左右太阳能翼板
        drawRect(Color(0xFFDFB5F5), Offset(cx - w * 0.10f, h * 0.14f), Size(w * 0.20f, h * 0.14f))
        drawRect(LInk, Offset(cx - w * 0.10f, h * 0.14f), Size(w * 0.20f, h * 0.14f), style = stroke)
        drawRect(Color(0xFFE9F0FE), Offset(w * 0.12f, h * 0.17f), Size(w * 0.24f, h * 0.08f))
        drawRect(LInk, Offset(w * 0.12f, h * 0.17f), Size(w * 0.24f, h * 0.08f), style = stroke)
        drawRect(Color(0xFFE9F0FE), Offset(w * 0.64f, h * 0.17f), Size(w * 0.24f, h * 0.08f))
        drawRect(LInk, Offset(w * 0.64f, h * 0.17f), Size(w * 0.24f, h * 0.08f), style = stroke)

        // 宇宙点缀星点
        drawCircle(LInk, radius = w * 0.025f, center = Offset(w * 0.20f, h * 0.44f))
        drawCircle(LInk, radius = w * 0.02f, center = Offset(w * 0.80f, h * 0.42f))
    }
}
