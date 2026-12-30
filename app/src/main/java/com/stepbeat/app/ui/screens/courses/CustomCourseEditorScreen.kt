package com.stepbeat.app.ui.screens.courses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.core.engine.LevelSpec
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlin.math.roundToInt

/**
 * 自定义课程拖拽编辑器：手指在圆角柱状图上直接点击或左右滑动即可实时绘制每分钟 Level (1-20)。
 */
@Composable
fun CustomCourseEditorScreen(
    onSave: (name: String, minuteLevels: List<Int>) -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    var courseName by remember { mutableStateOf("我的专属爬楼节奏") }
    var durationMinutes by remember { mutableIntStateOf(15) }
    val minuteLevels = remember {
        mutableStateListOf<Int>().apply {
            addAll(listOf(4, 6, 8, 10, 12, 8, 6, 10, 13, 14, 9, 7, 11, 8, 5))
        }
    }
    var activeBarIndex by remember { mutableIntStateOf(4) }

    fun resizeDuration(newMinutes: Int) {
        durationMinutes = newMinutes
        while (minuteLevels.size < newMinutes) {
            minuteLevels.add(minuteLevels.lastOrNull() ?: 6)
        }
        while (minuteLevels.size > newMinutes) {
            minuteLevels.removeAt(minuteLevels.lastIndex)
        }
        activeBarIndex = activeBarIndex.coerceIn(0, (minuteLevels.size - 1).coerceAtLeast(0))
    }

    fun applyTouchToBar(offset: Offset, width: Float, height: Float) {
        if (width <= 0f || height <= 0f || minuteLevels.isEmpty()) return
        val idx = ((offset.x / width) * minuteLevels.size).toInt().coerceIn(0, minuteLevels.lastIndex)
        val levelFraction = (1f - (offset.y / height)).coerceIn(0.05f, 1f)
        val newLevel = (levelFraction * 20f).roundToInt().coerceIn(LevelSpec.MIN_LEVEL, LevelSpec.MAX_LEVEL)
        minuteLevels[idx] = newLevel
        activeBarIndex = idx
    }

    val activeLevel = minuteLevels.getOrElse(activeBarIndex) { 8 }
    val activeSpec = LevelSpec.of(activeLevel)
    val estimatedSteps = minuteLevels.sumOf { LevelSpec.of(it).spm }
    val estimatedFloors = estimatedSteps / 18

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
                    .clickable(onClick = onBack),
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
                text = "自定义课程",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                color = colors.inkBlack,
            )

            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable { onSave(courseName, minuteLevels.toList()) },
            ) {
                Text(
                    text = "保存",
                    style = MaterialTheme.typography.labelLarge,
                    color = StepBeatPalette.PureWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }

        // 课程名称
        OutlinedTextField(
            value = courseName,
            onValueChange = { courseName = it },
            label = { Text("课程名称") },
            singleLine = true,
            shape = StepBeatRadii.MetricCard,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = StepBeatPalette.CardSurface,
                unfocusedContainerColor = StepBeatPalette.CardSurface,
                focusedBorderColor = colors.inkBlack,
                unfocusedBorderColor = colors.cardBorder,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        // 时长选择胶囊
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(5, 10, 15, 20, 30).forEach { mins ->
                val selected = durationMinutes == mins
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (selected) colors.inkBlack else colors.subtleChipBg,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable { resizeDuration(mins) },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${mins}分",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                        )
                    }
                }
            }
        }

        // 可拖拽圆角柱状图编辑卡
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "手指上下拖动设定每分钟强度",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkBlack,
                    )
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "第 ${activeBarIndex + 1} 分 · L${activeSpec.level} (${activeSpec.spm})",
                            style = MaterialTheme.typography.labelSmall,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .pointerInput(durationMinutes) {
                            detectTapGestures { pos ->
                                applyTouchToBar(pos, size.width.toFloat(), size.height.toFloat())
                            }
                        }
                        .pointerInput(durationMinutes) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                applyTouchToBar(change.position, size.width.toFloat(), size.height.toFloat())
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0.25f, 0.50f, 0.75f).forEach { frac ->
                        drawLine(
                            color = colors.cardBorder,
                            start = Offset(0f, h * frac),
                            end = Offset(w, h * frac),
                            strokeWidth = 2f,
                            pathEffect = dash,
                        )
                    }

                    val count = minuteLevels.size.coerceAtLeast(1)
                    val slotW = w / count
                    val barW = (slotW * 0.64f).coerceIn(8f, 28f)
                    val radius = CornerRadius(barW / 2f, barW / 2f)

                    minuteLevels.forEachIndexed { idx, lvl ->
                        val ratio = (lvl / 20f).coerceIn(0.10f, 1.0f)
                        val barH = h * ratio
                        val left = idx * slotW + (slotW - barW) / 2f
                        val barColor = when {
                            idx == activeBarIndex -> colors.inkBlack
                            lvl >= 12 -> colors.apricotOrange
                            else -> colors.periwinkle
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, h - barH),
                            size = Size(barW, barH),
                            cornerRadius = radius,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 快捷模板填充胶囊
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickTemplateChip("平缓燃脂", Modifier.weight(1f)) {
                        for (i in minuteLevels.indices) {
                            minuteLevels[i] = 5 + (i % 3)
                        }
                    }
                    QuickTemplateChip("波浪间歇", Modifier.weight(1f)) {
                        for (i in minuteLevels.indices) {
                            minuteLevels[i] = if (i % 2 == 0) 6 else 13
                        }
                    }
                    QuickTemplateChip("阶梯爬坡", Modifier.weight(1f)) {
                        for (i in minuteLevels.indices) {
                            val r = i.toFloat() / (minuteLevels.size - 1).coerceAtLeast(1)
                            minuteLevels[i] = (4 + r * 12).roundToInt().coerceIn(4, 16)
                        }
                    }
                }
            }
        }

        // 预估训练量马卡龙双卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = StepBeatRadii.MetricCard,
                color = colors.pastelLavender,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("预估攀登", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("约 $estimatedFloors 层", style = MaterialTheme.typography.titleLarge, color = colors.inkBlack)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = StepBeatRadii.MetricCard,
                color = colors.pastelBlue,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("峰值强度", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Level ${minuteLevels.maxOrNull() ?: 8}",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkBlack,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTemplateChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = StepBeatTheme.colors
    Surface(
        shape = StepBeatRadii.Pill,
        color = colors.subtleChipBg,
        modifier = modifier
            .clip(StepBeatRadii.Pill)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.inkBlack)
        }
    }
}
