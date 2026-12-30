# 阶拍（StepBeat）第一阶段：架构与视觉规范确认书

> 本文档为 **第一阶段（架构与视觉规范确认）** 交付物，严格对齐 3 张核心 UI 设计参考图与 Android 原生底层性能要求。

---

## 一、工程目录结构（`com.stepbeat.app`）

工程文档统一存放于 `docs/`。

```text
StepBeat/
├── docs/
│   └── stage1_architecture_spec.md         # 第一阶段架构与视觉规范文档（后续阶段文档亦归档于此）
├── gradle/
│   └── libs.versions.toml                  # 统一版本目录（Kotlin 2.x / Compose BOM / Room / DataStore）
├── build.gradle.kts
├── settings.gradle.kts
└── app/
    ├── build.gradle.kts                    # minSdk 26, targetSdk 35, compileSdk 35
    └── src/main/
        ├── AndroidManifest.xml             # 前台服务、WakeLock、震动、通知权限声明
        ├── res/
        │   ├── values/
        │   │   ├── strings.xml
        │   │   └── themes.xml              # 启动页浅灰白底色与状态栏深色图标适配
        │   └── drawable/                   # 启动图标 / 通知栏纯白小图标
        └── java/com/stepbeat/app/
            ├── StepBeatApplication.kt      # 全局轻量 DI 容器（AppContainer）初始化
            ├── MainActivity.kt             # Edge-to-Edge 沉浸式单 Activity + 导航宿主 + 屏幕常亮控制
            │
            ├── core/                       # 原生底层核心引擎（零外部素材依赖）
            │   ├── audio/
            │   │   ├── SoundTimbre.kt          # 3 种音色枚举：电子滴声 / 木鱼 / 机械节拍器
            │   │   ├── BeatSoundSynthesizer.kt # 纯 Kotlin PCM 波形合成器（44.1kHz 16-bit Mono）
            │   │   └── MetronomeAudioPlayer.kt # 双轨轮转 AudioTrack (MODE_STATIC) 播放器
            │   ├── engine/
            │   │   ├── LevelSpec.kt            # Level 1-20 步频、间隔、METs 映射表
            │   │   ├── PrecisionClock.kt       # elapsedRealtimeNanos() 零漂移节拍调度线程
            │   │   └── WorkoutEngine.kt        # 状态机核心（自由/课程/地标、计步、层数、乘梯缓冲、热量）
            │   ├── haptics/
            │   │   └── HapticPulseEngine.kt    # VibrationEffect 短震动(28ms)与整层重音(60ms)
            │   ├── tts/
            │   │   └── VoiceCoachManager.kt    # 离线 TextToSpeech + 短时音频闪避 (MAY_DUCK)
            │   └── service/
            │       ├── WorkoutForegroundService.kt  # 前台保活服务 + PARTIAL_WAKE_LOCK
            │       └── WorkoutNotificationHelper.kt # 常驻通知栏（Level/层数/时长/暂停/缓冲）
            │
            ├── data/                       # 完全离线持久化层
            │   ├── datastore/
            │   │   └── UserPreferencesStore.kt # 阶梯校准（台阶数/阶高/体重）、音色、震动、TTS 开关
            │   ├── db/
            │   │   ├── StepBeatDatabase.kt     # Room 数据库入口
            │   │   ├── entity/
            │   │   │   ├── WorkoutRecordEntity.kt   # 运动记录 + 每分钟强度序列 JSON
            │   │   │   ├── CustomCourseEntity.kt    # 自定义课程实体
            │   │   │   └── LandmarkProgressEntity.kt# 地标累计攀升进度
            │   │   └── dao/
            │   │       ├── WorkoutRecordDao.kt
            │   │       ├── CustomCourseDao.kt
            │   │       └── LandmarkProgressDao.kt
            │   └── repository/
            │       ├── PresetCatalog.kt        # 内置预设课程（燃脂波浪/HIIT/登山）与地标库
            │       └── StepBeatRepository.kt   # 数据聚合仓库
            │
            ├── domain/model/               # 领域模型
            │   ├── WorkoutSessionState.kt      # 运动实时状态（StateFlow 暴露给 UI 与通知栏）
            │   ├── CoursePlan.kt               # 课程结构（每分钟 Level 列表、类型、时长）
            │   └── LandmarkChallenge.kt        # 地标模型（东方明珠 468m / 台北101 / 埃菲尔铁塔等）
            │
            └── ui/                         # Jetpack Compose 视觉层（严格对齐 3 张参考图）
                ├── theme/
                │   └── Theme.kt                # 浅色马卡龙色板、扩展色槽、超大圆角、排版系统
                ├── illustrations/              # 纯 Compose Canvas 极简黑白矢量线条插画
                │   ├── HomeIllustrations.kt    # 首页跑步爬楼小人、头像、火焰波浪阶梯、东方明珠塔
                │   ├── WorkoutIllustrations.kt # 仪表盘阶梯线条、声波音符、双脚印、山峰、火焰图标
                │   └── ReportIllustrations.kt  # 战报举杯庆祝小人、彩色点缀东方明珠塔
                ├── components/                 # 高复用美学组件
                │   ├── StepBeatBottomBar.kt    # 纯黑胶囊选中态底部导航栏（图 1）
                │   ├── IntensityBarChart.kt    # 圆角柱状强度曲线 + 悬浮黑气泡 / 峰值暖杏高亮（图 2 & 3）
                │   ├── MetronomePulseCard.kt   # 长春花蓝同心圆白环实时脉冲卡片（图 2）
                │   ├── HoldToConfirmPill.kt    # 长按 1.5s 解锁/暂停带进度环胶囊按钮（图 2）
                │   └── LandmarkProgressBar.kt  # 进度条 + 末端悬浮纯黑百分比胶囊（图 3）
                ├── navigation/
                │   └── StepBeatNavGraph.kt     # 路由管理（Home / Courses / History / Settings / Workout / Report / Editor）
                └── screens/
                    ├── home/                   # 首页（图 1：今日计划卡、本周打卡、筛选胶囊、双列卡片）
                    ├── workout/                # 核心运动仪表盘（图 2：计时、强度柱、脉冲卡、2×2数据卡、降速/加速双大键）
                    ├── report/                 # 训练战报页（图 3：香芋紫主卡、分布图、三列卡、地标进度、长图导出分享）
                    ├── courses/                # 课程中心 + 自定义课程拖拽编辑器（Phase 2）
                    ├── history/                # 历史记录与连续打卡统计（Phase 2）
                    └── settings/               # 阶梯校准（台阶数/阶高/体重）、音色试听、震动与语音开关
```

