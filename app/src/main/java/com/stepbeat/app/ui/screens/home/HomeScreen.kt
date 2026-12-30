package com.stepbeat.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.core.update.AppUpdateInfo
import com.stepbeat.app.data.network.WeekendClimbStatusResp
import com.stepbeat.app.data.repository.LandmarkSpec
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.data.repository.WeeklyCheckInSummary
import com.stepbeat.app.domain.model.PacingMode
import com.stepbeat.app.domain.model.PetCompanionState
import com.stepbeat.app.domain.model.WorkoutSessionState
import com.stepbeat.app.ui.illustrations.FatBurnWaveIllustration
import com.stepbeat.app.ui.illustrations.HeroClimbingRunnerIllustration
import com.stepbeat.app.ui.illustrations.LandmarkIllustration
import com.stepbeat.app.ui.illustrations.PetTerrariumCanvas
import com.stepbeat.app.ui.illustrations.RunnerAvatarIllustration
import com.stepbeat.app.ui.motion.AnimatedCheckmarkCanvas
import com.stepbeat.app.ui.motion.WavyProgressIndicator
import com.stepbeat.app.ui.motion.rememberGyroParallaxOffset
import com.stepbeat.app.ui.motion.squishyPress
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme

private enum class HomeCategory(val label: String) {
    ALL("全部模式"),
    FAT_BURN("燃脂"),
    HIIT("HIIT"),
    STORY("剧情"),
    LANDMARK("地标挑战"),
}

