package com.stepbeat.app.ui.screens.report

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.core.health.TcxExporter
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.repository.LandmarkSpec
import com.stepbeat.app.domain.model.AchievementBadge
import com.stepbeat.app.domain.model.HandDrawnBadgeIcon
import com.stepbeat.app.ui.illustrations.LandmarkIllustration
import com.stepbeat.app.ui.illustrations.TrophyCelebrationIllustration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import com.stepbeat.app.ui.motion.MilestoneStarBurst
import com.stepbeat.app.ui.motion.ShimmerGlintOverlay
import com.stepbeat.app.ui.motion.WavyProgressIndicator
import com.stepbeat.app.ui.motion.rememberGyroParallaxOffset
import com.stepbeat.app.ui.motion.rememberReducedMotion
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlin.math.roundToInt

/**
 * 图 3 训练战报页：
 * - 香芋紫庆祝主卡 + 举杯小人插画
 * - 全程强度分布圆角柱状图（峰值暖杏橘高亮）
 * - 三列浅蓝/浅杏/浅薄荷数据小卡
 * - 地标累计进度卡（末端悬浮纯黑百分比胶囊）
 * - 底部纯黑通栏「保存并分享战报」按钮
 */
@Composable
fun ReportScreen(
    record: WorkoutRecordEntity,
    landmark: LandmarkSpec,
    accumulatedLandmarkMeters: Double,
    buildingCustomName: String? = null,
    buildingLatitude: Double? = null,
    buildingLongitude: Double? = null,
    showFoodRewardOnEnter: Boolean = false,
    droppedBadges: List<AchievementBadge> = emptyList(),
    onShareGhostChallenge: () -> Unit = {},
    onStartPostStretch: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val context = LocalContext.current
    var showStickerSheet by remember { mutableStateOf(false) }
    var currentFood by remember(record.id) { mutableStateOf(FoodBurnCatalog.bestMatchFor(record.caloriesKcal)) }
    var showFoodDialog by remember(record.id, showFoodRewardOnEnter) { mutableStateOf(showFoodRewardOnEnter) }

    val onShareClick = {
        val ok = ReportShareExporter.saveAndShareReport(
            context = context,
            record = record,
            landmark = landmark,
            accumulatedLandmarkMeters = accumulatedLandmarkMeters,
        )
        if (ok) {
            Toast.makeText(context, "战报长图已保存至相册并打开分享", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "生成战报失败，请重试", Toast.LENGTH_SHORT).show()
        }
    }

    val mins = record.durationSeconds / 60
    val secs = record.durationSeconds % 60
    val formattedDuration = "%02d:%02d".format(mins, secs)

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
        // 1. 顶栏：< 返回 + 训练战报 + 分享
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
                text = "训练战报",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                color = colors.inkBlack,
            )

            Surface(
                shape = CircleShape,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onShareClick),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "分享战报",
                        tint = colors.inkBlack,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 2. 香芋紫庆祝主卡（陀螺仪微视差 + 新纪录星星粒子爆发）
        val heroParallax = rememberGyroParallaxOffset(maxOffsetPx = 10f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 192.dp)
                .clip(StepBeatRadii.HeroCard)
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.lavender, colors.lavenderSoft),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            if (record.isNewPb) {
                ShimmerGlintOverlay(modifier = Modifier.matchParentSize())
                MilestoneStarBurst(
                    triggerKey = record.id.toInt().coerceAtLeast(1),
                    modifier = Modifier.matchParentSize(),
                )
            }
            TrophyCelebrationIllustration(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 136.dp, height = 144.dp)
                    .graphicsLayer {
                        translationX = heroParallax.x
                        translationY = heroParallax.y
                    },
            )

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.64f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.inkBlack,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (record.isNewPb) "新纪录！突破自我" else "太棒了！攀登完成",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkBlack,
                        maxLines = 1,
                    )
                }

                if (record.isNewPb) {
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "🏆 NEW PB",
                            style = MaterialTheme.typography.labelSmall,
                            color = StepBeatPalette.PureWhite,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${record.completedFloors}",
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.inkBlack,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "层",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                ) {
                    Text(
                        text = "均速 ${record.averageSpm} SPM · ${"%.1f".format(record.elevationMeters)} m",
                        style = MaterialTheme.typography.labelMedium,
                        color = StepBeatPalette.PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 2.5 练后「消耗美食」成就留存徽章（点击可随时重看/切换食物）
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StepBeatRadii.MetricCard)
                .clickable { showFoodDialog = true },
            shape = StepBeatRadii.MetricCard,
            color = currentFood.cardColor,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = FoodBurnCatalog.formatAchievementText(record.caloriesKcal, currentFood),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkBlack,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = StepBeatRadii.Pill,
                    color = StepBeatPalette.CardSurface,
                    modifier = Modifier
                        .clip(StepBeatRadii.Pill)
                        .clickable { currentFood = FoodBurnCatalog.nextFood(currentFood, record.caloriesKcal) },
                ) {
                    Text(
                        text = "换一个",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkBlack,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // 2.8 彩蛋成就徽章盲盒掉落卡（支持印在透明贴纸与搭子主页）
        if (droppedBadges.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = StepBeatRadii.StandardCard,
                color = StepBeatPalette.CardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎁 彩蛋徽章掉落！", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                        Surface(shape = StepBeatRadii.Pill, color = colors.pastelLavender) {
                            Text(
                                text = "可印在透明贴纸上",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkBlack,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                    droppedBadges.forEach { badge ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = StepBeatRadii.MetricCard,
                            color = badge.bgColor,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = StepBeatPalette.CardSurface,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        HandDrawnBadgeIcon(badge = badge, modifier = Modifier.size(28.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(badge.title, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                                    Text(badge.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. 全程强度分布圆角柱状图卡片（< 2 分钟自动切换为每 10 秒粒度）
        FullSessionIntensityCard(
            minuteLevels = record.parsedMinuteLevels(),
            durationSeconds = record.durationSeconds,
            peakLevel = record.peakLevel,
        )

        // 4. 三列浅色马卡龙 KPI 卡（总时长 / 总台阶 / 消耗）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReportKpiCard(
                label = "总时长",
                value = formattedDuration,
                unit = "",
                icon = Icons.Rounded.Timer,
                bgColor = colors.pastelBlue,
                modifier = Modifier.weight(1f),
            )
            ReportKpiCard(
                label = "总台阶",
                value = "${record.totalSteps}",
                unit = "步",
                icon = Icons.Rounded.Stairs,
                bgColor = colors.pastelApricot,
                modifier = Modifier.weight(1f),
            )
            ReportKpiCard(
                label = "消耗",
                value = "${record.caloriesKcal}",
                unit = "kcal",
                icon = Icons.Rounded.LocalFireDepartment,
                bgColor = colors.pastelMint,
                modifier = Modifier.weight(1f),
            )
        }

        // 5. 地标累计进度卡（东方明珠等 + 末端悬浮纯黑百分比胶囊）
        LandmarkProgressCard(
            landmark = landmark,
            accumulatedMeters = accumulatedLandmarkMeters,
        )

        // 5.5 练后 3 分钟「不粗小腿」语音拉伸闭环入口
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(StepBeatRadii.StandardCard)
                .clickable(onClick = onStartPostStretch),
            shape = StepBeatRadii.StandardCard,
            color = colors.pastelMint,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "练后 3 分钟 · 防粗小腿语音拉伸",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkBlack,
                    )
                    Text(
                        text = "腓肠肌 / 比目鱼肌 / 股四头肌科学放松引导",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
                Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                    Text(
                        text = "开始 →",
                        style = MaterialTheme.typography.labelMedium,
                        color = StepBeatPalette.PureWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 5.8 透明底战报贴纸 & 标准 .TCX & 影子战书口令
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.pastelLavender,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(StepBeatRadii.Pill)
                    .clickable { showStickerSheet = true },
            ) {
                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text("✨ 透明贴纸", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.pastelApricot,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onShareGhostChallenge),
            ) {
                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text("⚔️ 影子战书", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.pastelBlue,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(StepBeatRadii.Pill)
                    .clickable {
                        val ok = TcxExporter.exportAndShareTcx(context, record)
                        if (!ok) {
                            Toast.makeText(context, "导出 .TCX 失败，请重试", Toast.LENGTH_SHORT).show()
                        }
                    },
            ) {
                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text("📤 .TCX", style = MaterialTheme.typography.labelMedium, color = colors.inkBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 6. 底部纯黑全圆角通栏按钮：「保存并分享战报」
        Surface(
            shape = StepBeatRadii.Pill,
            color = colors.inkBlack,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(StepBeatRadii.Pill)
                .clickable(onClick = onShareClick),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "保存并分享战报",
                    style = MaterialTheme.typography.titleMedium,
                    color = StepBeatPalette.PureWhite,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    tint = StepBeatPalette.PureWhite,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }

    if (showFoodDialog) {
        FoodBurnRewardDialog(
            caloriesKcal = record.caloriesKcal,
            food = currentFood,
            onSwitchFood = { currentFood = FoodBurnCatalog.nextFood(currentFood, record.caloriesKcal) },
            onAccept = { showFoodDialog = false },
        )
    }

    if (showStickerSheet) {
        TransparentStickerSheet(
            record = record,
            landmark = landmark,
            accumulatedMeters = accumulatedLandmarkMeters,
            buildingCustomName = buildingCustomName,
            buildingLatitude = buildingLatitude,
            buildingLongitude = buildingLongitude,
            badges = droppedBadges,
            onDismiss = { showStickerSheet = false },
        )
    }
}

@Composable
private fun FullSessionIntensityCard(
    minuteLevels: List<Int>,
    durationSeconds: Int,
    peakLevel: Int,
) {
    val colors = StepBeatTheme.colors
    val isShortSession = durationSeconds < 120
    val rawLevels = minuteLevels.ifEmpty { listOf(peakLevel.coerceAtLeast(1)) }
    val bars: List<Int> = remember(rawLevels, durationSeconds, peakLevel) {
        if (!isShortSession) {
            rawLevels
        } else {
            val bucketCount = (durationSeconds / 10).coerceIn(6, 12)
            val baseLvl = rawLevels.first().coerceIn(1, 20)
            val endLvl = rawLevels.last().coerceIn(1, 20)
            List(bucketCount) { idx ->
                val frac = if (bucketCount <= 1) 1f else idx.toFloat() / (bucketCount - 1)
                val interp = (baseLvl + (endLvl - baseLvl) * frac).roundToInt()
                val peakBoost = if (idx == bucketCount - 2 || idx == bucketCount / 2) peakLevel else interp
                peakBoost.coerceIn(1, 20)
            }
        }
    }
    val peakThreshold = (peakLevel - 1).coerceAtLeast(10)
    val reducedMotion = rememberReducedMotion()
    val chartGrow = remember(bars) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(bars, reducedMotion) {
        if (!reducedMotion) {
            chartGrow.snapTo(0f)
            chartGrow.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
        }
    }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = colors.inkBlack,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isShortSession) "短时强度分布 (每10秒)" else "全程强度分布",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkBlack,
                    )
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                ) {
                    Text(
                        text = "峰值 Level $peakLevel",
                        style = MaterialTheme.typography.labelMedium,
                        color = StepBeatPalette.PureWhite,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
            ) {
                val w = size.width
                val h = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(0.22f, 0.52f, 0.82f).forEach { frac ->
                    drawLine(
                        color = colors.cardBorder,
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 2f,
                        pathEffect = dash,
                    )
                }

                val slotW = w / bars.size.coerceAtLeast(1)
                val barW = (slotW * 0.56f).coerceIn(6f, 20f)
                val corner = CornerRadius(barW / 2f, barW / 2f)

                bars.forEachIndexed { idx, lvl ->
                    val staggerStart = (idx.toFloat() / bars.size.coerceAtLeast(1)) * 0.45f
                    val localProgress = ((chartGrow.value - staggerStart) / (1f - staggerStart).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                    val ratio = (lvl / 20f).coerceIn(0.18f, 1.0f) * localProgress
                    val barH = (h * ratio).coerceAtLeast(barW * 0.6f)
                    val left = idx * slotW + (slotW - barW) / 2f
                    val isHigh = lvl >= 12 || lvl >= peakThreshold
                    drawRoundRect(
                        color = if (isHigh) colors.apricotOrange else colors.periwinkle,
                        topLeft = Offset(left, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = corner,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isShortSession) {
                    val maxSec = durationSeconds.coerceAtLeast(10)
                    val ticks = listOf(0, maxSec / 3, (maxSec * 2) / 3, maxSec).distinct()
                    ticks.forEachIndexed { idx, sec ->
                        Text(
                            text = if (idx == ticks.lastIndex) "${sec}秒" else "${sec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                        )
                    }
                } else {
                    val totalMin = bars.size
                    val ticks = listOf(0, totalMin / 4, totalMin / 2, (totalMin * 3) / 4, totalMin).distinct()
                    ticks.forEachIndexed { idx, tick ->
                        Text(
                            text = if (idx == ticks.lastIndex) "$tick 分钟" else "$tick",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = modifier.heightIn(min = 86.dp),
        shape = StepBeatRadii.MetricCard,
        color = bgColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.inkBlack,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = colors.inkBlack,
                    maxLines = 1,
                )
                if (unit.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkBlack,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LandmarkProgressCard(
    landmark: LandmarkSpec,
    accumulatedMeters: Double,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    val ratio = (accumulatedMeters / landmark.heightMeters.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val percent = (ratio * 100f).roundToInt()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = StepBeatRadii.StandardCard,
        color = StepBeatPalette.CardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LandmarkIllustration(
                landmarkId = landmark.id,
                modifier = Modifier.size(width = 68.dp, height = 84.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${landmark.name}累计进度",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkBlack,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${accumulatedMeters.roundToInt()}m / ${landmark.heightMeters}m",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val trackWidth = maxWidth
                    val pillWidth = 50.dp
                    val clampedOffset = ((trackWidth - pillWidth) * ratio).coerceAtLeast(0.dp)

                    // 流动正弦波浪进度条
                    WavyProgressIndicator(
                        progress = ratio.coerceAtLeast(0.06f),
                        activeColor = colors.periwinkle,
                        trackColor = colors.cardBorder,
                        strokeWidth = 7.dp,
                        waveAmplitude = 2.5.dp,
                        speedMultiplier = 1.0f,
                    )

                    // 悬浮纯黑百分比胶囊
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .offset(x = clampedOffset)
                            .width(pillWidth)
                            .height(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = StepBeatPalette.PureWhite,
                            )
                        }
                    }
                }
            }
        }
    }
}