---

## 二、Gradle 依赖方案

采用 **零重型第三方库** 策略：音频、图表、插画、长图渲染全部基于 Android 原生 API 与 Jetpack Compose `Canvas` / `Picture`，包体极小、编译迅速、离线稳定。

### 1. `gradle/libs.versions.toml`

```toml
[versions]
agp = "8.7.3"
kotlin = "2.1.0"
ksp = "2.1.0-1.0.29"
coreKtx = "1.15.0"
lifecycle = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.12.01"
navigationCompose = "2.8.5"
room = "2.6.1"
datastore = "1.1.1"
coroutines = "1.9.0"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-lifecycle-service = { group = "androidx.lifecycle", name = "lifecycle-service", version.ref = "lifecycle" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }

androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }

androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }

androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

### 2. `app/build.gradle.kts` 关键配置

- `namespace = "com.stepbeat.app"` / `applicationId = "com.stepbeat.app"`
- `compileSdk = 35` / `minSdk = 26` / `targetSdk = 35`
- `JavaVersion.VERSION_17` + `compose = true`

---

## 三、Jetpack Compose `Theme.kt`（严格对齐 3 张参考图）

```kotlin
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = StepBeatFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

object StepBeatTheme {
    val colors: StepBeatExtendedColors
        @Composable
        get() = LocalStepBeatColors.current
}

