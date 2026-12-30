package com.stepbeat.app.domain.model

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
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.ui.theme.StepBeatPalette
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

enum class AchievementBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val stampText: String,
    val bgColor: Color,
) {
    NIGHT_OWL(
        id = "NIGHT_OWL",
        title = "凌晨卷王",
        subtitle = "0:00–5:00 仍在楼梯间挥汗",
        stampText = "🌙 凌晨卷王",
        bgColor = StepBeatPalette.PastelBlue,
    ),
    LUNCH_BREAKER(
        id = "LUNCH_BREAKER",
        title = "午休摸鱼党",
        subtitle = "12:00–14:00 悄悄燃脂开练",
        stampText = "☕ 午休摸鱼党",
        bgColor = StepBeatPalette.PastelApricot,
    ),
    MONDAY_SURVIVOR(
        id = "MONDAY_SURVIVOR",
        title = "周一续命人",
        subtitle = "在周一完成爬楼打卡",
        stampText = "⚡ 周一续命人",
        bgColor = StepBeatPalette.PastelLavender,
    ),
    HUNDRED_FLOORS(
        id = "HUNDRED_FLOORS",
        title = "百层突破",
        subtitle = "累计攀登突破 100 层",
        stampText = "🏢 百层突破",
        bgColor = StepBeatPalette.PastelMint,
    ),
    THOUSAND_METERS(
        id = "THOUSAND_METERS",
        title = "千米登高家",
        subtitle = "累计爬升海拔达 1000m",
        stampText = "⛰️ 千米登高家",
        bgColor = StepBeatPalette.PastelBlue,
    ),
    ZOMBIE_RUNNER(
        id = "ZOMBIE_RUNNER",
        title = "丧尸逃生者",
        subtitle = "完成一次丧尸逃生 HIIT",
        stampText = "🏃 丧尸逃生者",
        bgColor = StepBeatPalette.PastelApricot,
    ),
    STREAK_7(
        id = "STREAK_7",
        title = "七日自律王",
        subtitle = "连续打卡达到 7 天",
        stampText = "🔥 七日自律王",
        bgColor = StepBeatPalette.PastelLavender,
    );

    companion object {
        fun evaluateForRecord(
            record: WorkoutRecordEntity,
            allRecords: List<WorkoutRecordEntity>,
            streakDays: Int,
        ): List<AchievementBadge> {
            val zone = ZoneId.systemDefault()
            val dt = Instant.ofEpochMilli(record.startedAtMillis).atZone(zone)
            val result = mutableListOf<AchievementBadge>()

            if (dt.hour in 0..4) result += NIGHT_OWL
            if (dt.hour in 12..13) result += LUNCH_BREAKER
            if (dt.dayOfWeek == DayOfWeek.MONDAY) result += MONDAY_SURVIVOR
            if (record.modeName.contains("丧尸")) result += ZOMBIE_RUNNER

            val totalFloors = allRecords.sumOf { it.completedFloors }
            val totalMeters = allRecords.sumOf { it.elevationMeters }
            if (totalFloors >= 100) result += HUNDRED_FLOORS
            if (totalMeters >= 1000.0) result += THOUSAND_METERS
            if (streakDays >= 7) result += STREAK_7

            return result
        }

        fun evaluateAllUnlocked(
            allRecords: List<WorkoutRecordEntity>,
            streakDays: Int,
        ): List<AchievementBadge> {
            if (allRecords.isEmpty()) return emptyList()
            val zone = ZoneId.systemDefault()
            val unlocked = linkedSetOf<AchievementBadge>()
            var totalFloors = 0
            var totalMeters = 0.0

            allRecords.forEach { rec ->
                val dt = Instant.ofEpochMilli(rec.startedAtMillis).atZone(zone)
                if (dt.hour in 0..4) unlocked += NIGHT_OWL
                if (dt.hour in 12..13) unlocked += LUNCH_BREAKER
                if (dt.dayOfWeek == DayOfWeek.MONDAY) unlocked += MONDAY_SURVIVOR
                if (rec.modeName.contains("丧尸")) unlocked += ZOMBIE_RUNNER
                totalFloors += rec.completedFloors
                totalMeters += rec.elevationMeters
            }
            if (totalFloors >= 100) unlocked += HUNDRED_FLOORS
            if (totalMeters >= 1000.0) unlocked += THOUSAND_METERS
            if (streakDays >= 7) unlocked += STREAK_7
            return unlocked.toList()
        }
    }
}

/**
 * 极简黑白手绘线条风格的彩蛋成就徽章图标
 */
