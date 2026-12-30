package com.stepbeat.app.ui.screens.courses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stepbeat.app.data.db.entity.CustomCourseEntity
import com.stepbeat.app.data.db.entity.LandmarkProgressEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.network.EverestTeamInfo
import com.stepbeat.app.data.repository.LandmarkSpec
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.data.repository.PresetCourseCategory
import com.stepbeat.app.data.repository.PresetCourseSpec
import com.stepbeat.app.ui.screens.report.LandmarkProgressCard
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

private enum class CourseFilter(val label: String) {
    ALL("全部"),
    PRESETS("课程与剧情"),
    LANDMARKS("地标与组队"),
    CUSTOM("自定义"),
}

@Composable
fun CoursesScreen(
    customCourses: List<CustomCourseEntity>,
    landmarkProgressMap: Map<String, LandmarkProgressEntity>,
    bestGhostRecord: WorkoutRecordEntity?,
    everestTeam: EverestTeamInfo,
    isLoggedIn: Boolean,
    onStartPlannedCourse: (modeName: String, minuteLevels: List<Int>, isZombieMode: Boolean) -> Unit,
    onStartGhostRace: (WorkoutRecordEntity) -> Unit,
    onStartLandmarkChallenge: (landmark: LandmarkSpec) -> Unit,
    onCreateEverestTeam: (String) -> Unit,
    onJoinEverestTeam: (String) -> Unit,
    onOpenAuthForTeam: () -> Unit,
    onOpenCustomEditor: () -> Unit,
    onDeleteCustomCourse: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = StepBeatTheme.colors
    var filter by remember { mutableStateOf(CourseFilter.ALL) }
    var showTeamDialog by remember { mutableStateOf(false) }
    var teamInputText by remember { mutableStateOf("") }
    var isJoinMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 20.dp)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "课程中心",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkBlack,
            )
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onOpenCustomEditor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = StepBeatPalette.PureWhite,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "自定义课程",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CourseFilter.entries.forEach { tab ->
                val selected = tab == filter
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (selected) colors.inkBlack else colors.subtleChipBg,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable { filter = tab },
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (filter == CourseFilter.ALL || filter == CourseFilter.PRESETS) {
            // 影子竞速（Ghost Mode）卡片
            if (bestGhostRecord != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.StandardCard)
                        .clickable { onStartGhostRace(bestGhostRecord) },
                    shape = StepBeatRadii.StandardCard,
                    color = colors.periwinkle,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("👻 影子竞速 · 挑战历史最佳", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "目标纪录：${bestGhostRecord.completedFloors} 层 · 均速 ${bestGhostRecord.averageSpm} SPM（语音实时播报步差）",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkBlack.copy(alpha = 0.78f),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                            Text(
                                text = "竞速 →",
                                style = MaterialTheme.typography.labelLarge,
                                color = StepBeatPalette.PureWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = "精选阶梯课程与沉浸剧情",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )
            PresetCatalog.PRESET_COURSES.forEach { preset ->
                PresetCourseItemCard(
                    preset = preset,
                    onStart = { minutes ->
                        onStartPlannedCourse(
                            "${preset.name} ${minutes}分钟",
                            preset.generateMinuteLevels(minutes),
                            preset.isZombieMode,
                        )
                    },
                )
            }
        }

        if (filter == CourseFilter.ALL || filter == CourseFilter.LANDMARKS) {
            Text(
                text = "全球地标与脑洞垂直世界",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )

            EverestTeamCard(
                team = everestTeam,
                isLoggedIn = isLoggedIn,
                onCreateClick = {
                    if (!isLoggedIn) {
                        onOpenAuthForTeam()
                    } else {
                        isJoinMode = false
                        teamInputText = "珠峰冲顶小队"
                        showTeamDialog = true
                    }
                },
                onJoinClick = {
                    if (!isLoggedIn) {
                        onOpenAuthForTeam()
                    } else {
                        isJoinMode = true
                        teamInputText = ""
                        showTeamDialog = true
                    }
                },
            )

            PresetCatalog.LANDMARKS.forEach { landmark ->
                val progress = landmarkProgressMap[landmark.id]?.accumulatedMeters ?: 0.0
                LandmarkProgressCard(
                    landmark = landmark,
                    accumulatedMeters = progress,
                    modifier = Modifier.clickable { onStartLandmarkChallenge(landmark) },
                )
            }
        }

        if (filter == CourseFilter.ALL || filter == CourseFilter.CUSTOM) {
            Text(
                text = "我的自定义课程 (${customCourses.size})",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )

            if (customCourses.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.StandardCard)
                        .clickable(onClick = onOpenCustomEditor),
                    shape = StepBeatRadii.StandardCard,
                    color = StepBeatPalette.CardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("还没有自定义课程", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "点击这里，拖动圆角柱状图自由编排每分钟 Level 节奏。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            } else {
                customCourses.forEach { course ->
                    val levels = course.parsedMinuteLevels()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = StepBeatRadii.StandardCard,
                        color = StepBeatPalette.CardSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(course.name, style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                                    Text(
                                        text = "${levels.size} 分钟 · 峰值 Level ${levels.maxOrNull() ?: 8}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "删除课程",
                                        tint = colors.textMuted,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable { onDeleteCustomCourse(course.id) },
                                    )
                                    Surface(
                                        shape = StepBeatRadii.Pill,
                                        color = colors.inkBlack,
                                        modifier = Modifier
                                            .clip(StepBeatRadii.Pill)
                                            .clickable { onStartPlannedCourse(course.name, levels, false) },
                                    ) {
                                        Text(
                                            text = "开练 →",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = StepBeatPalette.PureWhite,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            MiniCourseBarPreview(levels = levels)
                        }
                    }
                }
            }
        }
    }

    if (showTeamDialog) {
        AlertDialog(
            onDismissRequest = { showTeamDialog = false },
            containerColor = StepBeatPalette.CardSurface,
            shape = StepBeatRadii.StandardCard,
            title = {
                Text(
                    text = if (isJoinMode) "加入珠峰组队" else "创建珠峰冲顶小队",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack,
                )
            },
            text = {
                OutlinedTextField(
                    value = teamInputText,
                    onValueChange = { teamInputText = it },
                    label = { Text(if (isJoinMode) "输入 6 位小队邀请码" else "小队名称") },
                    singleLine = true,
                    shape = StepBeatRadii.MetricCard,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            showTeamDialog = false
                            if (isJoinMode) onJoinEverestTeam(teamInputText) else onCreateEverestTeam(teamInputText)
                        },
                ) {
                    Text(
                        text = if (isJoinMode) "立即加入" else "创建小队",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showTeamDialog = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun EverestTeamCard(
    team: EverestTeamInfo,
    isLoggedIn: Boolean,
    onCreateClick: () -> Unit,
    onJoinClick: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = colors.pastelApricot,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (team.joined) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🏔️ ${team.name}", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "邀请码 ${team.inviteCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val pct = ((team.totalMeters / team.targetMeters.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)
                Text(
                    text = "本周合力攀登 ${team.totalMeters}m / ${team.targetMeters}m（$pct%）· ${team.members.size}/5 人",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                team.members.forEach { m ->
                    Text("• ${m.nickname}：${m.meters} m", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack)
                }
            } else {
                Text("🏔️ 好友组队合力爬珠峰 (8,848m)", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isLoggedIn) "3~5 位好友输入同一邀请码，一周内合力攻顶珠穆朗玛峰！" else "登录云账号后即可与 3~5 位好友组队合力爬珠峰！",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onCreateClick),
                    ) {
                        Text(
                            text = "创建小队",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = StepBeatPalette.CardSurface,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onJoinClick),
                    ) {
                        Text(
                            text = "输入邀请码加入",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetCourseItemCard(
    preset: PresetCourseSpec,
    onStart: (durationMinutes: Int) -> Unit,
) {
    val colors = StepBeatTheme.colors
    var selectedDuration by remember { mutableIntStateOf(preset.defaultDurationMinutes) }
    val previewLevels = remember(preset.id, selectedDuration) {
        preset.generateMinuteLevels(selectedDuration)
    }
    val accentBg = when (preset.category) {
        PresetCourseCategory.FAT_BURN -> colors.pastelLavender
        PresetCourseCategory.HIIT -> colors.pastelApricot
        PresetCourseCategory.CLIMB -> colors.pastelBlue
        PresetCourseCategory.STORY -> colors.apricotOrange.copy(alpha = 0.35f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = StepBeatRadii.Pill, color = accentBg) {
                    Text(
                        text = preset.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(preset.levelRangeLabel, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(preset.name, style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
            Text(preset.subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)

            Spacer(modifier = Modifier.height(12.dp))
            MiniCourseBarPreview(levels = previewLevels)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20, 30).forEach { mins ->
                        val active = mins == selectedDuration
                        Surface(
                            shape = StepBeatRadii.Pill,
                            color = if (active) colors.periwinkle else colors.subtleChipBg,
                            modifier = Modifier
                                .clip(StepBeatRadii.Pill)
                                .clickable { selectedDuration = mins },
                        ) {
                            Text(
                                text = "${mins}分",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkBlack,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable { onStart(selectedDuration) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("开始", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = StepBeatPalette.PureWhite,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCourseBarPreview(levels: List<Int>) {
    val colors = StepBeatTheme.colors
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp),
    ) {
        val w = size.width
        val h = size.height
        val count = levels.size.coerceAtLeast(1)
        val slotW = w / count
        val barW = (slotW * 0.62f).coerceIn(4f, 14f)
        val radius = CornerRadius(barW / 2f, barW / 2f)

        levels.forEachIndexed { idx, lvl ->
            val ratio = (lvl / 20f).coerceIn(0.18f, 1.0f)
            val barH = h * ratio
            val left = idx * slotW + (slotW - barW) / 2f
            val color: Color = if (lvl >= 12) colors.apricotOrange else colors.periwinkle
            drawRoundRect(
                color = color,
                topLeft = Offset(left, h - barH),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
        }
    }
}
