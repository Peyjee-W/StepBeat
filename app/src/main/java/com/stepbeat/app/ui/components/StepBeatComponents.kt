package com.stepbeat.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.domain.model.WorkoutPhase
import com.stepbeat.app.ui.illustrations.DashboardSoundwaveDecor
import com.stepbeat.app.ui.illustrations.DashboardStairsDecor
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class BottomNavTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "首页", Icons.Outlined.Home),
    COURSES("courses", "课程", Icons.Outlined.CalendarToday),
    HISTORY("history", "记录", Icons.Outlined.History),
    SETTINGS("settings", "设置", Icons.Outlined.Settings),
}

/**
 * 图 1 底部导航栏：纯白底 + 顶部细线 + 选中项纯黑椭圆胶囊高亮
 */
@Composable
fun StepBeatBottomBar(
    currentTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StepBeatPalette.CardSurface,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = colors.cardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .background(colors.inkBlack)
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (tab == BottomNavTab.HOME) Icons.Rounded.GraphicEq else tab.icon,
                                    contentDescription = tab.label,
                                    tint = StepBeatPalette.PureWhite,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StepBeatPalette.PureWhite,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 图 2 顶部极简圆角柱状强度曲线：
 * - 当前分钟柱高亮纯黑 #111111 并附悬浮纯黑气泡标签「第 X 分钟」
 */
@Composable
fun IntensityCurveCard(
    minuteLevels: List<Int>,
    plannedMinuteLevels: List<Int>? = null,
    currentMinuteIndex: Int,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    val windowSlots = plannedMinuteLevels?.size?.coerceIn(10, 30) ?: 30
    val startMinute = ((currentMinuteIndex / windowSlots) * windowSlots)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "强度曲线 (Level)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkBlack,
                )
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                ) {
                    Text(
                        text = "第 ${currentMinuteIndex + 1} 分钟",
                        style = MaterialTheme.typography.labelMedium,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
            ) {
                val w = size.width
                val h = size.height
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(0.25f, 0.55f, 0.85f).forEach { frac ->
                    drawLine(
                        color = colors.cardBorder,
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 2f,
                        pathEffect = dashEffect,
                    )
                }

                val slotWidth = w / windowSlots
                val barWidth = (slotWidth * 0.58f).coerceAtLeast(5f)
                val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

                for (i in 0 until windowSlots) {
                    val globalMin = startMinute + i
                    val recordedLevel = minuteLevels.getOrNull(globalMin)
                    val plannedLevel = plannedMinuteLevels?.getOrNull(globalMin)
                    val isCurrent = globalMin == currentMinuteIndex
                    val displayLevel = recordedLevel ?: plannedLevel ?: (4 + ((i * 3) % 5))
                    val normalized = (displayLevel / 20f).coerceIn(0.18f, 1.0f)
                    val barHeight = h * normalized
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f
                    val top = h - barHeight

                    val barColor = when {
                        isCurrent -> colors.inkBlack
                        recordedLevel != null -> colors.periwinkle
                        plannedLevel != null && plannedLevel >= 12 -> colors.apricotOrange.copy(alpha = 0.55f)
                        plannedLevel != null -> colors.periwinkle.copy(alpha = 0.45f)
                        else -> colors.chartBarInactive
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = barRadius,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(5, 10, 15, 20, 25, 30).forEach { tick ->
                    Text(
                        text = "${startMinute + tick}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                }
            }
        }
    }
}

/**
 * 图 2 中央长春花蓝节拍核心卡：
 * - 同心圆白环随每次「滴」声平滑向外脉冲扩散
 * - 乘梯缓冲时平滑切换为倒计时态，附「提前恢复」一键跳过
 */
@Composable
fun MetronomePulseCard(
    level: Int,
    spm: Int,
    phase: WorkoutPhase,
    beatPulseCount: Long,
    lastBeatWasFloorAccent: Boolean,
    bufferRemainingSeconds: Int,
    upcomingShiftNotice: String? = null,
    onSkipBuffer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    val pulseProgress = remember { Animatable(0f) }

    LaunchedEffect(beatPulseCount) {
        if (beatPulseCount > 0L && phase == WorkoutPhase.RUNNING) {
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(StepBeatRadii.HeroCard)
            .background(colors.periwinkle),
    ) {
        // 同心圆白环 + 动态扩散脉冲环
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.34f

            // 静态柔和同心白环
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = baseRadius * 1.62f,
                center = center,
                style = Stroke(width = 7f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.36f),
                radius = baseRadius * 1.28f,
                center = center,
                style = Stroke(width = 8f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = baseRadius * 0.96f,
                center = center,
                style = Stroke(width = 9f),
            )

            // 节拍触发时的向外扩散光环
            if (phase == WorkoutPhase.RUNNING && pulseProgress.value > 0f && pulseProgress.value < 1f) {
                val p = pulseProgress.value
                val expandedRadius = baseRadius * (0.96f + p * 0.85f)
                val ringAlpha = (1f - p) * if (lastBeatWasFloorAccent) 0.95f else 0.70f
                val ringColor = if (lastBeatWasFloorAccent) colors.apricotOrange else Color.White
                drawCircle(
                    color = ringColor.copy(alpha = ringAlpha),
                    radius = expandedRadius,
                    center = center,
                    style = Stroke(width = if (lastBeatWasFloorAccent) 12f else 8f),
                )
            }
        }

        // 左右两侧极简手绘黑白矢量线条装饰
        DashboardStairsDecor(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(width = 74.dp, height = 112.dp),
        )
        DashboardSoundwaveDecor(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size(width = 78.dp, height = 112.dp),
        )

        // 中央内容区
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部暖杏橘 LEVEL 徽章
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.apricotOrange,
            ) {
                Text(
                    text = if (phase == WorkoutPhase.ELEVATOR_BUFFER) "乘梯缓冲中" else "LEVEL $level",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkBlack,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }

            // 中央超大数字（SPM 或 缓冲倒计时）
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (phase == WorkoutPhase.ELEVATOR_BUFFER) "${bufferRemainingSeconds}s" else "$spm",
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.inkBlack,
                )
                Text(
                    text = when (phase) {
                        WorkoutPhase.ELEVATOR_BUFFER -> "暂停计步 · 自动续练"
                        WorkoutPhase.PAUSED -> "已暂停"
                        else -> "SPM"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack.copy(alpha = 0.85f),
                )
            }

            // 底部纯白提示胶囊
            if (phase == WorkoutPhase.ELEVATOR_BUFFER) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier.clickable(onClick = onSkipBuffer),
                ) {
                    Text(
                        text = "下楼完成 · 提前恢复 →",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            } else {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = StepBeatPalette.PureWhite,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = colors.inkBlack,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                upcomingShiftNotice != null -> upcomingShiftNotice
                                lastBeatWasFloorAccent && phase == WorkoutPhase.RUNNING -> "叮咚！完成 1 层楼"
                                else -> "滴！每迈一步 听一声节奏"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 长按确认胶囊按钮（支持 0.8s 长按暂停 / 1.5s 防误触解锁），附实时填充进度条反馈
 */
@Composable
fun HoldToConfirmPill(
    label: String,
    holdDurationMs: Int,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    backgroundColor: Color = StepBeatPalette.CardSurface,
    progressColor: Color = StepBeatPalette.InkBlack.copy(alpha = 0.14f),
    contentColor: Color = StepBeatPalette.InkBlack,
    borderColor: Color? = StepBeatPalette.CardStroke,
    enabled: Boolean = true,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Surface(
        modifier = modifier
            .clip(StepBeatRadii.Pill)
            .pointerInput(enabled, holdDurationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        var completed = false
                        val animJob: Job = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = holdDurationMs, easing = LinearEasing),
                            )
                            completed = true
                            onConfirmed()
                            progress.snapTo(0f)
                        }
                        tryAwaitRelease()
                        if (!completed) {
                            animJob.cancel()
                            scope.launch { progress.animateTo(0f, tween(150)) }
                        }
                    },
                )
            },
        shape = StepBeatRadii.Pill,
        color = backgroundColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Box(
            modifier = Modifier.height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (progress.value > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.CenterStart)
                        .background(progressColor.copy(alpha = (0.18f + 0.35f * progress.value))),
                )
            }
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}
