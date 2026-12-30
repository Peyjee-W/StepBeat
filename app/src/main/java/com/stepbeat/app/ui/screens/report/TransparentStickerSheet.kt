package com.stepbeat.app.ui.screens.report

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.LandmarkSpec
import com.stepbeat.app.domain.model.AchievementBadge
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

/**
 * 透明底战报贴纸预览与自定义底部抽屉：
 * 支持 3 套极简模板 + 纯白高光 / 深黑马卡龙一键反色 + 棋盘格透明预览 + 3x 无损透明 PNG 导出分享
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransparentStickerSheet(
    record: WorkoutRecordEntity,
    landmark: LandmarkSpec,
    accumulatedMeters: Double,
    buildingCustomName: String? = null,
    buildingLatitude: Double? = null,
    buildingLongitude: Double? = null,
    badges: List<AchievementBadge> = emptyList(),
    onDismiss: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var template by remember { mutableStateOf(StickerTemplate.VERTICAL_STATS) }
    var themeMode by remember { mutableStateOf(StickerThemeMode.WHITE_HIGHLIGHT) }
    val hasLocation = !buildingCustomName.isNullOrBlank()
    val hasCoords = buildingLatitude != null && buildingLongitude != null
    var showLocation by remember { mutableStateOf(hasLocation) }
    var showCoords by remember { mutableStateOf(false) }
    var showBadgeStamp by remember { mutableStateOf(badges.isNotEmpty()) }

    val previewBitmap = remember(record.id, template, themeMode, accumulatedMeters, showLocation, showCoords, showBadgeStamp, buildingCustomName, badges) {
        StickerExporter.renderTransparentSticker(
            record = record,
            landmark = landmark,
            accumulatedMeters = accumulatedMeters,
            template = template,
            themeMode = themeMode,
            customLocationName = buildingCustomName,
            latitude = buildingLatitude,
            longitude = buildingLongitude,
            showLocationWatermark = showLocation && hasLocation,
            showCoordinates = showCoords && hasCoords,
            badgeStampText = if (showBadgeStamp) badges.firstOrNull()?.stampText else null,
        )
    }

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
            Text("导出透明底战报贴纸", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)

            // 棋盘格透明底实时预览框
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                CheckerboardBackground(darkStyle = themeMode == StickerThemeMode.WHITE_HIGHLIGHT)
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "透明贴纸预览",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                )
            }

            // 3 套模板切换
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StickerTemplate.entries.forEach { item ->
                    val selected = item == template
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (selected) colors.inkBlack else colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable { template = item },
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                            )
                        }
                    }
                }
            }

            // 纯白高光 / 深黑马卡龙 一键反色
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StickerThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (selected) colors.periwinkle else colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable { themeMode = mode },
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkBlack,
                            )
                        }
                    }
                }
            }

            // 自定义运动地点 & 经纬度坐标水印开关（未选楼栋时自动隐藏不留空）
            if (hasLocation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "📍 显示运动地点（$buildingCustomName）",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkBlack,
                    )
                    Switch(
                        checked = showLocation,
                        onCheckedChange = { showLocation = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StepBeatPalette.PureWhite,
                            checkedTrackColor = colors.inkBlack,
                        ),
                    )
                }
                if (showLocation && hasCoords) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "显示经纬度坐标（等宽小字）",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                        Switch(
                            checked = showCoords,
                            onCheckedChange = { showCoords = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StepBeatPalette.PureWhite,
                                checkedTrackColor = colors.inkBlack,
                            ),
                        )
                    }
                }
            }

            if (badges.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🎁 印上彩蛋徽章（${badges.first().title}）",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkBlack,
                    )
                    Switch(
                        checked = showBadgeStamp,
                        onCheckedChange = { showBadgeStamp = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StepBeatPalette.PureWhite,
                            checkedTrackColor = colors.inkBlack,
                        ),
                    )
                }
            }

            // 导出与分享主按钮
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(StepBeatRadii.Pill)
                    .clickable {
                        val ok = StickerExporter.saveAndShareSticker(
                            context = context,
                            record = record,
                            landmark = landmark,
                            accumulatedMeters = accumulatedMeters,
                            template = template,
                            themeMode = themeMode,
                            customLocationName = buildingCustomName,
                            latitude = buildingLatitude,
                            longitude = buildingLongitude,
                            showLocationWatermark = showLocation && hasLocation,
                            showCoordinates = showCoords && hasCoords,
                            badgeStampText = if (showBadgeStamp) badges.firstOrNull()?.stampText else null,
                        )
                        val msg = if (ok) "3x 透明 PNG 贴纸已保存至相册并打开分享" else "导出失败，请重试"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (ok) onDismiss()
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "保存 3x 透明 PNG 并分享",
                        style = MaterialTheme.typography.titleSmall,
                        color = StepBeatPalette.PureWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckerboardBackground(darkStyle: Boolean) {
    val c1 = if (darkStyle) Color(0xFF262A34) else Color(0xFFE9ECF2)
    val c2 = if (darkStyle) Color(0xFF313644) else Color(0xFFF6F7FA)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cell = 24f
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) c1 else c2,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}
