package com.stepbeat.app.ui.screens.workout

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.graphicsLayer
import com.stepbeat.app.ui.motion.rememberReducedMotion
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.core.engine.LevelSpec
import com.stepbeat.app.data.network.CoClimbRoomState
import com.stepbeat.app.domain.model.PacingMode
import com.stepbeat.app.domain.model.WorkoutPhase
import com.stepbeat.app.domain.model.WorkoutSessionState
import com.stepbeat.app.ui.components.HoldToConfirmPill
import com.stepbeat.app.ui.components.IntensityCurveCard
import com.stepbeat.app.ui.components.MetronomePulseCard
import com.stepbeat.app.ui.components.WorkoutCoachMarkOverlay
import com.stepbeat.app.ui.illustrations.FlameLineIcon
import com.stepbeat.app.ui.illustrations.FootprintsLineIcon
import com.stepbeat.app.ui.illustrations.MountainLineIcon
import com.stepbeat.app.ui.illustrations.StairsUpLineIcon
import com.stepbeat.app.ui.motion.ExpressiveSprings
import com.stepbeat.app.ui.motion.KineticRollingIntText
import com.stepbeat.app.ui.motion.squishyPress
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

@Composable
fun WorkoutScreen(
    state: WorkoutSessionState,
    keepScreenOn: Boolean,
    bluetoothBlindControlEnabled: Boolean,
    showCoachMarks: Boolean,
    coClimbRoom: CoClimbRoomState = CoClimbRoomState(),
    onPatBuddy: (Long) -> Unit = {},
    onDismissCoachMarks: () -> Unit,
    onToggleBluetoothBlindControl: (Boolean) -> Unit,
    onSelectPacingMode: (PacingMode) -> Unit = {},
    onManualStep: () -> Unit = {},
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onStartBuffer: () -> Unit,
    onSkipBuffer: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCycleTimbre: () -> Unit,
    onToggleZone2Cruise: (Boolean) -> Unit,
    onToggleTouchLock: (Boolean) -> Unit,
    onFinishAndExit: () -> Unit,
    onMinimizeToHome: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val context = LocalContext.current
    var showFinishDialog by remember { mutableStateOf(false) }

    // 运动页屏幕常亮控制
    DisposableEffect(keepScreenOn) {
        val window = (context as? Activity)?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 顶部栏：模式胶囊 + 大号计时器 + 防误触锁
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.subtleChipBg,
                    modifier = Modifier.clickable(onClick = onMinimizeToHome),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stairs,
                            contentDescription = null,
                            tint = colors.inkBlack,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.modeName,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.formattedTime,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.inkBlack,
                    )
                    Text(
                        text = when (state.phase) {
                            WorkoutPhase.PAUSED -> "已暂停"
                            WorkoutPhase.ELEVATOR_BUFFER -> "乘梯缓冲"
                            else -> "运动计时"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = StepBeatPalette.CardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.clickable { onToggleTouchLock(true) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "开启防误触锁",
                            tint = colors.inkBlack,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "防误触锁",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                        )
                    }
                }
            }

            // 1.2 运动中随时无缝切换「🎵 听节拍爬楼」与「👟 爬一阶打一拍」
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PacingMode.entries.forEach { mode ->
                    val active = state.pacingMode == mode
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (active) colors.inkBlack else StepBeatPalette.CardSurface,
                        border = if (active) null else BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable { onSelectPacingMode(mode) },
                    ) {
                        Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (mode == PacingMode.METRONOME) "🎵 听节拍爬楼" else "👟 爬一阶打一拍",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) StepBeatPalette.PureWhite else colors.inkBlack,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 1.4 实时共爬房间迷你进度条（2-6 人，点击搭子头像发送「拍一拍加油」）
            if (coClimbRoom.isInRoom) {
                Surface(
                    shape = StepBeatRadii.MetricCard,
                    color = colors.pastelLavender,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "🔥 共爬房 ${coClimbRoom.roomCode}（${if (coClimbRoom.connected) "在线 ${coClimbRoom.members.size} 人 · 点搭子拍一拍" else "离线续练中，联网自动同步"}）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkBlack,
                        )
                        if (coClimbRoom.members.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                coClimbRoom.members.forEach { m ->
                                    Surface(
                                        shape = StepBeatRadii.Pill,
                                        color = StepBeatPalette.CardSurface,
                                        modifier = Modifier
                                            .clip(StepBeatRadii.Pill)
                                            .clickable { onPatBuddy(m.userId) },
                                    ) {
                                        Text(
                                            text = "👏 ${m.nickname} · ${m.floors}层 (${m.spm})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkBlack,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1.5 常驻单行状态胶囊栏（心率 / 耳机盲操 / 影子竞速 / 实测步频，常驻不引起页面上下跳动）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.liveHeartRateBpm != null) {
                    val bpm = state.liveHeartRateBpm.coerceIn(50, 200)
                    val reduced = rememberReducedMotion()
                    val heartScale = if (reduced) {
                        1f
                    } else {
                        val halfBeatMs = (30_000 / bpm).coerceIn(150, 600)
                        val t = rememberInfiniteTransition(label = "hr_pulse_$bpm")
                        val s by t.animateFloat(
                            initialValue = 0.92f,
                            targetValue = 1.20f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(halfBeatMs, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "hr_scale",
                        )
                        s
                    }
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (state.zone2CruiseActive) colors.inkBlack else colors.pastelLavender,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable { onToggleZone2Cruise(!state.zone2CruiseActive) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "❤️",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = heartScale
                                    scaleY = heartScale
                                },
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$bpm BPM${if (state.zone2CruiseActive) " · Zone2" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.zone2CruiseActive) StepBeatPalette.PureWhite else colors.inkBlack,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (bluetoothBlindControlEnabled) colors.inkBlack else colors.subtleChipBg,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable { onToggleBluetoothBlindControl(!bluetoothBlindControlEnabled) },
                ) {
                    Text(
                        text = if (bluetoothBlindControlEnabled) "🎧 耳机盲操开" else "🎧 耳机盲操关",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bluetoothBlindControlEnabled) StepBeatPalette.PureWhite else colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                if (state.ghostModeEnabled) {
                    val delta = state.ghostStepDelta
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (delta >= 0) colors.pastelMint else colors.pastelApricot,
                    ) {
                        Text(
                            text = if (delta >= 0) "👻 领先 +${delta} 步" else "👻 落后 ${delta} 步",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkBlack,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                if (state.zombieChaseRemainingSeconds > 0) {
                    Surface(shape = StepBeatRadii.Pill, color = colors.apricotOrange) {
                        Text(
                            text = "🧟 冲刺 ${state.zombieChaseRemainingSeconds}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkBlack,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                } else {
                    Surface(shape = StepBeatRadii.Pill, color = colors.subtleChipBg) {
                        Text(
                            text = if (state.actualSpm > 0) "📡 实测 ${state.actualSpm} SPM" else "📡 姿态传感就绪",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // 2. 顶部圆角柱状强度曲线
            IntensityCurveCard(
                minuteLevels = state.minuteLevels,
                plannedMinuteLevels = state.plannedMinuteLevels,
                currentMinuteIndex = state.currentMinuteIndex,
            )

            // 3. 中央随强度呼吸色温的节拍同心圆脉冲卡
            MetronomePulseCard(
                level = state.currentLevel,
                spm = state.currentSpm,
                phase = state.phase,
                pacingMode = state.pacingMode,
                beatPulseCount = state.beatPulseCount,
                lastBeatWasFloorAccent = state.lastBeatWasFloorAccent,
                bufferRemainingSeconds = state.bufferRemainingSeconds,
                bufferTotalSeconds = state.bufferTotalSeconds,
                upcomingShiftNotice = state.upcomingShiftNotice,
                onSkipBuffer = onSkipBuffer,
            )

            // 4. 2×2 马卡龙浅色数据小卡（机械滚轮动态数字）
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricMacaronCard(
                        title = "已爬楼层",
                        value = "${state.completedFloors}",
                        intValue = state.completedFloors,
                        unit = "层",
                        backgroundColor = colors.pastelLavender,
                        icon = { StairsUpLineIcon(modifier = Modifier.size(28.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                    MetricMacaronCard(
                        title = "总台阶数",
                        value = "${state.totalSteps}",
                        intValue = state.totalSteps,
                        unit = "步",
                        backgroundColor = colors.pastelBlue,
                        icon = { FootprintsLineIcon(modifier = Modifier.size(28.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricMacaronCard(
                        title = "累计高度",
                        value = "%.1f".format(state.elevationMeters),
                        unit = "m",
                        backgroundColor = colors.pastelMint,
                        icon = { MountainLineIcon(modifier = Modifier.size(28.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                    MetricMacaronCard(
                        title = "消耗热量",
                        value = "${state.caloriesKcal.toInt()}",
                        intValue = state.caloriesKcal.toInt(),
                        unit = "kcal",
                        backgroundColor = colors.pastelApricot,
                        icon = { FlameLineIcon(modifier = Modifier.size(28.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 5. 底部超大果冻挤压双键：跟拍模式显示「降速 - / 加速 +」，随步模式显示「记一阶 +1 / 切回跟拍」
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val isStepDriven = state.pacingMode == PacingMode.STEP_DRIVEN
                val canStepDown = isStepDriven || state.currentLevel > LevelSpec.MIN_LEVEL
                val canStepUp = isStepDriven || state.currentLevel < LevelSpec.MAX_LEVEL
                val downInteraction = remember { MutableInteractionSource() }
                val upInteraction = remember { MutableInteractionSource() }
                val downPressed by downInteraction.collectIsPressedAsState()
                val upPressed by upInteraction.collectIsPressedAsState()
                val downWeight by animateFloatAsState(
                    targetValue = when {
                        downPressed -> 1.12f
                        upPressed -> 0.90f
                        else -> 1f
                    },
                    animationSpec = ExpressiveSprings.BouncyFloat,
                    label = "down_w",
                )
                val upWeight by animateFloatAsState(
                    targetValue = when {
                        upPressed -> 1.12f
                        downPressed -> 0.90f
                        else -> 1f
                    },
                    animationSpec = ExpressiveSprings.BouncyFloat,
                    label = "up_w",
                )

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (canStepDown) colors.apricotOrange else colors.apricotOrange.copy(alpha = 0.45f),
                    modifier = Modifier
                        .weight(downWeight)
                        .heightIn(min = 70.dp)
                        .squishyPress(downInteraction, pressedScale = 0.95f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(
                            interactionSource = downInteraction,
                            indication = null,
                            enabled = canStepDown,
                            onClick = { if (isStepDriven) onManualStep() else onStepDown() },
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (isStepDriven) "记一阶 +1" else "降速 -",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = colors.inkBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isStepDriven) {
                                "每步感应 · 也可点按"
                            } else if (canStepDown) {
                                "Level ${state.currentLevel - 1}"
                            } else {
                                "已达最低"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (canStepUp) colors.inkBlack else colors.inkBlack.copy(alpha = 0.45f),
                    modifier = Modifier
                        .weight(upWeight)
                        .heightIn(min = 70.dp)
                        .squishyPress(upInteraction, pressedScale = 0.95f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(
                            interactionSource = upInteraction,
                            indication = null,
                            enabled = canStepUp,
                            onClick = { if (isStepDriven) onSelectPacingMode(PacingMode.METRONOME) else onStepUp() },
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (isStepDriven) "切回跟拍" else "加速 +",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = StepBeatPalette.PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isStepDriven) {
                                "Level ${state.currentLevel} 固定节拍"
                            } else if (canStepUp) {
                                "Level ${state.currentLevel + 1}"
                            } else {
                                "已达最高"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = StepBeatPalette.PureWhite.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 6. 最下方三枚辅助胶囊：「乘梯缓冲」「长按暂停 / 继续与结束」「音效切换」
            if (state.phase == WorkoutPhase.PAUSED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 46.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onResume),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = StepBeatPalette.PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "继续爬楼",
                                style = MaterialTheme.typography.labelLarge,
                                color = StepBeatPalette.PureWhite,
                            )
                        }
                    }

                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.pastelApricot,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable { showFinishDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = colors.inkBlack,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "结束训练",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkBlack,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 乘梯缓冲胶囊（浅紫）
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.pastelLavender,
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 44.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable {
                                if (state.phase == WorkoutPhase.ELEVATOR_BUFFER) {
                                    onSkipBuffer()
                                } else {
                                    onStartBuffer()
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircleOutline,
                                contentDescription = null,
                                tint = colors.inkBlack,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (state.phase == WorkoutPhase.ELEVATOR_BUFFER) {
                                    "剩余 ${state.bufferRemainingSeconds}s"
                                } else {
                                    "乘梯缓冲 ${state.bufferTotalSeconds}s"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = colors.inkBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // 长按暂停（防气喘误触）
                    HoldToConfirmPill(
                        label = "长按暂停",
                        holdDurationMs = 700,
                        onConfirmed = onPause,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colors.inkBlack,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        modifier = Modifier.weight(0.95f),
                    )

                    // 音效切换胶囊
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = StepBeatPalette.CardSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .weight(0.95f)
                            .heightIn(min = 44.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onCycleTimbre),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "切换节拍音色",
                                tint = colors.inkBlack,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.soundTimbre.shortLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = colors.inkBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 悬浮智能传感提醒浮层（下楼护膝 / 拐弯平地 / 丧尸追逐 / 降档提示），完全脱离垂直布局流，彻底避免界面上下抖动
        var lastBannerText by remember { mutableStateOf("") }
        if (!state.smartAlertBanner.isNullOrBlank()) {
            lastBannerText = state.smartAlertBanner
        }
        AnimatedVisibility(
            visible = !state.smartAlertBanner.isNullOrBlank() && !state.touchLocked,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut(tween(220)) + slideOutVertically(targetOffsetY = { -it / 2 }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 18.dp, end = 18.dp),
        ) {
            Surface(
                shape = StepBeatRadii.MetricCard,
                color = if (state.zombieChaseRemainingSeconds > 0) colors.apricotOrange else colors.pastelApricot,
                border = BorderStroke(1.dp, colors.inkBlack.copy(alpha = 0.14f)),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = lastBannerText,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkBlack,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        // 防误触全屏透明遮罩（需长按 1.5 秒解锁）
        if (state.touchLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 44.dp, start = 28.dp, end = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = StepBeatRadii.StandardCard,
                        color = StepBeatPalette.CardSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "防误触锁已开启",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkBlack,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "节拍持续运行中 · 揣兜无忧",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            HoldToConfirmPill(
                                label = "长按 1.5 秒解锁屏幕",
                                holdDurationMs = 1500,
                                onConfirmed = { onToggleTouchLock(false) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        tint = StepBeatPalette.PureWhite,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                backgroundColor = colors.inkBlack,
                                progressColor = colors.apricotOrange,
                                contentColor = StepBeatPalette.PureWhite,
                                borderColor = null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        // 首次进入运动页 3 步聚光灯微引导遮罩
        if (showCoachMarks && !state.touchLocked) {
            WorkoutCoachMarkOverlay(onFinished = onDismissCoachMarks)
        }
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = StepBeatPalette.CardSurface,
            shape = StepBeatRadii.StandardCard,
            title = {
                Text(
                    text = "结束本次爬楼？",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack,
                )
            },
            text = {
                Text(
                    text = "本次已攀登 ${state.completedFloors} 层（${state.totalSteps} 步，${"%.1f".format(state.elevationMeters)} m），结束将停止前台节拍服务。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier.clickable {
                        showFinishDialog = false
                        onFinishAndExit()
                    },
                ) {
                    Text(
                        text = "确认结束",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text(text = "继续练", color = colors.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun MetricMacaronCard(
    title: String,
    value: String,
    unit: String,
    backgroundColor: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    intValue: Int? = null,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = modifier.heightIn(min = 74.dp),
        shape = StepBeatRadii.MetricCard,
        color = backgroundColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    if (intValue != null) {
                        KineticRollingIntText(
                            value = intValue,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkBlack,
                        )
                    } else {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkBlack,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkBlack,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
        }
    }
}
