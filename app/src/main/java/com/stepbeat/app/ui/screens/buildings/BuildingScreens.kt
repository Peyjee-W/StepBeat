package com.stepbeat.app.ui.screens.buildings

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
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.sp
import com.stepbeat.app.core.location.BuildingLocationHelper
import com.stepbeat.app.core.location.CurrentPlaceSnapshot
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

/**
 * 首页/运动准备页底部一键切换场地抽屉（自动套用楼栋台阶与阶高校准参数）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildingPickerSheet(
    buildings: List<BuildingProfileEntity>,
    onSelectBuilding: (BuildingProfileEntity) -> Unit,
    onRequestCurrentPlace: (onResult: (CurrentPlaceSnapshot) -> Unit) -> Unit = {},
    onSaveBuilding: (
        name: String,
        totalFloors: Int,
        stepsPerFloor: Int,
        stepHeightCm: Int,
        latitude: Double?,
        longitude: Double?,
        wifiSsid: String?,
        existing: BuildingProfileEntity?,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteBuilding: (Long) -> Unit = {},
    onManageBuildings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingBuilding by remember { mutableStateOf<BuildingProfileEntity?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("切换爬楼场地", style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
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
                        text = "管理档案馆 →",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            buildings.forEach { building ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.StandardCard)
                        .clickable {
                            onSelectBuilding(building)
                            onDismiss()
                        },
                    shape = StepBeatRadii.StandardCard,
                    color = if (building.isDefault) colors.pastelLavender else colors.canvas,
                    border = BorderStroke(
                        if (building.isDefault) 1.5.dp else 1.dp,
                        if (building.isDefault) colors.inkBlack else colors.cardBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Outlined.Apartment,
                                contentDescription = null,
                                tint = colors.inkBlack,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = building.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${building.totalFloors}层 · ${building.stepsPerFloor}阶/层 · ${building.stepHeightCm}cm · PB ${building.bestFloors}层",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = StepBeatPalette.CardSurface,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { editingBuilding = building },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "编辑地点",
                                        tint = colors.inkBlack,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            if (buildings.size > 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = StepBeatPalette.CardSurface,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteBuilding(building.id) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "删除地点",
                                            tint = colors.inkBlack,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            if (building.isDefault) {
                                Surface(shape = CircleShape, color = colors.inkBlack, modifier = Modifier.size(26.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "当前场地",
                                            tint = StepBeatPalette.PureWhite,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(StepBeatRadii.Pill)
                    .clickable { creatingNew = true },
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ 新增爬楼地点", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite)
                }
            }
        }
    }

    if (creatingNew || editingBuilding != null) {
        BuildingEditDialog(
            existing = editingBuilding,
            onRequestCurrentPlace = onRequestCurrentPlace,
            onDismiss = {
                creatingNew = false
                editingBuilding = null
            },
            onConfirm = { name, floors, steps, height, lat, lng, ssid ->
                onSaveBuilding(name, floors, steps, height, lat, lng, ssid, editingBuilding)
                creatingNew = false
                editingBuilding = null
            },
        )
    }
}

/**
 * 多楼栋「楼梯档案馆」管理页（支持增删改查、默认场地切换及独立 PB 徽章）
 */
