package com.stepbeat.app.ui.screens.pet

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.domain.model.PetAccessory
import com.stepbeat.app.domain.model.PetCompanionState
import com.stepbeat.app.domain.model.PetSpecies
import com.stepbeat.app.ui.illustrations.PetTerrariumCanvas
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlin.math.roundToInt

/**
 * 全屏「陪爬线条小宠衣橱与垂直生态箱」
 */
@Composable
fun PetTerrariumScreen(
    petState: PetCompanionState,
    onSelectSpecies: (PetSpecies) -> Unit,
    onToggleAccessory: (PetAccessory) -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors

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
            Text("小宠衣橱与生态箱", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = colors.inkBlack)
            Spacer(modifier = Modifier.size(44.dp))
        }

        // 垂直生态箱主视觉卡
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
            shape = StepBeatRadii.HeroCard,
            color = colors.pastelBlue,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                PetTerrariumCanvas(
                    species = petState.species,
                    mood = petState.mood,
                    altitudeLayer = petState.altitudeLayer,
                    equipped = petState.equippedAccessories,
                    showBackground = true,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "${petState.altitudeLayer.label} · 累计 ${petState.totalElevationMeters.roundToInt()}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = StepBeatPalette.CardSurface,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                ) {
                    Text(
                        text = petState.mood.bubbleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // 品种切换（线条小狗 / 线条小猫）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PetSpecies.entries.forEach { sp ->
                val selected = sp == petState.species
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (selected) colors.inkBlack else colors.subtleChipBg,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable { onSelectSpecies(sp) },
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = sp.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                        )
                    }
                }
            }
        }

        // 配饰衣橱（每累计 100m 解锁 1 件）
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("极简线条衣橱（每爬升 100m 解锁 1 件）", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                PetAccessory.entries.forEach { acc ->
                    val unlocked = acc in petState.unlockedAccessories
                    val equipped = acc in petState.equippedAccessories
                    val remaining = (acc.unlockMeters - petState.totalElevationMeters).roundToInt().coerceAtLeast(0)
                    Surface(
                        shape = StepBeatRadii.MetricCard,
                        color = when {
                            equipped -> colors.pastelLavender
                            unlocked -> colors.canvas
                            else -> colors.subtleChipBg.copy(alpha = 0.6f)
                        },
                        border = BorderStroke(1.dp, if (equipped) colors.inkBlack else colors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StepBeatRadii.MetricCard)
                            .clickable(enabled = unlocked) { onToggleAccessory(acc) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(acc.label, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                                Text(
                                    text = when {
                                        acc.isEventLimited && unlocked -> "已解锁（全服周末合力登顶限定奖励）"
                                        acc.isEventLimited -> "参与全服「周末合力登顶」活动即可解锁"
                                        unlocked -> "已解锁（${acc.unlockMeters}m 达成）"
                                        else -> "累计爬升 ${acc.unlockMeters}m 解锁（还差 ${remaining}m）"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Surface(
                                shape = StepBeatRadii.Pill,
                                color = if (equipped) colors.inkBlack else StepBeatPalette.CardSurface,
                            ) {
                                Text(
                                    text = when {
                                        equipped -> "已佩戴"
                                        unlocked -> "点击佩戴"
                                        else -> "未解锁"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (equipped) StepBeatPalette.PureWhite else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
