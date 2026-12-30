package com.stepbeat.app.ui.screens.buildings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stepbeat.app.core.location.BuildingLocationHelper
import com.stepbeat.app.core.location.CurrentPlaceSnapshot
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

/**
 * 运动前智能选址确认抽屉（150m 地理围栏 / Wi-Fi SSID 自动匹配）：
 * - 已匹配楼栋：高亮显示自定义名称与台阶参数，支持一键切换其他楼栋并确认开练；
 * - 陌生新地点：支持「+ 一键存为当前位置」自动写入坐标，或「暂不记录位置，直接开爬」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreWorkoutLocationSheet(
    buildings: List<BuildingProfileEntity>,
    matchedBuilding: BuildingProfileEntity?,
    currentPlace: CurrentPlaceSnapshot,
    isLocating: Boolean,
    onConfirmWithBuilding: (BuildingProfileEntity) -> Unit,
    onSaveNewAndStart: (customName: String, stepsPerFloor: Int, place: CurrentPlaceSnapshot) -> Unit,
    onStartWithoutLocation: () -> Unit,
    onManageBuildings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedBuilding by remember(matchedBuilding, buildings) {
        mutableStateOf(matchedBuilding ?: buildings.firstOrNull { it.isDefault } ?: buildings.firstOrNull())
    }
    var creatingNew by remember { mutableStateOf(false) }
    var newName by remember(currentPlace.suggestedName) {
        mutableStateOf(currentPlace.suggestedName ?: "")
    }
    var newSteps by remember { mutableStateOf("18") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StepBeatPalette.CardSurface,
        shape = StepBeatRadii.HeroCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("确认本次爬楼地点", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.subtleChipBg,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            onDismiss()
                            onManageBuildings()
                        },
                ) {
                    Text(
                        text = "编辑/管理 →",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
            }

            // 顶部智能匹配状态马卡龙卡
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = if (matchedBuilding != null) colors.periwinkle else colors.pastelApricot,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val headline = when {
                        isLocating -> "📍 正在识别当前楼梯间位置..."
                        matchedBuilding != null -> "📍 当前位置：「${matchedBuilding.name}」（${matchedBuilding.stepsPerFloor}阶/层）"
                        else -> "📍 发现新楼梯间"
                    }
                    Text(headline, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                    Spacer(modifier = Modifier.height(4.dp))
                    val sub = when {
                        matchedBuilding != null -> "已按 150m 围栏 / Wi-Fi 自动匹配，可直接开练或切换下方其他楼栋"
                        currentPlace.hasCoordinates -> "已获取当前坐标 ${BuildingLocationHelper.formatCoordinates(currentPlace.latitude!!, currentPlace.longitude!!)}，可一键存为新楼栋"
                        else -> "可选择下方已有楼栋，或暂不记录位置直接开爬"
                    }
                    Text(sub, style = MaterialTheme.typography.labelMedium, color = colors.inkBlack.copy(alpha = 0.78f))
                }
            }

            // 横向已有楼栋胶囊快捷切换
            if (buildings.isNotEmpty() && !creatingNew) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    buildings.forEach { b ->
                        val active = selectedBuilding?.id == b.id
                        Surface(
                            shape = StepBeatRadii.Pill,
                            color = if (active) colors.inkBlack else colors.subtleChipBg,
                            modifier = Modifier
                                .widthIn(max = 220.dp)
                                .clip(StepBeatRadii.Pill)
                                .clickable { selectedBuilding = b },
                        ) {
                            Text(
                                text = "${b.name} (${b.stepsPerFloor}阶)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) StepBeatPalette.PureWhite else colors.inkBlack,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            // 新地点一键保存表单
            if (creatingNew) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = StepBeatRadii.MetricCard,
                    color = colors.canvas,
                    border = BorderStroke(1.dp, colors.cardBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("自定义楼栋名称（如：公司B座、家）") },
                            singleLine = true,
                            shape = StepBeatRadii.MetricCard,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newSteps,
                            onValueChange = { newSteps = it.filter(Char::isDigit) },
                            label = { Text("每层台阶数（默认 18 阶）") },
                            singleLine = true,
                            shape = StepBeatRadii.MetricCard,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable { creatingNew = false },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("返回", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                        }
                    }
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(50.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable {
                                onSaveNewAndStart(
                                    newName.trim().ifBlank { "新楼梯间" },
                                    (newSteps.toIntOrNull() ?: 18).coerceIn(10, 30),
                                    currentPlace,
                                )
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("保存并立即开练", style = MaterialTheme.typography.titleSmall, color = StepBeatPalette.PureWhite)
                        }
                    }
                }
            } else {
                // 未匹配时显示「+ 一键存为当前位置」
                if (matchedBuilding == null) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.pastelLavender,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable { creatingNew = true },
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text("+ 一键存为当前位置", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // 主操作按钮：确认开练
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            val chosen = selectedBuilding
                            if (chosen != null) {
                                onConfirmWithBuilding(chosen)
                            } else {
                                onStartWithoutLocation()
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = selectedBuilding?.let { "确认开练 · ${it.name}" } ?: "确认开练",
                            style = MaterialTheme.typography.titleMedium,
                            color = StepBeatPalette.PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onStartWithoutLocation) {
                        Text("暂不记录位置，直接开爬", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}
