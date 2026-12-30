package com.stepbeat.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.stepbeat.app.ui.motion.ExpressiveSprings
import com.stepbeat.app.ui.motion.KineticRollingIntText
import com.stepbeat.app.ui.motion.MilestoneStarBurst
import com.stepbeat.app.ui.motion.WavyProgressIndicator
import com.stepbeat.app.ui.motion.levelTemperatureColor
import com.stepbeat.app.ui.motion.rememberReducedMotion
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.domain.model.PacingMode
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
 * 图 1 底部导航栏（2026 M3 Expressive 液态磁吸黑胶囊 + 图标微演绎）：
 * 切换 Tab 时纯黑底座带物理弹簧丝滑滑移，选中图标附专属弹性微动效。
 */
@Composable
fun StepBeatBottomBar(
    currentTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    val tabs = BottomNavTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StepBeatPalette.CardSurface,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = colors.cardBorder)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                val slotWidth = maxWidth / tabs.size
                val pillOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMediumLow),
                    label = "dock_pill_offset",
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    // 丝滑滑移的纯黑液态胶囊底座（随大字体自适应行高）
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(colors.inkBlack),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    tabs.forEach { tab ->
                        val selected = tab == currentTab
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 0.96f,
                            animationSpec = ExpressiveSprings.BouncyFloat,
                            label = "tab_scale_${tab.route}",
                        )
                        val iconRotation by animateFloatAsState(
                            targetValue = when {
                                selected && tab == BottomNavTab.SETTINGS -> 60f
                                selected && tab == BottomNavTab.HISTORY -> -20f
                                else -> 0f
                            },
                            animationSpec = ExpressiveSprings.BouncyFloat,
                            label = "tab_rot_${tab.route}",
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) StepBeatPalette.PureWhite else colors.textSecondary,
                            animationSpec = tween(180),
                            label = "tab_color_${tab.route}",
                        )
                        val interaction = remember(tab) { MutableInteractionSource() }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                ) { onSelectTab(tab) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (tab == BottomNavTab.HOME && selected) Icons.Rounded.GraphicEq else tab.icon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                            rotationZ = iconRotation
                                        },
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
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
    pacingMode: PacingMode = PacingMode.METRONOME,
    beatPulseCount: Long,
    lastBeatWasFloorAccent: Boolean,
    bufferRemainingSeconds: Int,
    bufferTotalSeconds: Int = 45,
    upcomingShiftNotice: String? = null,
    onSkipBuffer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    val reducedMotion = rememberReducedMotion()
    val pulseProgress = remember { Animatable(0f) }
    val spmBumpScale = remember { Animatable(1f) }
    var floorBurstCounter by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    // 随强度档位平滑呼吸过渡的色温（热身蓝 → 燃脂紫 → 冲刺橘）
    val targetTempColor = remember(level) { levelTemperatureColor(level) }
    val animatedCardColor by animateColorAsState(
        targetValue = if (phase == WorkoutPhase.ELEVATOR_BUFFER) colors.periwinkle else targetTempColor,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "temp_card_color",
    )

    val auraShift = if (reducedMotion) {
        0.5f
    } else {
        val t = rememberInfiniteTransition(label = "aura_drift")
        val v by t.animateFloat(
            initialValue = 0.2f,
            targetValue = 0.8f,
            animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "aura_x",
        )
        v
    }

    LaunchedEffect(beatPulseCount) {
        if (beatPulseCount > 0L && phase == WorkoutPhase.RUNNING) {
            if (lastBeatWasFloorAccent) {
                floorBurstCounter++
            }
            if (!reducedMotion) {
                pulseProgress.snapTo(0f)
                spmBumpScale.snapTo(1.06f)
                kotlinx.coroutines.coroutineScope {
                    launch {
                        spmBumpScale.animateTo(1f, ExpressiveSprings.BouncyFloat)
                    }
                    launch {
                        pulseProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 216.dp)
            .clip(StepBeatRadii.HeroCard)
            .background(animatedCardColor),
    ) {
        // 流动柔光氛围层 + 同心圆白环 + 动态扩散脉冲环
        Canvas(modifier = Modifier.matchParentSize()) {
            val auraCenter = Offset(size.width * auraShift, size.height * 0.28f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                    center = auraCenter,
                    radius = size.maxDimension * 0.65f,
                ),
                radius = size.maxDimension * 0.65f,
                center = auraCenter,
            )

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

        // 整层里程碑星星粒子爆发
        MilestoneStarBurst(
            triggerKey = floorBurstCounter,
            modifier = Modifier.matchParentSize(),
        )

        // 左右两侧极简手绘黑白矢量线条装饰（随节拍微脉冲）
        DashboardStairsDecor(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(width = 74.dp, height = 112.dp)
                .graphicsLayer {
                    val s = 1f + (spmBumpScale.value - 1f) * 0.8f
                    scaleX = s
                    scaleY = s
                },
        )
        DashboardSoundwaveDecor(
            beatPulseCount = beatPulseCount,
            isRunning = phase == WorkoutPhase.RUNNING,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size(width = 78.dp, height = 112.dp),
        )

        // 中央内容区（随大号字体自动撑高，不截断文字）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部暖杏橘 LEVEL / 模式徽章
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.apricotOrange,
            ) {
                Text(
                    text = when {
                        phase == WorkoutPhase.ELEVATOR_BUFFER -> "乘梯缓冲中"
                        pacingMode == PacingMode.STEP_DRIVEN -> "👟 随步打拍 · L$level"
                        else -> "LEVEL $level"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkBlack,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }

            // 中央超大机械滚轮动态数字 + 节拍微脉冲
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    scaleX = spmBumpScale.value
                    scaleY = spmBumpScale.value
                },
            ) {
                KineticRollingIntText(
                    value = if (phase == WorkoutPhase.ELEVATOR_BUFFER) bufferRemainingSeconds else spm,
                    suffix = if (phase == WorkoutPhase.ELEVATOR_BUFFER) "s" else "",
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

            // 底部流动波浪进度条（乘梯缓冲）或纯白节拍提示胶囊
            if (phase == WorkoutPhase.ELEVATOR_BUFFER) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val bufRatio = (bufferRemainingSeconds.toFloat() / bufferTotalSeconds.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                    WavyProgressIndicator(
                        progress = bufRatio,
                        activeColor = colors.inkBlack,
                        trackColor = Color.White.copy(alpha = 0.65f),
                        strokeWidth = 5.dp,
                        waveAmplitude = 2.5.dp,
                        speedMultiplier = 1.1f,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier.clickable(onClick = onSkipBuffer),
                    ) {
                        Text(
                            text = "下楼完成 · 提前恢复 →",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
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
                                pacingMode == PacingMode.STEP_DRIVEN -> "迈步即打拍 · 爬一阶响一声"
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
 * 长按蓄力环胶囊按钮（0.7s 长按暂停 / 1.5s 防误触解锁）：
 * 手指按住时边缘进度环实时收紧，伴随渐快轻微哒哒触觉反馈，不看屏幕也能盲操感知进度。
 */
@Composable
fun HoldToConfirmPill(
    label: String,
    holdDurationMs: Int,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    backgroundColor: Color = StepBeatPalette.CardSurface,
    progressColor: Color = StepBeatPalette.InkBlack,
    contentColor: Color = StepBeatPalette.InkBlack,
    borderColor: Color? = StepBeatPalette.CardStroke,
    enabled: Boolean = true,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .clip(StepBeatRadii.Pill)
            .pointerInput(enabled, holdDurationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        var completed = false
                        val tickJob: Job = scope.launch {
                            var step = 0
                            while (!completed) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val interval = (220L - step * 30L).coerceAtLeast(80L)
                                delay(interval)
                                step++
                            }
                        }
                        val animJob: Job = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = holdDurationMs, easing = LinearEasing),
                            )
                            completed = true
                            tickJob.cancel()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirmed()
                            progress.snapTo(0f)
                        }
                        tryAwaitRelease()
                        if (!completed) {
                            animJob.cancel()
                            tickJob.cancel()
                            scope.launch { progress.animateTo(0f, ExpressiveSprings.QuickFloat) }
                        }
                    },
                )
            },
        shape = StepBeatRadii.Pill,
        color = backgroundColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (progress.value > 0f) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val p = progress.value
                    // 内部柔和蓄力填充
                    drawRoundRect(
                        color = progressColor.copy(alpha = 0.14f + 0.22f * p),
                        topLeft = Offset.Zero,
                        size = Size(size.width * p, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    // 边缘蓄力收紧环
                    val ringW = 4.5f + 3f * p
                    drawRoundRect(
                        color = progressColor.copy(alpha = 0.85f),
                        topLeft = Offset(ringW / 2f, ringW / 2f),
                        size = Size(size.width - ringW, size.height - ringW),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        style = Stroke(width = ringW),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
