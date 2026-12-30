package com.stepbeat.app.ui.screens.stretch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlinx.coroutines.delay

private data class StretchStage(
    val title: String,
    val muscle: String,
    val durationSec: Int,
    val instruction: String,
    val voiceIntro: String,
    val accentColor: Color,
)

private val STRETCH_STAGES = listOf(
    StretchStage(
        title = "小腿腓肠肌拉伸",
        muscle = "拉长小腿后侧 · 告别硬块",
        durationSec = 60,
        instruction = "双手扶墙成前弓步，后腿伸直、脚跟稳稳压向地面，感受小腿肚温和拉伸。30 秒时自动提示换腿。",
        voiceIntro = "第一组，小腿腓肠肌拉伸。左腿在前成弓步，右脚跟压实地面，保持深呼吸",
        accentColor = StepBeatPalette.PastelMint,
    ),
    StretchStage(
        title = "比目鱼肌深层放松",
        muscle = "修饰脚踝与小腿下段线条",
        durationSec = 60,
        instruction = "保持弓步姿势，将后腿膝盖微微向下弯曲，重心微沉，深层拉长跟腱与比目鱼肌。30 秒时提示换腿。",
        voiceIntro = "第二组，比目鱼肌深层放松。微微弯曲后腿膝盖，感受脚踝上方深层舒展",
        accentColor = StepBeatPalette.PastelLavender,
    ),
    StretchStage(
        title = "大腿前侧股四头肌拉伸",
        muscle = "舒缓大腿酸胀 · 保护膝关节",
        durationSec = 60,
        instruction = "单手扶墙站稳，另一只手向后勾住同侧脚踝轻拉向臀部，双膝并拢、髋部微前推。30 秒时提示换腿。",
        voiceIntro = "最后一组，大腿前侧股四头肌拉伸。扶墙站稳，向后勾住脚踝轻拉向臀部",
        accentColor = StepBeatPalette.PastelBlue,
    ),
)

@Composable
fun PostWorkoutStretchScreen(
    onPlayChime: () -> Unit,
    onSpeak: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    var stageIndex by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(STRETCH_STAGES[0].durationSec) }
    var isRunning by remember { mutableStateOf(true) }
    var completed by remember { mutableStateOf(false) }

    val currentStage = STRETCH_STAGES[stageIndex]

    LaunchedEffect(stageIndex) {
        if (!completed) {
            onPlayChime()
            onSpeak(STRETCH_STAGES[stageIndex].voiceIntro)
        }
    }

    LaunchedEffect(isRunning, stageIndex, completed) {
        if (!isRunning || completed) return@LaunchedEffect
        while (remainingSec > 0 && isRunning) {
            delay(1_000L)
            remainingSec--
            if (remainingSec == 30) {
                onPlayChime()
                onSpeak("时间过半，请换另一侧腿继续拉伸")
            }
        }
        if (remainingSec == 0 && isRunning) {
            if (stageIndex < STRETCH_STAGES.lastIndex) {
                stageIndex++
                remainingSec = STRETCH_STAGES[stageIndex].durationSec
            } else {
                completed = true
                onPlayChime()
                onSpeak("太棒了，3分钟防粗小腿拉伸全部完成，双腿轻盈又放松！")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onFinish),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "返回",
                        tint = colors.inkBlack,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text(
                text = "练后 3 分钟防粗腿拉伸",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = colors.inkBlack,
            )
            Spacer(modifier = Modifier.size(44.dp))
        }

        if (completed) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.HeroCard,
                color = colors.pastelMint,
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.inkBlack,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("拉伸全部完成！", style = MaterialTheme.typography.headlineMedium, color = colors.inkBlack)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "小腿肌肉与膝周肌群已充分放松，明天醒来双腿更轻盈紧致。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onFinish),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "完成并返回",
                                style = MaterialTheme.typography.titleMedium,
                                color = StepBeatPalette.PureWhite,
                            )
                        }
                    }
                }
            }
        } else {
            // 中央倒计时进度环主卡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.HeroCard,
                color = currentStage.accentColor,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "第 ${stageIndex + 1} / ${STRETCH_STAGES.size} 组 · ${if (remainingSec > 30) "左侧" else "右侧"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Box(
                        modifier = Modifier.size(168.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val progress = remainingSec.toFloat() / currentStage.durationSec.toFloat()
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.65f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 16f, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = StepBeatPalette.InkBlack,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = 16f, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${remainingSec}s",
                                style = MaterialTheme.typography.displayMedium,
                                color = colors.inkBlack,
                            )
                            Text(
                                text = if (isRunning) "保持均匀呼吸" else "已暂停",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = currentStage.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkBlack,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentStage.muscle,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkBlack.copy(alpha = 0.72f),
                    )
                }
            }

            // 动作要领说明卡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("动作要领", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentStage.instruction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            // 底部控制双键
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 56.dp)
                        .clip(StepBeatRadii.Pill)
                        .clickable { isRunning = !isRunning },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = StepBeatPalette.PureWhite,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunning) "暂停拉伸" else "继续拉伸",
                            style = MaterialTheme.typography.titleSmall,
                            color = StepBeatPalette.PureWhite,
                        )
                    }
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.subtleChipBg,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            if (stageIndex < STRETCH_STAGES.lastIndex) {
                                stageIndex++
                                remainingSec = STRETCH_STAGES[stageIndex].durationSec
                            } else {
                                completed = true
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (stageIndex < STRETCH_STAGES.lastIndex) "下一组" else "完成",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkBlack,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = colors.inkBlack,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
