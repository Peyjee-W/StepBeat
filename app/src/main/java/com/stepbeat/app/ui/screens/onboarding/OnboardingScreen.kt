package com.stepbeat.app.ui.screens.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stepbeat.app.domain.model.PetMood
import com.stepbeat.app.domain.model.PetSpecies
import com.stepbeat.app.domain.model.TerrariumAltitudeLayer
import com.stepbeat.app.ui.illustrations.PetTerrariumCanvas
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    initialStepsPerFloor: Int,
    initialWeightKg: Int,
    initialPetType: String,
    onPreviewOneBeat: () -> Unit,
    onComplete: (stepsPerFloor: Int, weightKg: Int, petType: String) -> Unit,
    onSkip: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var stepsPerFloor by remember { mutableIntStateOf(initialStepsPerFloor) }
    var weightKg by remember { mutableIntStateOf(initialWeightKg) }
    var selectedPet by remember { mutableStateOf(initialPetType) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        // 顶栏：页面进度胶囊 + 右上角「跳过」
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(if (active) 24.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (active) colors.inkBlack else colors.dashedOutline),
                    )
                }
            }

            Surface(
                shape = StepBeatRadii.Pill,
                color = colors.subtleChipBg,
                modifier = Modifier
                    .clip(StepBeatRadii.Pill)
                    .clickable(onClick = onSkip),
            ) {
                Text(
                    text = "跳过",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 3 页全屏矢量动画引导
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            when (page) {
                0 -> OnboardingPageBeat(onPreviewOneBeat = onPreviewOneBeat)
                1 -> OnboardingPageStairTech()
                else -> OnboardingPageQuickSetup(
                    stepsPerFloor = stepsPerFloor,
                    weightKg = weightKg,
                    selectedPet = selectedPet,
                    onStepsChange = { stepsPerFloor = it },
                    onWeightChange = { weightKg = it },
                    onSelectPet = { selectedPet = it },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 底部纯黑主行动按钮
        Surface(
            shape = StepBeatRadii.Pill,
            color = colors.inkBlack,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(StepBeatRadii.Pill)
                .clickable {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onComplete(stepsPerFloor, weightKg, selectedPet)
                    }
                },
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (pagerState.currentPage < 2) "继续了解 →" else "开启我的第一场爬楼",
                    style = MaterialTheme.typography.titleMedium,
                    color = StepBeatPalette.PureWhite,
                )
            }
        }
    }
}