@Composable
fun BuildingArchiveScreen(
    buildings: List<BuildingProfileEntity>,
    onSelectDefault: (BuildingProfileEntity) -> Unit,
    onRequestCurrentPlace: (onResult: (CurrentPlaceSnapshot) -> Unit) -> Unit,
    onSaveBuilding: (
        name: String,
        totalFloors: Int,
        stepsPerFloor: Int,
        stepHeightCm: Int,
        latitude: Double?,
        longitude: Double?,
        wifiSsid: String?,
        existing: BuildingProfileEntity?,
    ) -> Unit,
    onDeleteBuilding: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    var editingTarget by remember { mutableStateOf<BuildingProfileEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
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
            Text("楼梯档案馆", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = colors.inkBlack)
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable {
                        editingTarget = null
                        showEditDialog = true
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = StepBeatPalette.PureWhite, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("新增", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite)
                }
            }
        }

        val cardColors = listOf(colors.pastelLavender, colors.pastelBlue, colors.pastelMint, colors.pastelApricot)
        buildings.forEachIndexed { idx, building ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StepBeatRadii.StandardCard)
                    .clickable { onSelectDefault(building) },
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(
                    if (building.isDefault) 1.6.dp else 1.dp,
                    if (building.isDefault) colors.inkBlack else colors.cardBorder,
                ),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(building.name, style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
                            if (building.isDefault) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                                    Text(
                                        text = "当前默认",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StepBeatPalette.PureWhite,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "编辑",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        editingTarget = building
                                        showEditDialog = true
                                    },
                            )
                            if (buildings.size > 1) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "删除",
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteBuilding(building.id) },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    val coordHint = if (building.latitude != null && building.longitude != null) {
                        " · 📍 ${BuildingLocationHelper.formatCoordinates(building.latitude, building.longitude)}"
                    } else {
                        ""
                    }
                    Text(
                        text = "总楼层 ${building.totalFloors} 层 · 每层 ${building.stepsPerFloor} 阶 · 阶高 ${building.stepHeightCm} cm$coordHint",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    // 独立 PB 徽章马卡龙小条
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = StepBeatRadii.MetricCard,
                        color = cardColors[idx % cardColors.size],
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val topTimeText = if (building.bestFullClimbSeconds > 0) {
                                "%02d:%02d".format(building.bestFullClimbSeconds / 60, building.bestFullClimbSeconds % 60)
                            } else {
                                "未爬顶"
                            }
                            Text("🏆 最高 ${building.bestFloors} 层", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                            Text("⚡ 爬顶 $topTimeText", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack)
                            Text("共 ${building.climbCount} 次", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        BuildingEditDialog(
            existing = editingTarget,
            onRequestCurrentPlace = onRequestCurrentPlace,
            onDismiss = { showEditDialog = false },
            onConfirm = { name, floors, steps, height, lat, lng, ssid ->
                showEditDialog = false
                onSaveBuilding(name, floors, steps, height, lat, lng, ssid, editingTarget)
            },
        )
    }
}

@Composable
private fun BuildingEditDialog(
    existing: BuildingProfileEntity?,
    onRequestCurrentPlace: (onResult: (CurrentPlaceSnapshot) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        totalFloors: Int,
        stepsPerFloor: Int,
        stepHeightCm: Int,
        latitude: Double?,
        longitude: Double?,
        wifiSsid: String?,
    ) -> Unit,
) {
    val colors = StepBeatTheme.colors
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var floors by remember { mutableStateOf((existing?.totalFloors ?: 20).toString()) }
    var steps by remember { mutableStateOf((existing?.stepsPerFloor ?: 18).toString()) }
    var height by remember { mutableStateOf((existing?.stepHeightCm ?: 16).toString()) }
    var latitude by remember { mutableStateOf(existing?.latitude) }
    var longitude by remember { mutableStateOf(existing?.longitude) }
    var wifiSsid by remember { mutableStateOf(existing?.wifiSsid) }
    var locating by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StepBeatPalette.CardSurface,
        shape = StepBeatRadii.StandardCard,
        title = {
            Text(
                text = if (existing == null) "新增爬楼场地" else "编辑场地参数",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.pastelBlue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.Pill)
                        .clickable(enabled = !locating) {
                            locating = true
                            onRequestCurrentPlace { place ->
                                locating = false
                                if (place.hasCoordinates) {
                                    latitude = place.latitude
                                    longitude = place.longitude
                                }
                                if (!place.wifiSsid.isNullOrBlank()) {
                                    wifiSsid = place.wifiSsid
                                }
                                if (name.isBlank() && !place.suggestedName.isNullOrBlank()) {
                                    name = place.suggestedName
                                }
                            }
                        },
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = when {
                                locating -> "📍 正在获取当前经纬度与 Wi-Fi..."
                                latitude != null && longitude != null -> "📍 已绑定 ${BuildingLocationHelper.formatCoordinates(latitude!!, longitude!!)}（点此更新）"
                                else -> "📍 获取当前位置（绑定围栏与参考地名）"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack,
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("自定义名称（对外唯一展示，可自由修改）") },
                    singleLine = true,
                    shape = StepBeatRadii.MetricCard,
                )
                OutlinedTextField(
                    value = floors,
                    onValueChange = { floors = it.filter(Char::isDigit) },
                    label = { Text("总楼层数（用于爬顶用时 PB）") },
                    singleLine = true,
                    shape = StepBeatRadii.MetricCard,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = steps,
                        onValueChange = { steps = it.filter(Char::isDigit) },
                        label = { Text("单层台阶") },
                        singleLine = true,
                        shape = StepBeatRadii.MetricCard,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit) },
                        label = { Text("阶高(cm)") },
                        singleLine = true,
                        shape = StepBeatRadii.MetricCard,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable {
                        onConfirm(
                            name,
                            floors.toIntOrNull() ?: 20,
                            steps.toIntOrNull() ?: 18,
                            height.toIntOrNull() ?: 16,
                            latitude,
                            longitude,
                            wifiSsid,
                        )
                    },
            ) {
                Text(
                    text = "保存",
                    style = MaterialTheme.typography.labelLarge,
                    color = StepBeatPalette.PureWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.textSecondary)
            }
        },
    )
}