@Composable
fun StepBeatTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalStepBeatColors provides StepBeatExtendedColors()
    ) {
        MaterialTheme(
            colorScheme = StepBeatLightColorScheme,
            typography = StepBeatTypography,
            shapes = StepBeatShapes,
            content = content
        )
    }
}
```

---

## 四、Level 1–20 步频对照表

线性公式：`SPM(L) = round(24 + (L - 1) * 131.0 / 19.0)`，默认校准参数：18 阶/层、16 cm/阶、65 kg。

| Level | 步频 (SPM) | 节拍间隔 (ms) | 速率 (层/分) | 垂直爬升 (m/min) | 预估 METs | 强度区间 | 战报柱色语义 |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **1** | 24 | 2500.0 | 1.33 | 3.84 | 4.3 | 热身恢复 | 长春花蓝 `#9EB1F6` |
| **2** | 31 | 1935.5 | 1.72 | 4.96 | 5.3 | 热身恢复 | 长春花蓝 `#9EB1F6` |
| **3** | 38 | 1578.9 | 2.11 | 6.08 | 6.3 | 热身恢复 | 长春花蓝 `#9EB1F6` |
| **4** | 45 | 1333.3 | 2.50 | 7.20 | 7.3 | 稳态燃脂 | 长春花蓝 `#9EB1F6` |
| **5** | 52 | 1153.8 | 2.89 | 8.32 | 8.3 | 稳态燃脂 | 长春花蓝 `#9EB1F6` |
| **6** | 58 | 1034.5 | 3.22 | 9.28 | 9.1 | 稳态燃脂 | 长春花蓝 `#9EB1F6` |
| **7** | 65 | 923.1 | 3.61 | 10.40 | 10.1 | 稳态燃脂 | 长春花蓝 `#9EB1F6` |
| **8** | **72** | **833.3** | **4.00** | **11.52** | **11.0** | 有氧耐力 | 长春花蓝 `#9EB1F6` |
| **9** | 79 | 759.5 | 4.39 | 12.64 | 12.0 | 有氧耐力 | 长春花蓝 `#9EB1F6` |
| **10** | 86 | 697.7 | 4.78 | 13.76 | 13.0 | 有氧耐力 | 长春花蓝 `#9EB1F6` |
| **11** | 93 | 645.2 | 5.17 | 14.88 | 14.0 | 进阶强化 | 长春花蓝 `#9EB1F6` |
| **12** | 100 | 600.0 | 5.56 | 16.00 | 14.9 | 高强峰值 | 暖杏橘 `#F2A359` |
| **13** | 107 | 560.7 | 5.94 | 17.12 | 15.9 | 高强峰值 | 暖杏橘 `#F2A359` |
| **14** | 114 | 526.3 | 6.33 | 18.24 | 16.9 | 乳酸阈值 | 暖杏橘 `#F2A359` |
| **15** | 121 | 495.9 | 6.72 | 19.36 | 17.9 | 乳酸阈值 | 暖杏橘 `#F2A359` |
| **16** | 127 | 472.4 | 7.06 | 20.32 | 18.7 | 极速冲刺 | 暖杏橘 `#F2A359` |
| **17** | 134 | 447.8 | 7.44 | 21.44 | 19.7 | 极速冲刺 | 暖杏橘 `#F2A359` |
| **18** | 141 | 425.5 | 7.83 | 22.56 | 20.7 | 极速冲刺 | 暖杏橘 `#F2A359` |
| **19** | 148 | 405.4 | 8.22 | 23.68 | 21.6 | 极限冲刺 | 暖杏橘 `#F2A359` |
| **20** | **155** | **387.1** | **8.61** | **24.80** | **22.6** | 极限冲刺 | 暖杏橘 `#F2A359` |

---

## 五、AudioTrack 低延迟合成 + 前台服务锁屏保活架构方案

1. **零外部素材 PCM 预合成（44.1kHz 16-bit Mono）**：
   - 电子清脆滴声（700Hz 正弦波 + 快速指数衰减；整层重音 1050Hz → 1400Hz 双音）；
   - 木鱼敲击声（440Hz/880Hz 阻尼泛音 + 敲击瞬态包络；整层重音高音双敲）；
   - 机械节拍器（1800Hz 窄带脉冲 + 极短白噪瞬态；整层重音 2400Hz 金属清铃）。
2. **双轨 `AudioTrack(MODE_STATIC)` + 音乐混音不打断**：
   - 使用 `USAGE_ASSISTANCE_SONIFICATION` / `CONTENT_TYPE_SONIFICATION`，不抢占永久音频焦点，直接叠加在网易云/QQ音乐/播客上；
   - 双轨 Ping-Pong 轮转播放，防止 155 SPM 高速发声截断尾音；
   - 离线 `TextToSpeech` 仅在播报瞬间申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`，播报结束立即释放。
3. **`elapsedRealtimeNanos()` 零漂移调度器**：
   - 高优先级线程（`THREAD_PRIORITY_URGENT_AUDIO`），绝对锚点递增 `nextBeatNanos += intervalNanos`，`LockSupport.parkNanos` 粗睡 + 2ms 精准自旋，连续 1 小时零累计漂移。
4. **Target SDK 35 前台服务与锁屏保活**：
   - `WorkoutForegroundService` 采用 `foregroundServiceType="mediaPlayback"` + `PARTIAL_WAKE_LOCK`，无需额外传感器权限即可稳定锁屏发声与震动；
   - 常驻静音通道通知栏实时展示 Level、已爬层数、时长及快捷「暂停」「乘梯缓冲」按钮。