/** 第 1 页：把楼梯间变成爬楼机（长春花蓝脉冲台阶动画 + 试听一拍） */
@Composable
private fun OnboardingPageBeat(onPreviewOneBeat: () -> Unit) {
    val colors = StepBeatTheme.colors
    val infinite = rememberInfiniteTransition(label = "beat_loop")
    val loopPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val tapBurst = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            shape = StepBeatRadii.HeroCard,
            color = colors.periwinkle,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.48f
                    val baseR = size.minDimension * 0.24f
                    val ink = StepBeatPalette.InkBlack
                    val stroke = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                    // 循环脉冲白环
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - loopPhase) * 0.7f),
                        radius = baseR * (0.9f + loopPhase * 1.15f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 8f),
                    )
                    if (tapBurst.value > 0f && tapBurst.value < 1f) {
                        drawCircle(
                            color = StepBeatPalette.ApricotOrange.copy(alpha = (1f - tapBurst.value) * 0.95f),
                            radius = baseR * (0.9f + tapBurst.value * 1.35f),
                            center = Offset(cx, cy),
                            style = Stroke(width = 12f),
                        )
                    }

                    // 4 级悬浮白色台阶
                    val bounce = kotlin.math.sin(loopPhase * Math.PI).toFloat() * 14f
                    for (i in 0..3) {
                        val sx = size.width * (0.20f + i * 0.16f)
                        val sy = size.height * (0.76f - i * 0.11f)
                        drawRoundRect(Color.White, Offset(sx, sy), Size(size.width * 0.16f, 22f), CornerRadius(8f, 8f))
                        drawRoundRect(ink, Offset(sx, sy), Size(size.width * 0.16f, 22f), CornerRadius(8f, 8f), style = stroke)
                    }

                    // 随节拍跃动的极简线条小人
                    val rx = cx
                    val ry = cy - bounce
                    drawCircle(Color.White, radius = 24f, center = Offset(rx, ry - 48f))
                    drawCircle(ink, radius = 24f, center = Offset(rx, ry - 48f), style = stroke)
                    drawLine(ink, Offset(rx, ry - 24f), Offset(rx - 4f, ry + 26f), 7f, StrokeCap.Round)
                    drawLine(ink, Offset(rx, ry - 12f), Offset(rx + 36f, ry - 28f), 6f, StrokeCap.Round)
                    drawLine(ink, Offset(rx, ry - 12f), Offset(rx - 32f, ry + 8f), 6f, StrokeCap.Round)
                    drawLine(ink, Offset(rx - 4f, ry + 26f), Offset(rx + 28f, ry + 54f), 7f, StrokeCap.Round)
                    drawLine(ink, Offset(rx - 4f, ry + 26f), Offset(rx - 32f, ry + 66f), 7f, StrokeCap.Round)
                }

                Surface(
                    shape = StepBeatRadii.Pill,
                    color = colors.inkBlack,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                        .clip(StepBeatRadii.Pill)
                        .clickable {
                            onPreviewOneBeat()
                            scope.launch {
                                tapBurst.snapTo(0f)
                                tapBurst.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = StepBeatPalette.PureWhite,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "试听一拍（滴声 + 短震）",
                            style = MaterialTheme.typography.labelLarge,
                            color = StepBeatPalette.PureWhite,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "把楼梯间变成爬楼机",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.inkBlack,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "20 档精准步频零漂移发声，支持电子滴声、音游鼓点与木鱼，叠加在音乐播客之上不打断。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 第 2 页：专为真实楼道设计的黑科技（香芋紫位移动画演示乘梯缓冲与蓝牙盲操） */
@Composable
private fun OnboardingPageStairTech() {
    val colors = StepBeatTheme.colors
    val infinite = rememberInfiniteTransition(label = "tech_loop")
    val elevatorOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "elev",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            shape = StepBeatRadii.HeroCard,
            color = colors.lavender,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ink = StepBeatPalette.InkBlack
                    val stroke = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                    // 左侧：电梯井与平滑下行轿厢
                    val shaftLeft = size.width * 0.14f
                    val shaftTop = size.height * 0.18f
                    val shaftW = size.width * 0.24f
                    val shaftH = size.height * 0.62f
                    drawRoundRect(
                        Color.White.copy(alpha = 0.55f),
                        Offset(shaftLeft, shaftTop),
                        Size(shaftW, shaftH),
                        CornerRadius(20f, 20f),
                    )
                    drawRoundRect(ink, Offset(shaftLeft, shaftTop), Size(shaftW, shaftH), CornerRadius(20f, 20f), style = stroke)

                    val cabH = shaftH * 0.34f
                    val cabY = shaftTop + 14f + (shaftH - cabH - 28f) * elevatorOffset
                    drawRoundRect(
                        StepBeatPalette.ApricotOrange,
                        Offset(shaftLeft + 12f, cabY),
                        Size(shaftW - 24f, cabH),
                        CornerRadius(14f, 14f),
                    )
                    drawRoundRect(ink, Offset(shaftLeft + 12f, cabY), Size(shaftW - 24f, cabH), CornerRadius(14f, 14f), style = stroke)

                    // 右侧：蓝牙耳机圆弧 + 声波脉冲
                    val hx = size.width * 0.68f
                    val hy = size.height * 0.50f
                    val hr = size.minDimension * 0.20f
                    val arcPath = Path().apply {
                        moveTo(hx - hr, hy + 10f)
                        quadraticTo(hx - hr, hy - hr * 1.1f, hx, hy - hr * 1.1f)
                        quadraticTo(hx + hr, hy - hr * 1.1f, hx + hr, hy + 10f)
                    }
                    drawPath(arcPath, ink, style = Stroke(width = 10f, cap = StrokeCap.Round))
                    drawRoundRect(Color.White, Offset(hx - hr - 14f, hy - 8f), Size(28f, 52f), CornerRadius(14f, 14f))
                    drawRoundRect(ink, Offset(hx - hr - 14f, hy - 8f), Size(28f, 52f), CornerRadius(14f, 14f), style = stroke)
                    drawRoundRect(Color.White, Offset(hx + hr - 14f, hy - 8f), Size(28f, 52f), CornerRadius(14f, 14f))
                    drawRoundRect(ink, Offset(hx + hr - 14f, hy - 8f), Size(28f, 52f), CornerRadius(14f, 14f), style = stroke)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(shape = StepBeatRadii.Pill, color = StepBeatPalette.CardSurface) {
                        Text(
                            text = "🛗 气压自动乘梯缓冲",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                    Surface(shape = StepBeatRadii.Pill, color = colors.inkBlack) {
                        Text(
                            text = "🎧 切歌键盲操升降档",
                            style = MaterialTheme.typography.labelMedium,
                            color = StepBeatPalette.PureWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "专为真实楼道设计的黑科技",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.inkBlack,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "下楼自动护膝提醒、进电梯自动暂停、锁屏揣兜用耳机切歌键盲操调档，全程解放双手。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 第 3 页：10 秒快速初始化（台阶数 + 体重 + 领养线条小宠） */
@Composable
private fun OnboardingPageQuickSetup(
    stepsPerFloor: Int,
    weightKg: Int,
    selectedPet: String,
    onStepsChange: (Int) -> Unit,
    onWeightChange: (Int) -> Unit,
    onSelectPet: (String) -> Unit,
) {
    val colors = StepBeatTheme.colors
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.StandardCard,
            color = colors.apricotOrange,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("10 秒专属初始化", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp), color = colors.inkBlack)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "校准常用楼栋台阶并领养你的第一只陪爬线条小宠",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkBlack.copy(alpha = 0.78f),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 校准参数白卡
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = StepBeatRadii.StandardCard,
            color = StepBeatPalette.CardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("常用楼栋 · 每层台阶数", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                    Text("$stepsPerFloor 阶", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                }
                Slider(
                    value = stepsPerFloor.toFloat(),
                    onValueChange = { onStepsChange(it.roundToInt()) },
                    valueRange = 12f..26f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.inkBlack,
                        activeTrackColor = colors.inkBlack,
                        inactiveTrackColor = colors.cardBorder,
                    ),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("个人体重（热量换算）", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                    Text("$weightKg kg", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
                }
                Slider(
                    value = weightKg.toFloat(),
                    onValueChange = { onWeightChange(it.roundToInt()) },
                    valueRange = 40f..120f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.inkBlack,
                        activeTrackColor = colors.inkBlack,
                        inactiveTrackColor = colors.cardBorder,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 领养陪爬线条小宠双选卡
        Text("领养你的陪爬线条小宠", style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PetAdoptionOptionCard(
                title = "线条小狗",
                subtitle = "元气陪跑汪",
                isDog = true,
                selected = selectedPet == "DOG",
                onClick = { onSelectPet("DOG") },
                modifier = Modifier.weight(1f),
            )
            PetAdoptionOptionCard(
                title = "线条小猫",
                subtitle = "轻盈高冷喵",
                isDog = false,
                selected = selectedPet == "CAT",
                onClick = { onSelectPet("CAT") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PetAdoptionOptionCard(
    title: String,
    subtitle: String,
    isDog: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StepBeatTheme.colors
    Surface(
        modifier = modifier
            .clip(StepBeatRadii.StandardCard)
            .clickable(onClick = onClick),
        shape = StepBeatRadii.StandardCard,
        color = if (selected) colors.pastelLavender else StepBeatPalette.CardSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.inkBlack else colors.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PetTerrariumCanvas(
                species = if (isDog) PetSpecies.DOG else PetSpecies.CAT,
                mood = PetMood.CELEBRATING,
                altitudeLayer = TerrariumAltitudeLayer.ROOFTOP,
                equipped = emptySet(),
                showBackground = false,
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.inkBlack)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
    }
}