@Composable
fun HomeScreen(
    sessionState: WorkoutSessionState,
    weeklySummary: WeeklyCheckInSummary,
    userNickname: String?,
    activeBuildingName: String,
    activeBuildingSteps: Int,
    petState: PetCompanionState,
    latestBuddyNudge: String? = null,
    weekendEvent: WeekendClimbStatusResp? = null,
    selectedPacingMode: PacingMode = PacingMode.METRONOME,
    onSelectPacingMode: (PacingMode) -> Unit = {},
    pendingUpdateInfo: AppUpdateInfo? = null,
    hasUnreadNotice: Boolean = false,
    currentAppVersion: String = "3.2.1",
    currentVersionChangelog: String = "",
    onMarkNoticeRead: () -> Unit = {},
    onDownloadAppUpdate: (AppUpdateInfo) -> Unit = {},
    onOpenPetTerrarium: () -> Unit,
    onOpenBuddyHub: () -> Unit,
    onOpenBuildingPicker: () -> Unit,
    onOpenAccount: () -> Unit,
    onStartFreeWorkout: (initialLevel: Int, modeName: String) -> Unit,
    onStartPlannedCourse: (modeName: String, minuteLevels: List<Int>, isZombieMode: Boolean) -> Unit,
    onStartLandmarkChallenge: (LandmarkSpec) -> Unit,
    onResumeActiveWorkout: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = StepBeatTheme.colors
    var selectedCategory by remember { mutableStateOf(HomeCategory.ALL) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // 1. 顶部问候栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onOpenAccount),
            ) {
                RunnerAvatarIllustration(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "你好，${userNickname?.takeIf { it.isNotBlank() } ?: "爬楼人"}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = colors.inkBlack,
                    )
                    Text(
                        text = if (!userNickname.isNullOrBlank()) "阶拍 StepBeat · 云端已连接" else "阶拍 StepBeat · 点此登录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            // 右侧通知铃铛按钮（带暖杏橘未读提示点，点击弹出消息与提醒中心）
            Box {
                Surface(
                    shape = CircleShape,
                    color = StepBeatPalette.CardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable {
                            onMarkNoticeRead()
                            showNotificationsDialog = true
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "训练提醒与消息中心",
                            tint = colors.inkBlack,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (hasUnreadNotice || sessionState.isActiveSession) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-10).dp, y = 10.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colors.apricotOrange),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 1.5 当前场地快速切换胶囊 + 爬楼搭子联机入口（长地名自动省略，永不挤压右侧搭子入口）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = StepBeatRadii.Pill,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onOpenBuildingPicker),
            ) {
                Text(
                    text = "🏢 $activeBuildingName（${activeBuildingSteps}阶）▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.pastelLavender,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onOpenBuddyHub),
            ) {
                Text(
                    text = "👯 爬楼搭子 →",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkBlack,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. 今日爬楼计划 Hero 卡片（长春花淡蓝 #9EB1F6 + 陀螺仪 3D 微视差 + 60fps 活体爬楼小人）
        val heroParallax = rememberGyroParallaxOffset(maxOffsetPx = 10f)
        val heroInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 186.dp)
                .squishyPress(heroInteraction, pressedScale = 0.97f)
                .clip(StepBeatRadii.HeroCard)
                .background(colors.periwinkle)
                .clickable(interactionSource = heroInteraction, indication = null) {
                    if (sessionState.isActiveSession) {
                        onResumeActiveWorkout()
                    } else {
                        onStartFreeWorkout(8, "自由模式")
                    }
                }
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            HeroClimbingRunnerIllustration(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 162.dp, height = 152.dp)
                    .graphicsLayer {
                        translationX = heroParallax.x
                        translationY = heroParallax.y
                    },
            )

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.58f),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "今日爬楼计划",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkBlack,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (sessionState.isActiveSession) {
                        "进行中 · ${sessionState.pacingMode.shortLabel} (${sessionState.completedFloors}层)"
                    } else if (selectedPacingMode == PacingMode.STEP_DRIVEN) {
                        "按自己的节奏 · 爬一阶打一拍"
                    } else {
                        "听着节拍爬楼 · 步频随心调"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkBlack.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(22.dp))

                // 纯黑胶囊按钮 + 右上悬浮「SPM 随心调」描边标签
                Box {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(top = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (sessionState.isActiveSession) "回到训练" else "快速开练",
                                style = MaterialTheme.typography.titleSmall,
                                color = StepBeatPalette.PureWhite,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = StepBeatPalette.PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = Color(0xFFDCE4FD),
                        border = BorderStroke(1.2.dp, colors.inkBlack),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 12.dp, y = (-2).dp),
                    ) {
                        Text(
                            text = "SPM 随心调",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.inkBlack,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2.2 节拍方式双选胶囊：「🎵 听节拍爬楼」 vs 「👟 爬一阶打一拍」
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PacingMode.entries.forEach { mode ->
                val active = mode == selectedPacingMode
                val modeInteraction = remember(mode) { MutableInteractionSource() }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (active) colors.inkBlack else StepBeatPalette.CardSurface,
                    border = if (active) null else BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .squishyPress(modeInteraction, pressedScale = 0.94f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(interactionSource = modeInteraction, indication = null) {
                            onSelectPacingMode(mode)
                        },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (mode == PacingMode.METRONOME) "🎵 听节拍爬楼" else "👟 爬一阶打一拍",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) StepBeatPalette.PureWhite else colors.inkBlack,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. 本周打卡卡片（纯白 24dp + 极淡细描边，接入 Room 真实打卡数据）
        WeeklyCheckInCard(weeklySummary = weeklySummary)

        // 3.2 全服「周末合力登顶」限时共爬活动卡（零社交压力，每爬一层实时汇入全服进度）
        if (weekendEvent != null) {
            Spacer(modifier = Modifier.height(14.dp))
            WeekendGlobalClimbCard(
                event = weekendEvent,
                onJoinNow = { onStartFreeWorkout(8, "周末全服登顶") },
                onOpenPetWardrobe = onOpenPetTerrarium,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3.5 陪爬线条小宠精简互动卡（点击进入全屏衣橱与垂直生态箱）
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StepBeatRadii.StandardCard)
                .clickable(onClick = onOpenPetTerrarium),
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(StepBeatRadii.MetricCard),
                ) {
                    PetTerrariumCanvas(
                        species = petState.species,
                        mood = petState.mood,
                        altitudeLayer = petState.altitudeLayer,
                        equipped = petState.equippedAccessories,
                        showBackground = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(petState.species.displayName, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(shape = StepBeatRadii.Pill, color = colors.pastelLavender) {
                            Text(
                                text = petState.altitudeLayer.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkBlack,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = latestBuddyNudge ?: petState.mood.bubbleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (latestBuddyNudge != null) colors.inkBlack else colors.textSecondary,
                        maxLines = 1,
                    )
                }
                Text("衣橱 →", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. 筛选胶囊行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeCategory.entries.forEach { category ->
                val selected = category == selectedCategory
                val chipInteraction = remember(category) { MutableInteractionSource() }
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (selected) colors.inkBlack else colors.subtleChipBg,
                    modifier = Modifier
                        .squishyPress(chipInteraction, pressedScale = 0.92f)
                        .clip(StepBeatRadii.Pill)
                        .clickable(interactionSource = chipInteraction, indication = null) {
                            selectedCategory = category
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Stairs,
                                contentDescription = null,
                                tint = StepBeatPalette.PureWhite,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) StepBeatPalette.PureWhite else colors.inkBlack,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 5. 双列马卡龙模式网格（严格互斥分类，全部模式完整展示全部 11 项，不重不漏）
        val fatBurnCards: List<@Composable (Modifier) -> Unit> = PresetCatalog.PRESET_COURSES
            .filter { it.id == "fat_burn_wave" || it.id == "mountain_climb" }
            .mapIndexed { idx, preset ->
                { mod ->
                    FeaturedCourseCard(
                        title = preset.name,
                        subtitle = preset.levelRangeLabel,
                        badgeText = "${preset.defaultDurationMinutes}分钟",
                        backgroundColor = if (idx == 0) colors.lavender else colors.pastelBlue,
                        onClick = {
                            onStartPlannedCourse(
                                "${preset.name} ${preset.defaultDurationMinutes}分钟",
                                preset.generateMinuteLevels(preset.defaultDurationMinutes),
                                false,
                            )
                        },
                        modifier = mod,
                        illustration = { FatBurnWaveIllustration(Modifier.fillMaxWidth().height(100.dp)) },
                    )
                }
            }

        val hiitCards: List<@Composable (Modifier) -> Unit> = PresetCatalog.PRESET_COURSES
            .filter { it.id == "hiit_sprint" }
            .map { preset ->
                { mod ->
                    FeaturedCourseCard(
                        title = preset.name,
                        subtitle = preset.levelRangeLabel,
                        badgeText = "${preset.defaultDurationMinutes}分钟",
                        backgroundColor = colors.apricotOrange,
                        onClick = {
                            onStartPlannedCourse(
                                "${preset.name} ${preset.defaultDurationMinutes}分钟",
                                preset.generateMinuteLevels(preset.defaultDurationMinutes),
                                false,
                            )
                        },
                        modifier = mod,
                        illustration = { FatBurnWaveIllustration(Modifier.fillMaxWidth().height(100.dp)) },
                    )
                }
            }

        val storyCards: List<@Composable (Modifier) -> Unit> = PresetCatalog.PRESET_COURSES
            .filter { it.id == "zombie_escape" }
            .map { zombie ->
                { mod ->
                    FeaturedCourseCard(
                        title = "丧尸逃生",
                        subtitle = "每90秒冲刺逃亡",
                        badgeText = "剧情HIIT",
                        backgroundColor = colors.pastelApricot,
                        onClick = {
                            onStartPlannedCourse(
                                "${zombie.name} ${zombie.defaultDurationMinutes}分钟",
                                zombie.generateMinuteLevels(zombie.defaultDurationMinutes),
                                true,
                            )
                        },
                        modifier = mod,
                        illustration = { FatBurnWaveIllustration(Modifier.fillMaxWidth().height(100.dp)) },
                    )
                }
            }

        val landmarkPalette = listOf(colors.apricotOrange, colors.pastelBlue, colors.pastelLavender, colors.pastelMint)
        val landmarkCards: List<@Composable (Modifier) -> Unit> = PresetCatalog.LANDMARKS.mapIndexed { idx, lm ->
            val heightBadge = if (lm.heightMeters >= 10_000) {
                "${"%.1f".format(lm.heightMeters / 1000f)}km"
            } else {
                "${lm.heightMeters}m"
            }
            { mod ->
                FeaturedCourseCard(
                    title = lm.name,
                    subtitle = if (lm.isFantasyWorld) lm.city else "目标 ${lm.targetFloors} 层",
                    badgeText = heightBadge,
                    backgroundColor = landmarkPalette[idx % landmarkPalette.size],
                    onClick = { onStartLandmarkChallenge(lm) },
                    modifier = mod,
                    illustration = { LandmarkIllustration(lm.id, Modifier.fillMaxWidth().height(98.dp)) },
                )
            }
        }

        val homeCards: List<@Composable (Modifier) -> Unit> = when (selectedCategory) {
            HomeCategory.ALL -> fatBurnCards + hiitCards + storyCards + landmarkCards
            HomeCategory.FAT_BURN -> fatBurnCards
            HomeCategory.HIIT -> hiitCards
            HomeCategory.STORY -> storyCards
            HomeCategory.LANDMARK -> landmarkCards
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            homeCards.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    rowItems[0](Modifier.weight(1f))
                    if (rowItems.size > 1) {
                        rowItems[1](Modifier.weight(1f))
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        HomeNotificationsDialog(
            sessionState = sessionState,
            weeklySummary = weeklySummary,
            isLoggedIn = !userNickname.isNullOrBlank(),
            pendingUpdateInfo = pendingUpdateInfo,
            currentAppVersion = currentAppVersion,
            currentVersionChangelog = currentVersionChangelog,
            onDownloadAppUpdate = { info ->
                showNotificationsDialog = false
                onDownloadAppUpdate(info)
            },
            onDismiss = { showNotificationsDialog = false },
            onPrimaryAction = {
                showNotificationsDialog = false
                if (sessionState.isActiveSession) {
                    onResumeActiveWorkout()
                } else {
                    onStartFreeWorkout(8, "自由模式")
                }
            },
        )
    }
}

@Composable
private fun WeekendGlobalClimbCard(
    event: WeekendClimbStatusResp,
    onJoinNow: () -> Unit,
    onOpenPetWardrobe: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val pct = ((event.totalMeters / event.targetMeters.coerceAtLeast(1.0)).coerceIn(0.0, 1.0) * 100.0)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(StepBeatRadii.StandardCard)
            .clickable(onClick = if (event.helmetUnlocked) onOpenPetWardrobe else onJoinNow),
        shape = StepBeatRadii.StandardCard,
        color = colors.pastelLavender,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "🚀 ${event.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkBlack,
                )
                Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                    Text(
                        text = event.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = StepBeatPalette.PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = "${event.subtitle} · 已有 ${event.participantCount} 位阶拍人参与",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkBlack.copy(alpha = 0.78f),
            )

            // 流动正弦波浪进度条
            WavyProgressIndicator(
                progress = (pct / 100.0).toFloat().coerceIn(0.05f, 1f),
                activeColor = colors.inkBlack,
                trackColor = Color.White.copy(alpha = 0.7f),
                strokeWidth = 6.dp,
                waveAmplitude = 2.5.dp,
                speedMultiplier = 1.15f,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "全服 ${"%.0f".format(event.totalMeters)}m / ${"%.0f".format(event.targetMeters / 1000.0)}km（你已贡献 ${"%.1f".format(event.myMeters)}m）",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = if (event.helmetUnlocked) colors.apricotOrange else StepBeatPalette.CardSurface,
                ) {
                    Text(
                        text = if (event.helmetUnlocked) "🪐 已解锁宇航员头盔" else "🎁 赢宇航员头盔",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkBlack,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeNotificationsDialog(
    sessionState: WorkoutSessionState,
    weeklySummary: WeeklyCheckInSummary,
    isLoggedIn: Boolean,
    pendingUpdateInfo: AppUpdateInfo? = null,
    currentAppVersion: String = "3.2.1",
    currentVersionChangelog: String = "",
    onDownloadAppUpdate: (AppUpdateInfo) -> Unit = {},
    onDismiss: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StepBeatPalette.CardSurface,
        shape = StepBeatRadii.StandardCard,
        title = {
            Text(
                text = "训练提醒与动态",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkBlack,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (pendingUpdateInfo != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = StepBeatRadii.MetricCard,
                        color = colors.pastelApricot,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "✨ 发现新版本 v${pendingUpdateInfo.latestVersion}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkBlack,
                                )
                                Surface(
                                    shape = StepBeatRadii.Pill,
                                    color = colors.inkBlack,
                                    modifier = Modifier
                                        .clip(StepBeatRadii.Pill)
                                        .clickable { onDownloadAppUpdate(pendingUpdateInfo) },
                                ) {
                                    Text(
                                        text = "立即更新",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StepBeatPalette.PureWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = "当前 v${pendingUpdateInfo.currentVersion}，点击即可下载安装最新版。",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
                if (currentVersionChangelog.isNotBlank()) {
                    NoticeItemCard(
                        bgColor = colors.pastelBlue,
                        title = "🎉 v$currentAppVersion 更新动态",
                        desc = currentVersionChangelog,
                    )
                }
                NoticeItemCard(
                    bgColor = colors.pastelLavender,
                    title = if (sessionState.isActiveSession) {
                        "训练进行中 · Level ${sessionState.currentLevel}"
                    } else if (weeklySummary.streakDays > 0) {
                        "已连续打卡 ${weeklySummary.streakDays} 天 🔥"
                    } else {
                        "今日爬楼待打卡"
                    },
                    desc = if (sessionState.isActiveSession) {
                        "已攀登 ${sessionState.completedFloors} 层（${sessionState.formattedTime}），点击下方按钮立即回到仪表盘。"
                    } else {
                        "每天 10–20 分钟稳态爬楼即可高效燃脂，完成任意训练自动点亮本周打卡。"
                    },
                )
                NoticeItemCard(
                    bgColor = colors.pastelBlue,
                    title = if (isLoggedIn) "云端账号同步已开启" else "离线模式运行中",
                    desc = if (isLoggedIn) {
                        "每次完赛与新建自定义课程均会自动上传至您的云服务器，换机数据不丢失。"
                    } else {
                        "点击首页左上角头像即可登录/注册云账号，开启多设备云同步。"
                    },
                )
                NoticeItemCard(
                    bgColor = colors.pastelMint,
                    title = "音乐混音与锁屏提示",
                    desc = "节拍声直接叠加在网易云/QQ音乐/播客上不打断播放，锁屏揣兜后持续稳定发声与震动。",
                )
            }
        },
        confirmButton = {
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.inkBlack,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onPrimaryAction),
            ) {
                Text(
                    text = if (sessionState.isActiveSession) "回到训练" else "立即开练",
                    style = MaterialTheme.typography.labelLarge,
                    color = StepBeatPalette.PureWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "知道了", color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun NoticeItemCard(
    bgColor: Color,
    title: String,
    desc: String,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.MetricCard,
        color = bgColor,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkBlack,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun WeeklyCheckInCard(weeklySummary: WeeklyCheckInSummary) {
    val colors = StepBeatTheme.colors
    val days = listOf("一", "二", "三", "四", "五", "六", "日")
    val checkedIndices = weeklySummary.checkedDayIndices

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本周打卡",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack,
                )
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.subtleChipBg,
                ) {
                    Text(
                        text = if (weeklySummary.streakDays > 0) {
                            "已连续打卡 ${weeklySummary.streakDays} 天 🔥"
                        } else {
                            "今日待打卡 🔥"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                days.forEachIndexed { idx, dayLabel ->
                    val checked = idx in checkedIndices
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (checked) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.apricotOrange),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedCheckmarkCanvas(
                                    modifier = Modifier.size(24.dp),
                                    strokeColor = StepBeatPalette.PureWhite,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.size(38.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = colors.dashedOutline,
                                        style = Stroke(
                                            width = 3.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f),
                                        ),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (checked) colors.inkBlack else colors.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCourseCard(
    title: String,
    subtitle: String,
    badgeText: String,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    illustration: @Composable () -> Unit,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = modifier
            .heightIn(min = 206.dp)
            .clip(StepBeatRadii.StandardCard)
            .clickable(onClick = onClick),
        shape = StepBeatRadii.StandardCard,
        color = backgroundColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = colors.inkBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.inkBlack,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = colors.inkBlack.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            illustration()
        }
    }
}
