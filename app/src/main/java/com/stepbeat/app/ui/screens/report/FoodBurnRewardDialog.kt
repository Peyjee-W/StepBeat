package com.stepbeat.app.ui.screens.report

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import androidx.compose.ui.window.Dialog
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatRadii
import com.stepbeat.app.ui.theme.StepBeatTheme
import kotlin.math.abs

enum class FoodVisualType { MILK_TEA, BOWL, SAUSAGE, EGG_TART, CHICKEN, CAKE, COFFEE, HOTPOT }

data class BurnFoodItem(
    val id: String,
    val name: String,
    val unit: String,
    val kcalPerUnit: Int,
    val visual: FoodVisualType,
    val cardColor: Color,
)

object FoodBurnCatalog {
    val ALL: List<BurnFoodItem> = listOf(
        BurnFoodItem("half_tea", "半糖珍珠奶茶", "杯", 260, FoodVisualType.MILK_TEA, StepBeatPalette.PastelLavender),
        BurnFoodItem("full_tea", "全糖珍珠奶茶", "杯", 380, FoodVisualType.MILK_TEA, StepBeatPalette.PastelApricot),
        BurnFoodItem("luosifen", "一碗螺蛳粉", "碗", 480, FoodVisualType.BOWL, StepBeatPalette.PastelApricot),
        BurnFoodItem("sausage", "脆皮烤肠", "根", 210, FoodVisualType.SAUSAGE, StepBeatPalette.PastelMint),
        BurnFoodItem("egg_tart", "葡式蛋挞", "个", 185, FoodVisualType.EGG_TART, StepBeatPalette.PastelApricot),
        BurnFoodItem("chicken", "香酥炸鸡腿", "只", 310, FoodVisualType.CHICKEN, StepBeatPalette.PastelLavender),
        BurnFoodItem("cake", "奶油小蛋糕", "块", 340, FoodVisualType.CAKE, StepBeatPalette.PastelBlue),
        BurnFoodItem("coffee", "冰美式加厚乳", "杯", 160, FoodVisualType.COFFEE, StepBeatPalette.PastelMint),
        BurnFoodItem("hotpot", "牛油火锅", "顿", 650, FoodVisualType.HOTPOT, StepBeatPalette.PastelApricot),
    )

    /** 自动匹配最接近 0.8~2.5 倍数量的美食 */
    fun bestMatchFor(kcal: Int): BurnFoodItem {
        val safeKcal = kcal.coerceAtLeast(20)
        val inSweetSpot = ALL.filter { f ->
            val ratio = safeKcal.toDouble() / f.kcalPerUnit
            ratio in 0.8..2.5
        }
        val pool = inSweetSpot.ifEmpty { ALL }
        return pool.minByOrNull { f -> abs((safeKcal.toDouble() / f.kcalPerUnit) - 1.25) } ?: ALL.first()
    }

    fun nextFood(current: BurnFoodItem): BurnFoodItem {
        val idx = ALL.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        return ALL[(idx + 1) % ALL.size]
    }

    fun formatAchievementText(kcal: Int, food: BurnFoodItem): String {
        val qty = (kcal.toDouble() / food.kcalPerUnit).coerceAtLeast(0.1)
        return "🔥 刚刚燃烧 $kcal kcal ≈ 彻底消灭了 ${"%.1f".format(qty)} ${food.unit}${food.name}！"
    }
}

/**
 * 练后「消耗美食」惊喜换算弹窗（弹性缩放动效 + 极简手绘美食线条图标 + 换个食物看看）
 */