@Composable
fun HandDrawnBadgeIcon(
    badge: AchievementBadge,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ink = StepBeatPalette.InkBlack
        val lineW = (w * 0.068f).coerceIn(2.6f, 4.4f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (badge) {
            AchievementBadge.NIGHT_OWL -> {
                // 弯月 + 星星
                val moon = Path().apply {
                    moveTo(w * 0.62f, h * 0.22f)
                    cubicTo(w * 0.30f, h * 0.24f, w * 0.24f, h * 0.72f, w * 0.62f, h * 0.78f)
                    cubicTo(w * 0.44f, h * 0.68f, w * 0.44f, h * 0.32f, w * 0.62f, h * 0.22f)
                    close()
                }
                drawPath(moon, Color.White)
                drawPath(moon, ink, style = stroke)
                drawLine(ink, Offset(w * 0.74f, h * 0.28f), Offset(w * 0.74f, h * 0.42f), lineW * 0.8f, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.67f, h * 0.35f), Offset(w * 0.81f, h * 0.35f), lineW * 0.8f, StrokeCap.Round)
            }

            AchievementBadge.LUNCH_BREAKER -> {
                // 小咖啡杯 + 热气
                drawRoundRect(Color.White, Offset(w * 0.22f, h * 0.40f), Size(w * 0.44f, h * 0.36f), CornerRadius(10f, 10f))
                drawRoundRect(ink, Offset(w * 0.22f, h * 0.40f), Size(w * 0.44f, h * 0.36f), CornerRadius(10f, 10f), style = stroke)
                val handle = Path().apply {
                    moveTo(w * 0.66f, h * 0.48f)
                    quadraticTo(w * 0.84f, h * 0.56f, w * 0.66f, h * 0.68f)
                }
                drawPath(handle, ink, style = stroke)
                drawLine(ink, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.36f, h * 0.32f), lineW * 0.8f, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.52f, h * 0.20f), Offset(w * 0.52f, h * 0.32f), lineW * 0.8f, StrokeCap.Round)
            }

            AchievementBadge.MONDAY_SURVIVOR -> {
                // 续命闪电
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.16f)
                    lineTo(w * 0.28f, h * 0.54f)
                    lineTo(w * 0.50f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.84f)
                    lineTo(w * 0.74f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(bolt, Color.White)
                drawPath(bolt, ink, style = stroke)
            }

            AchievementBadge.HUNDRED_FLOORS -> {
                // 极简三阶台阶 + 小旗
                val stairs = Path().apply {
                    moveTo(w * 0.18f, h * 0.78f)
                    lineTo(w * 0.18f, h * 0.62f)
                    lineTo(w * 0.38f, h * 0.62f)
                    lineTo(w * 0.38f, h * 0.46f)
                    lineTo(w * 0.58f, h * 0.46f)
                    lineTo(w * 0.58f, h * 0.30f)
                    lineTo(w * 0.82f, h * 0.30f)
                    lineTo(w * 0.82f, h * 0.78f)
                    close()
                }
                drawPath(stairs, Color.White)
                drawPath(stairs, ink, style = stroke)
            }

            AchievementBadge.THOUSAND_METERS -> {
                // 雪山顶峰
                val mtn = Path().apply {
                    moveTo(w * 0.16f, h * 0.78f)
                    lineTo(w * 0.50f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.78f)
                    close()
                }
                drawPath(mtn, Color.White)
                drawPath(mtn, ink, style = stroke)
                drawLine(ink, Offset(w * 0.37f, h * 0.45f), Offset(w * 0.63f, h * 0.45f), lineW * 0.8f, StrokeCap.Round)
            }

            AchievementBadge.ZOMBIE_RUNNER -> {
                // 冲刺波纹 + 跑鞋轮廓
                drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.58f, h * 0.26f))
                drawCircle(ink, radius = w * 0.14f, center = Offset(w * 0.58f, h * 0.26f), style = stroke)
                drawLine(ink, Offset(w * 0.52f, h * 0.40f), Offset(w * 0.44f, h * 0.62f), lineW, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.44f, h * 0.62f), Offset(w * 0.26f, h * 0.78f), lineW, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.44f, h * 0.62f), Offset(w * 0.68f, h * 0.78f), lineW, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.32f, h * 0.48f), Offset(w * 0.72f, h * 0.48f), lineW, StrokeCap.Round)
            }

            AchievementBadge.STREAK_7 -> {
                // 极简皇冠
                val crown = Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(w * 0.22f, h * 0.34f)
                    lineTo(w * 0.38f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.26f)
                    lineTo(w * 0.62f, h * 0.52f)
                    lineTo(w * 0.78f, h * 0.34f)
                    lineTo(w * 0.82f, h * 0.72f)
                    close()
                }
                drawPath(crown, Color.White)
                drawPath(crown, ink, style = stroke)
            }
        }
    }
}
