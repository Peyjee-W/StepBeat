package com.stepbeat.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

private data class CoachStepSpec(
    val title: String,
    val description: String,
    val holeTopFraction: Float,
    val holeHeightFraction: Float,
    val holeLeftFraction: Float,
    val holeWidthFraction: Float,
    val tooltipBelow: Boolean,
)

private val WORKOUT_COACH_STEPS = listOf(
    CoachStepSpec(
        title = "① 实时强度曲线与场地状态",
        description = "这里实时记录你每分钟的 Level 强度柱，当前分钟纯黑高亮；顶部可一键开启防误触锁。",
        holeTopFraction = 0.13f,
        holeHeightFraction = 0.17f,
        holeLeftFraction = 0.04f,
        holeWidthFraction = 0.92f,
        tooltipBelow = true,
    ),
    CoachStepSpec(
        title = "② 气喘手抖也能盲操的升降档双键",
        description = "左侧暖杏橘「降速 -」、右侧纯黑「加速 +」，超大胶囊防误触，也可在设置里开启蓝牙耳机切歌键盲操。",
        holeTopFraction = 0.77f,
        holeHeightFraction = 0.11f,
        holeLeftFraction = 0.04f,
        holeWidthFraction = 0.92f,
        tooltipBelow = false,
    ),
    CoachStepSpec(
        title = "③ 楼梯间神器：乘梯缓冲",
        description = "爬到顶楼坐电梯下楼时点此暂停计步与滴声（本机带气压计时还会自动识别乘梯），下楼后无缝续练！",
        holeTopFraction = 0.89f,
        holeHeightFraction = 0.08f,
        holeLeftFraction = 0.04f,
        holeWidthFraction = 0.42f,
        tooltipBelow = false,
    ),
)

/**
 * 运动仪表盘 3 步「聚光灯气泡微引导」（BlendMode.Clear 挖孔 + 呼吸高亮描边）
 */
@Composable
fun WorkoutCoachMarkOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    var stepIdx by remember { mutableIntStateOf(0) }
    val current = WORKOUT_COACH_STEPS[stepIdx]

    val infinite = rememberInfiniteTransition(label = "coach_breath")
    val breathAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "breath",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        // 半透明暗色遮罩 + BlendMode.Clear 聚光灯挖孔 + 呼吸白边
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.66f))

            val holeTopLeft = Offset(size.width * current.holeLeftFraction, size.height * current.holeTopFraction)
            val holeSize = Size(size.width * current.holeWidthFraction, size.height * current.holeHeightFraction)
            val corner = CornerRadius(48f, 48f)

            drawRoundRect(
                color = Color.Transparent,
                topLeft = holeTopLeft,
                size = holeSize,
                cornerRadius = corner,
                blendMode = BlendMode.Clear,
            )
            drawRoundRect(
                color = StepBeatPalette.Periwinkle.copy(alpha = breathAlpha),
                topLeft = holeTopLeft,
                size = holeSize,
                cornerRadius = corner,
                style = Stroke(width = 7f),
            )
        }

        // 纯白圆角引导气泡卡片
        Surface(
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            modifier = Modifier
                .align(if (current.tooltipBelow) Alignment.Center else Alignment.TopCenter)
                .padding(
                    top = if (current.tooltipBelow) 0.dp else 180.dp,
                    start = 24.dp,
                    end = 24.dp,
                )
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkBlack,
                    )
                    Text(
                        text = "${stepIdx + 1}/${WORKOUT_COACH_STEPS.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = current.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable {
                                if (stepIdx < WORKOUT_COACH_STEPS.lastIndex) {
                                    stepIdx++
                                } else {
                                    onFinished()
                                }
                            },
                    ) {
                        Text(
                            text = if (stepIdx < WORKOUT_COACH_STEPS.lastIndex) "下一步 →" else "我知道了",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
