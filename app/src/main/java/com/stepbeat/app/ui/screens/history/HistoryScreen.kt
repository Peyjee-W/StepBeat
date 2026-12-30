package com.stepbeat.app.ui.screens.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.WeeklyCheckInSummary
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
                        text = "完成首次爬楼训练后，这里会自动保存全程强度曲线与战报，并点亮首页本周打卡。",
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

@Composable
private fun SummaryStat(label: String, value: String) {
    val colors = StepBeatTheme.colors
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.inkBlack.copy(alpha = 0.72f))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = colors.inkBlack)
    }
}
