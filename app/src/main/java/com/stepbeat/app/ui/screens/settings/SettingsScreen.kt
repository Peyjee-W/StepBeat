package com.stepbeat.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.stepbeat.app.core.audio.SoundTimbre
import com.stepbeat.app.core.ble.BleHeartRateState
import com.stepbeat.app.core.health.HealthConnectStatus
import com.stepbeat.app.core.sensors.SensorFusionSnapshot
import com.stepbeat.app.data.datastore.AuthState
import com.stepbeat.app.data.datastore.UserPreferences
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    authState: AuthState,
    bleState: BleHeartRateState,
    sensorSnapshot: SensorFusionSnapshot,
    activeBuildingName: String,
    buildingCount: Int,
    healthConnectStatus: HealthConnectStatus,
    isSyncing: Boolean,
    onOpenAuth: () -> Unit,
    onOpenBuildingArchive: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onToggleBluetoothBlindControl: (Boolean) -> Unit,
    onToggleHealthConnect: (Boolean) -> Unit,
    onUpdateServerBaseUrl: (String) -> Unit,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit,
    onStartSensorPreview: () -> Unit,
    onStopSensorPreview: () -> Unit,
    onTestKneeGuard: () -> Unit,
    onTestAltitudeWind: () -> Unit,
    onTestZombieAlarm: () -> Unit,
    onStartBleScan: () -> Unit,
    onConnectBle: (String) -> Unit,
    onDisconnectBle: () -> Unit,
    onToggleSimHr: (Boolean) -> Unit,
    onUpdateSmartClosedLoop: (
        autoElevator: Boolean?,
        kneeGuard: Boolean?,
        paceCalibration: Boolean?,
        zone2Cruise: Boolean?,
        zone2MinBpm: Int?,
        zone2MaxBpm: Int?,
        altitudeSoundscape: Boolean?,
    ) -> Unit,
    onUpdateCalibration: (stepsPerFloor: Int, stepHeightCm: Int, weightKg: Int) -> Unit,
    onSelectTimbre: (SoundTimbre) -> Unit,
    onPreviewTimbre: (SoundTimbre, Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleVoiceCoach: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onSelectBufferSeconds: (Int) -> Unit,
    appVersionName: String,
    onCheckAppUpdate: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = StepBeatTheme.colors

    DisposableEffect(Unit) {
        onStartSensorPreview()
        onDispose { onStopSensorPreview() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 20.dp)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "设置与阶梯校准",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.inkBlack,
        )

        // 0. 云账号与云端数据同步卡片
        CloudAccountCard(
            authState = authState,
            isSyncing = isSyncing,
            onOpenAuth = onOpenAuth,
            onSyncNow = onSyncNow,
            onLogout = onLogout,
        )

        // 0.5 楼梯档案馆 + 蓝牙耳机盲操模式卡片
        SettingsCard(
            title = "楼梯档案馆与耳机盲操",
            subtitle = "当前默认场地：$activeBuildingName（共 $buildingCount 栋档案）",
        ) {
            Surface(
                shape = StepBeatRadii.MetricCard,
                color = colors.pastelLavender,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StepBeatRadii.MetricCard)
                    .clickable(onClick = onOpenBuildingArchive),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("🏢 管理多楼栋楼梯档案馆", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                        Text("为「家 / 公司」分别配置台阶数与独立 PB 纪录", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Text("进入 →", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                }
            }
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 12.dp))
            ToggleRow(
                title = "🎧 蓝牙耳机盲操模式",
                subtitle = "开启后，运动期间耳机切歌键将接管为调档（下一曲升1档/上一曲降1档/三连击乘梯缓冲）；关闭则恢复控制音乐切歌",
                checked = prefs.bluetoothMediaControlEnabled,
                onCheckedChange = onToggleBluetoothBlindControl,
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.subtleChipBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onReplayOnboarding),
            ) {
                Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text("重看新手动画与运动引导教程", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                }
            }
        }

        // 1. 阶梯校准参数卡片
        SettingsCard(title = "阶梯参数校准", subtitle = "精确换算楼层、累计高度与热量") {
            StepperRow(
                label = "每层台阶数",
                valueText = "${prefs.stepsPerFloor} 阶",
                onDecrement = { onUpdateCalibration(prefs.stepsPerFloor - 1, prefs.stepHeightCm, prefs.weightKg) },
                onIncrement = { onUpdateCalibration(prefs.stepsPerFloor + 1, prefs.stepHeightCm, prefs.weightKg) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            StepperRow(
                label = "单阶高度",
                valueText = "${prefs.stepHeightCm} cm",
                onDecrement = { onUpdateCalibration(prefs.stepsPerFloor, prefs.stepHeightCm - 1, prefs.weightKg) },
                onIncrement = { onUpdateCalibration(prefs.stepsPerFloor, prefs.stepHeightCm + 1, prefs.weightKg) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            StepperRow(
                label = "个人体重",
                valueText = "${prefs.weightKg} kg",
                onDecrement = { onUpdateCalibration(prefs.stepsPerFloor, prefs.stepHeightCm, prefs.weightKg - 1) },
                onIncrement = { onUpdateCalibration(prefs.stepsPerFloor, prefs.stepHeightCm, prefs.weightKg + 1) },
            )
        }

        // 2. 节拍音色合成与真机试听卡片
        SettingsCard(title = "AudioTrack 节拍音色", subtitle = "内存纯代码 PCM 合成 · 与背景音乐混音不打断") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SoundTimbre.entries.forEach { timbre ->
                    val selected = timbre == prefs.soundTimbre
                    Surface(
                        shape = StepBeatRadii.MetricCard,
                        color = if (selected) colors.inkBlack else colors.subtleChipBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(StepBeatRadii.MetricCard)
                            .clickable {
                                onSelectTimbre(timbre)
                                onPreviewTimbre(timbre, false)
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = timbre.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = timbre.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) StepBeatPalette.PureWhite.copy(alpha = 0.72f) else colors.textSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Surface(
                                shape = StepBeatRadii.Pill,
                                color = if (selected) colors.apricotOrange else StepBeatPalette.CardSurface,
                                modifier = Modifier.clickable { onPreviewTimbre(timbre, true) },
                            ) {
                                Text(
                                    text = "试听整层音",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkBlack,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. 乘梯缓冲时长单选
        SettingsCard(title = "乘梯 / 下楼缓冲默认时长", subtitle = "缓冲期间自动暂停滴声与计步") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf(30, 45, 60).forEach { secs ->
                    val selected = prefs.defaultBufferSeconds == secs
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = if (selected) colors.inkBlack else colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(StepBeatRadii.Pill)
                            .clickable { onSelectBufferSeconds(secs) },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${secs} 秒",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                            )
                        }
                    }
                }
            }
        }

        // 4. 震动、离线语音与屏幕常亮开关
        SettingsCard(title = "运动反馈与锁屏体验") {
            ToggleRow(
                title = "精准触觉震动",
                subtitle = "单步 30ms 短震，整层重音 65ms",
                checked = prefs.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            ToggleRow(
                title = "离线语音播报 (TTS)",
                subtitle = "里程碑、护膝警报与缓冲播报，瞬间闪避音乐",
                checked = prefs.voiceCoachEnabled,
                onCheckedChange = onToggleVoiceCoach,
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            ToggleRow(
                title = "运动仪表盘屏幕常亮",
                subtitle = "配合防误触锁，随时余光查看步频",
                checked = prefs.keepScreenOn,
                onCheckedChange = onToggleKeepScreenOn,
            )
        }

        // 5. 传感器融合智能闭环卡片 + 实时传感器遥测与一键自测
        SettingsCard(
            title = "传感器融合 · 无感智能闭环",
            subtitle = if (sensorSnapshot.hasBarometer) "已检测到本机气压计 + 加速度计，支持全自动识别" else "未检测到气压计，步频防摸鱼与加速度计仍可用",
        ) {
            // 实时传感器遥测面板（拿手机晃动或上下移动即可实时看到读数变化）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.MetricCard,
                color = colors.pastelBlue,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("实时传感器诊断（手持晃动/上下移动即可看到变化）", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (sensorSnapshot.pressureHpa > 0f) "气压 ${"%.2f".format(sensorSnapshot.pressureHpa)} hPa" else "气压读取中...",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                        )
                        Text(
                            text = "垂直速度 ${"%+.2f".format(sensorSnapshot.verticalSpeedMps)} m/s",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                        )
                    }
                    Text(
                        text = "姿态判定：${sensorSnapshot.motionState.label} · 实测 ${sensorSnapshot.actualSpm} SPM · 拐弯 ${sensorSnapshot.turnAngleDeg.toInt()}°",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 个一键实机自测胶囊（不用去坐电梯也能立刻验证语音与音效）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.pastelApricot,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(onClick = onTestKneeGuard),
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("测护膝警报", style = MaterialTheme.typography.labelSmall, color = colors.inkBlack)
                    }
                }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.pastelMint,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(onClick = onTestAltitudeWind),
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("测高空风声", style = MaterialTheme.typography.labelSmall, color = colors.inkBlack)
                    }
                }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.pastelLavender,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(onClick = onTestZombieAlarm),
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("测丧尸警报", style = MaterialTheme.typography.labelSmall, color = colors.inkBlack)
                    }
                }
            }

            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 12.dp))
            ToggleRow(
                title = "全自动气压乘梯缓冲",
                subtitle = "步态静止且气压骤升时自动暂停，出梯迈步无缝续练",
                checked = prefs.autoElevatorEnabled,
                onCheckedChange = { onUpdateSmartClosedLoop(it, null, null, null, null, null, null) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            ToggleRow(
                title = "下楼护膝语音警报",
                subtitle = "识别步行下楼高频冲击时，温柔提醒改乘电梯护膝",
                checked = prefs.kneeGuardEnabled,
                onCheckedChange = { onUpdateSmartClosedLoop(null, it, null, null, null, null, null) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            ToggleRow(
                title = "真实步频校准与温柔降档",
                subtitle = "连续 10 秒实测掉速超 10 SPM 时自动降 1 档保护",
                checked = prefs.paceCalibrationEnabled,
                onCheckedChange = { onUpdateSmartClosedLoop(null, null, it, null, null, null, null) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            ToggleRow(
                title = "拟真高空海拔声景",
                subtitle = "累计攀升超 30m 后随海拔触发轻柔高空风声氛围",
                checked = prefs.altitudeSoundscapeEnabled,
                onCheckedChange = { onUpdateSmartClosedLoop(null, null, null, null, null, null, it) },
            )
        }

        // 6. BLE 蓝牙心率与 Zone 2 ERG 自动巡航卡片
        SettingsCard(
            title = "蓝牙心率 · Zone 2 燃脂巡航",
            subtitle = "${bleState.statusMessage}${bleState.currentBpm?.let { " · ❤️ $it BPM" } ?: ""}",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            if (bleState.isConnected && !bleState.simulatedMode) onDisconnectBle() else onStartBleScan()
                        },
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = when {
                                bleState.isConnected && !bleState.simulatedMode -> "断开设备"
                                bleState.isScanning -> "扫描 / 同步中..."
                                else -> "同步已连 / 扫描蓝牙"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                        )
                    }
                }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (bleState.simulatedMode) colors.apricotOrange else colors.subtleChipBg,
                    modifier = Modifier
                        .weight(1f)
                        .clip(StepBeatRadii.Pill)
                        .clickable { onToggleSimHr(!bleState.simulatedMode) },
                ) {
                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (bleState.simulatedMode) "关闭模拟心率" else "模拟心率体验",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkBlack,
                        )
                    }
                }
            }

            if (bleState.discoveredDevices.isNotEmpty() && !bleState.isConnected) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bleState.discoveredDevices.take(8).forEach { dev ->
                        Surface(
                            shape = StepBeatRadii.MetricCard,
                            color = if (dev.priority >= 4) colors.pastelMint else colors.pastelBlue,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(StepBeatRadii.MetricCard)
                                .clickable { onConnectBle(dev.address) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                                    Text(dev.tag, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Text("同步心率 →", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "提示：已连接手机的 Keep 手环 / 小米 / 华为 / 佳明等穿戴设备会自动列出；Keep 手环请在 Keep App「设备 → 心率广播」开启广播后即可实时同步心率。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )

            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 12.dp))
            ToggleRow(
                title = "开启 Zone 2 心率自动巡航 (ERG)",
                subtitle = "心率低于下限自动升档，高于上限自动降档锁死燃脂区",
                checked = prefs.zone2CruiseEnabled,
                onCheckedChange = { onUpdateSmartClosedLoop(null, null, null, it, null, null, null) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            StepperRow(
                label = "燃脂目标下限",
                valueText = "${prefs.zone2MinBpm} BPM",
                onDecrement = { onUpdateSmartClosedLoop(null, null, null, null, prefs.zone2MinBpm - 2, null, null) },
                onIncrement = { onUpdateSmartClosedLoop(null, null, null, null, prefs.zone2MinBpm + 2, null, null) },
            )
            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            StepperRow(
                label = "燃脂目标上限",
                valueText = "${prefs.zone2MaxBpm} BPM",
                onDecrement = { onUpdateSmartClosedLoop(null, null, null, null, null, prefs.zone2MaxBpm - 2, null) },
                onIncrement = { onUpdateSmartClosedLoop(null, null, null, null, null, prefs.zone2MaxBpm + 2, null) },
            )
        }

        // 7. Android Health Connect 跨平台健康数据打通
        SettingsCard(
            title = "Android Health Connect",
            subtitle = "状态：${healthConnectStatus.label} · 自动写入爬楼会话/步数/海拔/热量",
        ) {
            ToggleRow(
                title = "完赛自动同步至 Health Connect",
                subtitle = if (healthConnectStatus == HealthConnectStatus.AVAILABLE) {
                    "开启后将申请写入权限，同步至 Google Fit / 三星健康等平台"
                } else {
                    "当前设备未安装或暂不支持 Health Connect（不影响 .TCX 文件导出）"
                },
                checked = prefs.healthConnectEnabled && healthConnectStatus == HealthConnectStatus.AVAILABLE,
                onCheckedChange = onToggleHealthConnect,
            )
        }

        // 8. 云端后端服务器 Base URL 配置
        var serverUrlInput by remember(authState.serverBaseUrl) { mutableStateOf(authState.serverBaseUrl) }
        SettingsCard(
            title = "云端服务器 Base URL 配置",
            subtitle = "用于搭子联机、共爬房间 WebSocket 与云同步对接",
        ) {
            OutlinedTextField(
                value = serverUrlInput,
                onValueChange = { serverUrlInput = it },
                singleLine = true,
                shape = StepBeatRadii.MetricCard,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable { onUpdateServerBaseUrl(serverUrlInput) },
            ) {
                Text(
                    text = "保存服务器地址",
                    style = MaterialTheme.typography.labelLarge,
                    color = StepBeatPalette.PureWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }

        // 关于与版本更新
        SettingsCard(
            title = "关于阶拍 StepBeat",
            subtitle = "当前安装版本：v$appVersionName · 支持启动自动检测更新",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "检查 GitHub / 云端最新版本",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkBlack,
                )
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable(onClick = onCheckAppUpdate),
                ) {
                    Text(
                        text = "检查更新",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudAccountCard(
    authState: AuthState,
    isSyncing: Boolean,
    onOpenAuth: () -> Unit,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val syncTimeText = if (authState.lastSyncedAtMillis > 0L) {
        val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
        "上次同步：${fmt.format(Instant.ofEpochMilli(authState.lastSyncedAtMillis))}"
    } else {
        "尚未同步"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = if (authState.isLoggedIn) colors.pastelLavender else colors.periwinkle,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (authState.isLoggedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = authState.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkBlack,
                        )
                        Text(
                            text = "@${authState.username} · $syncTimeText",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = StepBeatPalette.CardSurface,
                        modifier = Modifier
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onLogout),
                    ) {
                        Text(
                            text = "退出",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(StepBeatRadii.Pill)
                        .clickable(enabled = !isSyncing, onClick = onSyncNow),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isSyncing) "正在同步云端数据..." else "立即双向同步云端数据",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                        )
                    }
                }
            } else {
                Text(
                    text = "登录 / 注册云账号",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "连接您的专属云服务器，换机也能自动恢复历史战报与地标进度",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkBlack.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable(onClick = onOpenAuth),
                ) {
                    Text(
                        text = "前往登录 / 注册 →",
                        style = MaterialTheme.typography.labelLarge,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.inkBlack)
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.inkBlack)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = CircleShape,
                color = colors.subtleChipBg,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDecrement),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Remove, contentDescription = "减少", tint = colors.inkBlack, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkBlack,
            )
            Surface(
                shape = CircleShape,
                color = colors.inkBlack,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onIncrement),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "增加", tint = StepBeatPalette.PureWhite, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = StepBeatTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StepBeatPalette.PureWhite,
                checkedTrackColor = colors.inkBlack,
                uncheckedThumbColor = StepBeatPalette.PureWhite,
                uncheckedTrackColor = colors.dashedOutline,
                uncheckedBorderColor = colors.dashedOutline,
            ),
        )
    }
}