@Composable
fun FoodBurnRewardDialog(
    caloriesKcal: Int,
    food: BurnFoodItem,
    onSwitchFood: () -> Unit,
    onAccept: () -> Unit,
) {
    val colors = StepBeatTheme.colors
    val scale = remember { Animatable(0.76f) }

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val qty = (caloriesKcal.toDouble() / food.kcalPerUnit).coerceAtLeast(0.1)

    Dialog(onDismissRequest = onAccept) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .scale(scale.value),
            shape = StepBeatRadii.HeroCard,
            color = StepBeatPalette.CardSurface,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(shape = StepBeatRadii.Pill, color = colors.apricotOrange) {
                    Text(
                        text = "✨ 练后热量惊喜换算",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkBlack,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 马卡龙美食线条插画圆角盒
                Surface(
                    shape = StepBeatRadii.StandardCard,
                    color = food.cardColor,
                    modifier = Modifier.size(124.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        HandDrawnFoodIllustration(
                            visual = food.visual,
                            modifier = Modifier.size(86.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "彻底消灭了 ${"%.1f".format(qty)} ${food.unit}${food.name}！",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkBlack,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "🔥 刚刚燃烧 $caloriesKcal kcal（约 ${food.kcalPerUnit} kcal / ${food.unit}）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.subtleChipBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onSwitchFood),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("换个食物看看", style = MaterialTheme.typography.labelLarge, color = colors.inkBlack)
                        }
                    }

                    Surface(
                        shape = StepBeatRadii.Pill,
                        color = colors.inkBlack,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .clip(StepBeatRadii.Pill)
                            .clickable(onClick = onAccept),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("收下成就，查看战报", style = MaterialTheme.typography.labelLarge, color = StepBeatPalette.PureWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HandDrawnFoodIllustration(
    visual: FoodVisualType,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ink = StepBeatPalette.InkBlack
        val lineW = (w * 0.045f).coerceIn(3f, 5f)
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (visual) {
            FoodVisualType.MILK_TEA, FoodVisualType.COFFEE -> {
                // 吸管
                drawLine(ink, Offset(w * 0.54f, h * 0.08f), Offset(w * 0.48f, h * 0.28f), lineW * 1.2f, StrokeCap.Round)
                // 杯盖
                drawRoundRect(Color.White, Offset(w * 0.20f, h * 0.26f), Size(w * 0.60f, h * 0.11f), CornerRadius(12f, 12f))
                drawRoundRect(ink, Offset(w * 0.20f, h * 0.26f), Size(w * 0.60f, h * 0.11f), CornerRadius(12f, 12f), style = stroke)
                // 杯身
                val cup = Path().apply {
                    moveTo(w * 0.25f, h * 0.37f)
                    lineTo(w * 0.75f, h * 0.37f)
                    lineTo(w * 0.67f, h * 0.88f)
                    lineTo(w * 0.33f, h * 0.88f)
                    close()
                }
                drawPath(cup, Color.White)
                drawPath(cup, ink, style = stroke)
                // 珍珠圆点
                if (visual == FoodVisualType.MILK_TEA) {
                    listOf(
                        Offset(w * 0.42f, h * 0.78f),
                        Offset(w * 0.54f, h * 0.80f),
                        Offset(w * 0.48f, h * 0.69f),
                        Offset(w * 0.60f, h * 0.72f),
                    ).forEach { drawCircle(ink, radius = w * 0.042f, center = it) }
                }
            }

            FoodVisualType.BOWL, FoodVisualType.HOTPOT -> {
                // 热气波浪
                for (dx in listOf(0.36f, 0.50f, 0.64f)) {
                    val steam = Path().apply {
                        moveTo(w * dx, h * 0.36f)
                        quadraticTo(w * (dx - 0.05f), h * 0.24f, w * dx, h * 0.14f)
                    }
                    drawPath(steam, ink, style = stroke)
                }
                // 大碗
                val bowl = Path().apply {
                    moveTo(w * 0.14f, h * 0.46f)
                    lineTo(w * 0.86f, h * 0.46f)
                    quadraticTo(w * 0.84f, h * 0.86f, w * 0.50f, h * 0.86f)
                    quadraticTo(w * 0.16f, h * 0.86f, w * 0.14f, h * 0.46f)
                    close()
                }
                drawPath(bowl, Color.White)
                drawPath(bowl, ink, style = stroke)
                drawLine(ink, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), lineW, StrokeCap.Round)
            }

            FoodVisualType.CAKE -> {
                val slice = Path().apply {
                    moveTo(w * 0.16f, h * 0.46f)
                    lineTo(w * 0.84f, h * 0.46f)
                    lineTo(w * 0.84f, h * 0.82f)
                    lineTo(w * 0.16f, h * 0.82f)
                    close()
                }
                drawPath(slice, Color.White)
                drawPath(slice, ink, style = stroke)
                drawLine(ink, Offset(w * 0.16f, h * 0.64f), Offset(w * 0.84f, h * 0.64f), lineW)
                drawCircle(StepBeatPalette.ApricotOrange, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.34f))
                drawCircle(ink, radius = w * 0.11f, center = Offset(w * 0.50f, h * 0.34f), style = stroke)
            }

            else -> {
                // 通用极简烤肠/蛋挞/炸鸡线条徽章
                drawOval(Color.White, Offset(w * 0.16f, h * 0.28f), Size(w * 0.68f, h * 0.48f))
                drawOval(ink, Offset(w * 0.16f, h * 0.28f), Size(w * 0.68f, h * 0.48f), style = stroke)
                drawLine(ink, Offset(w * 0.34f, h * 0.44f), Offset(w * 0.44f, h * 0.60f), lineW, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.54f, h * 0.44f), Offset(w * 0.64f, h * 0.60f), lineW, StrokeCap.Round)
            }
        }
    }
}
