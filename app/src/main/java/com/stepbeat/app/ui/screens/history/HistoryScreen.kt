package com.stepbeat.app.ui.screens.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.WeeklyCheckInSummary
import com.stepbeat.app.domain.model.AchievementBadge
import com.stepbeat.app.domain.model.HandDrawnBadgeIcon
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun HistoryScreen(
    records: List<WorkoutRecordEntity>,
    weeklySummary: WeeklyCheckInSummary,
    onOpenReport: (Long) -> Unit,
    onStartFreeWorkout: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = StepBeatTheme.colors
    val totalFloors = records.sumOf { it.completedFloors }
    val totalMeters = records.sumOf { it.elevationMeters }
    val totalKcal = records.sumOf { it.caloriesKcal }
    val formatter = remember {
        DateTimeFormatter.ofPattern("MM月dd日 HH:mm").withZone(ZoneId.systemDefault())
    }
    val unlockedBadges = remember(records, weeklySummary.streakDays) {
        AchievementBadge.evaluateAllUnlocked(records, weeklySummary.streakDays)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 20.dp)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "训练记录",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.inkBlack,
        )

        // 累计战绩总览卡
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.HeroCard,
            color = colors.periwinkle,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "累计攀登战绩",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkBlack,
                    )
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "连续打卡 ${weeklySummary.streakDays} 天 🔥",
                            style = MaterialTheme.typography.labelMedium,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SummaryStat("总层数", "$totalFloors 层")
                    SummaryStat("累计高度", "%.1f m".format(totalMeters))
                    SummaryStat("总消耗", "$totalKcal kcal")
                }
            }
        }

        // 年度马卡龙热力格子（GitHub 贡献图风格：浅蓝→长春花蓝→香芋紫→暖杏橘）
        AnnualMacaronHeatmapCard(records = records)

        // 彩蛋成就徽章陈列柜
        if (unlockedBadges.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎁 已解锁彩蛋徽章", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                        Text(
                            text = "${unlockedBadges.size} / ${AchievementBadge.entries.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        unlockedBadges.forEach { badge ->
                            Surface(
                                shape = StepBeatRadii.MetricCard,
                                color = badge.bgColor,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(shape = CircleShape, color = StepBeatPalette.CardSurface, modifier = Modifier.size(30.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            HandDrawnBadgeIcon(badge = badge, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(badge.title, style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (records.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = "还没有历史训练记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkBlack,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "完成首次爬楼训练后，这里会自动保存全程强度曲线与战报，并点亮年度马卡龙热力图。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onStartFreeWorkout),
                    ) {
                        Text(
                            text = "立即开启首次爬楼 →",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        } else {
            Text(
                text = "最近训练（共 ${records.size} 次）",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )

            records.forEach { rec ->
                val dateText = formatter.format(Instant.ofEpochMilli(rec.startedAtMillis))
                val durationText = "%02d:%02d".format(rec.durationSeconds / 60, rec.durationSeconds % 60)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.StandardCard)
                        .clickable { onOpenReport(rec.id) },
                    shape = StepBeatRadii.StandardCard,
                    color = StepBeatPalette.CardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = StepBeatRadii.Pill, color = colors.pastelLavender) {
                                    Text(
                                        text = rec.modeName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkBlack,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = dateText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted,
                                )
                            }
                            Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                                Text(
                                    text = "峰值 L${rec.peakLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StepBeatPalette.PureWhite,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "${rec.completedFloors} 层",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.inkBlack,
                            )
                            Text(
                                text = "$durationText · ${"%.1f".format(rec.elevationMeters)}m · ${rec.caloriesKcal} kcal",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DailyClimbStat(
    val floors: Int,
    val meters: Double,
    val sessions: Int,
)

@Composable
private fun AnnualMacaronHeatmapCard(records: List<WorkoutRecordEntity>) {
    val colors = StepBeatTheme.colors
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val weeksCount = 52
    val endSunday = remember(today) { today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) }
    val startMonday = remember(endSunday) { endSunday.minusWeeks((weeksCount - 1).toLong()).with(DayOfWeek.MONDAY) }

    val dailyMap = remember(records) {
        val map = mutableMapOf<LocalDate, DailyClimbStat>()
        records.forEach { rec ->
            val d = Instant.ofEpochMilli(rec.startedAtMillis).atZone(zone).toLocalDate()
            val prev = map[d]
            map[d] = if (prev == null) {
                DailyClimbStat(rec.completedFloors, rec.elevationMeters, 1)
            } else {
                DailyClimbStat(
                    prev.floors + rec.completedFloors,
                    prev.meters + rec.elevationMeters,
                    prev.sessions + 1,
                )
            }
        }
        map
    }

    val activeDaysCount = remember(dailyMap, startMonday, today) {
        dailyMap.keys.count { !it.isBefore(startMonday) && !it.isAfter(today) }
    }

    var selectedDate by remember { mutableStateOf(today) }
    val haptic = LocalHapticFeedback.current
    val hScroll = rememberScrollState()
    LaunchedEffect(Unit) {
        hScroll.scrollTo(hScroll.maxValue)
    }

    fun heatColor(floors: Int): Color = when {
        floors <= 0 -> Color(0xFFF0F2F6)
        floors <= 5 -> StepBeatPalette.PastelBlue
        floors <= 15 -> StepBeatPalette.Periwinkle
        floors <= 30 -> StepBeatPalette.Lavender
        else -> StepBeatPalette.ApricotOrange
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("年度自律热力图", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    Text("近一年已累计打卡 $activeDaysCount 天", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                // 颜色图例
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("少", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = colors.textMuted)
                    listOf(0, 3, 10, 22, 40).forEach { sample ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(heatColor(sample)),
                        )
                    }
                    Text("多", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = colors.textMuted)
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                // 左侧星期标签
                Column(
                    modifier = Modifier.padding(top = 16.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("一", "", "三", "", "五", "", "日").forEach { lbl ->
                        Box(modifier = Modifier.height(12.dp), contentAlignment = Alignment.CenterStart) {
                            if (lbl.isNotEmpty()) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = colors.textMuted)
                            }
                        }
                    }
                }

                // 可横向滚动的 52 周格子网格
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    for (w in 0 until weeksCount) {
                        val weekMonday = startMonday.plusWeeks(w.toLong())
                        val showMonth = weekMonday.dayOfMonth <= 7
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(modifier = Modifier.height(13.dp), contentAlignment = Alignment.BottomStart) {
                                if (showMonth) {
                                    Text(
                                        text = "${weekMonday.monthValue}月",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            for (d in 0 until 7) {
                                val date = weekMonday.plusDays(d.toLong())
                                val isFuture = date.isAfter(today)
                                val stat = dailyMap[date]
                                val floors = stat?.floors ?: 0
                                val isSelected = date == selectedDate
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(RoundedCornerShape(3.5.dp))
                                        .background(if (isFuture) Color.Transparent else heatColor(floors))
                                        .then(
                                            if (isSelected && !isFuture) {
                                                Modifier.background(colors.inkBlack.copy(alpha = 0.15f))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(enabled = !isFuture) {
                                            if (selectedDate != date) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedDate = date
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }

            // 选中日期详情小胶囊
            val selStat = dailyMap[selectedDate]
            val dateStr = selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            Surface(shape = StepBeatRadii.Pill, color = colors.subtleChipBg) {
                Text(
                    text = if (selStat != null) {
                        "📅 $dateStr · 训练 ${selStat.sessions} 次 · 爬升 ${selStat.floors} 层 (${"%.1f".format(selStat.meters)}m)"
                    } else {
                        "📅 $dateStr · 当日未打卡（点击任意格子查看轨迹）"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkBlack,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    val colors = StepBeatTheme.colors
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.inkBlack.copy(alpha = 0.72f))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = colors.inkBlack)
    }
}
