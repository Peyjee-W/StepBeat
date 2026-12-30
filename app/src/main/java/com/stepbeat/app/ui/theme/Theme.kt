package com.stepbeat.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object StepBeatPalette {
    val CanvasBackground = Color(0xFFF8F9FB)
    val CardSurface = Color(0xFFFFFFFF)
    val CardStroke = Color(0xFFECEEF2)
    val SubtleChipBg = Color(0xFFEEF0F4)
    val ChartBarInactive = Color(0xFFE4E7EE)
    val DashedOutline = Color(0xFFD5D9E2)

    val Periwinkle = Color(0xFF9EB1F6)
    val Lavender = Color(0xFFDFB5F5)
    val LavenderSoft = Color(0xFFE5C1F8)
    val ApricotOrange = Color(0xFFF2A359)

    val PastelLavender = Color(0xFFF3E6FC)
    val PastelBlue = Color(0xFFE9F0FE)
    val PastelMint = Color(0xFFEBF7F0)
    val PastelApricot = Color(0xFFFDEEE0)

    val InkBlack = Color(0xFF111111)
    val PureWhite = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF111111)
    val TextSecondary = Color(0xFF5F6573)
    val TextMuted = Color(0xFF8E95A3)
}

@Immutable
data class StepBeatExtendedColors(
    val canvas: Color = StepBeatPalette.CanvasBackground,
    val cardBorder: Color = StepBeatPalette.CardStroke,
    val subtleChipBg: Color = StepBeatPalette.SubtleChipBg,
    val chartBarInactive: Color = StepBeatPalette.ChartBarInactive,
    val dashedOutline: Color = StepBeatPalette.DashedOutline,
    val periwinkle: Color = StepBeatPalette.Periwinkle,
    val lavender: Color = StepBeatPalette.Lavender,
    val lavenderSoft: Color = StepBeatPalette.LavenderSoft,
    val apricotOrange: Color = StepBeatPalette.ApricotOrange,
    val pastelLavender: Color = StepBeatPalette.PastelLavender,
    val pastelBlue: Color = StepBeatPalette.PastelBlue,
    val pastelMint: Color = StepBeatPalette.PastelMint,
    val pastelApricot: Color = StepBeatPalette.PastelApricot,
    val inkBlack: Color = StepBeatPalette.InkBlack,
    val textSecondary: Color = StepBeatPalette.TextSecondary,
    val textMuted: Color = StepBeatPalette.TextMuted,
)

val LocalStepBeatColors = staticCompositionLocalOf { StepBeatExtendedColors() }

private val StepBeatLightColorScheme = lightColorScheme(
    primary = StepBeatPalette.InkBlack,
    onPrimary = StepBeatPalette.PureWhite,
    primaryContainer = StepBeatPalette.Periwinkle,
    onPrimaryContainer = StepBeatPalette.InkBlack,
    secondary = StepBeatPalette.Lavender,
    onSecondary = StepBeatPalette.InkBlack,
    secondaryContainer = StepBeatPalette.PastelLavender,
    onSecondaryContainer = StepBeatPalette.InkBlack,
    tertiary = StepBeatPalette.ApricotOrange,
    onTertiary = StepBeatPalette.InkBlack,
    tertiaryContainer = StepBeatPalette.PastelApricot,
    onTertiaryContainer = StepBeatPalette.InkBlack,
    background = StepBeatPalette.CanvasBackground,
    onBackground = StepBeatPalette.TextPrimary,
    surface = StepBeatPalette.CardSurface,
    onSurface = StepBeatPalette.TextPrimary,
    surfaceVariant = StepBeatPalette.SubtleChipBg,
    onSurfaceVariant = StepBeatPalette.TextSecondary,
    outline = StepBeatPalette.CardStroke,
    outlineVariant = StepBeatPalette.DashedOutline,
)

object StepBeatRadii {
    val MetricCard = RoundedCornerShape(20.dp)
    val StandardCard = RoundedCornerShape(24.dp)
    val HeroCard = RoundedCornerShape(28.dp)
    val Pill = CircleShape
}

val StepBeatShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = StepBeatRadii.MetricCard,
    large = StepBeatRadii.StandardCard,
    extraLarge = StepBeatRadii.HeroCard,
)

private val StepBeatFontFamily = FontFamily.SansSerif

val StepBeatTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

object StepBeatTheme {
    val colors: StepBeatExtendedColors
        @Composable
        get() = LocalStepBeatColors.current
}

@Composable
fun StepBeatTheme(
    content: @Composable () -> Unit,
) {
    val currentDensity = LocalDensity.current
    val adaptiveDensity = Density(
        density = currentDensity.density,
        // 允许系统正常/大号字体自然放大（最高 1.35x），同时避免极端 2.0x 老年字号把多列卡片和底栏撑裂
        fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.35f),
    )
    CompositionLocalProvider(
        LocalStepBeatColors provides StepBeatExtendedColors(),
        LocalDensity provides adaptiveDensity,
    ) {
        MaterialTheme(
            colorScheme = StepBeatLightColorScheme,
            typography = StepBeatTypography,
            shapes = StepBeatShapes,
            content = content,
        )
    }
}
