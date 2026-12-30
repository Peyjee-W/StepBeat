# 阶拍（StepBeat）第二阶段（Phase 1 核心 MVP）交付说明

- **工程根目录**：`StepBeat/`
- **构建产物**：`app/build/outputs/apk/debug/app-debug.apk`
- **编译状态**：`BUILD SUCCESSFUL`（compileSdk 35 / targetSdk 35 / minSdk 26，JDK 17）

## 已完成核心功能

1. **视觉与 UI（严格对齐图 1、图 2）**
   - `Theme.kt`：微灰白画布 `#F8F9FB`、长春花蓝 `#9EB1F6`、香芋紫 `#DFB5F5`、暖杏橘 `#F2A359`、四色马卡龙浅色数据小卡（浅紫/浅蓝/浅薄荷/浅杏）、纯黑 `#111111` 胶囊锚点、24dp–28dp 超大圆角与等宽数字 `tnum`。
   - `StepBeatIllustrations.kt`：纯 Compose Canvas 极简黑白手绘线条插画（首页跑步爬楼小人、头像、火焰波浪阶梯、东方明珠塔、仪表盘阶梯与声波装饰、2×2 数据图标）。
   - 首页（图 1）：顶部问候与铃铛提示、今日爬楼计划 Hero 卡（含「SPM 随心调」描边徽章）、本周打卡卡、筛选胶囊、双列马卡龙主推卡片、纯黑胶囊高亮底部导航栏。
   - 自由模式核心运动仪表盘（图 2）：实时运动计时器、圆角柱状强度曲线（当前分钟纯黑高亮 + 悬浮气泡）、长春花蓝同心圆脉冲卡（随每次「滴」声平滑向外扩散）、2×2 马卡龙数据卡、超大并排「降速 - / 加速 +」盲操双键、底部「乘梯缓冲」「长按暂停」「音效切换」胶囊、防误触全屏锁（长按 1.5s 解锁）及屏幕常亮。
2. **原生底层引擎（零外部音频素材）**
   - `BeatSoundSynthesizer` + `MetronomeAudioPlayer`：44.1kHz 16-bit Mono PCM 内存合成（电子清脆滴声 700Hz / 木鱼敲击声 / 机械节拍器，各自含整层双音重音），双轨 `AudioTrack(MODE_STATIC)` 低延迟交替播放，不抢占永久音频焦点，直接叠加在网易云/QQ音乐/播客上。
   - `PrecisionClock`：独立高优线程（`THREAD_PRIORITY_URGENT_AUDIO`）+ `SystemClock.elapsedRealtimeNanos()` 绝对时间锚点，连续运行 1 小时零漂移。
   - `HapticPulseEngine`：`VibrationEffect.createOneShot()` 单步 28ms 短震 + 整层 60ms 重震。
   - `VoiceCoachManager`：离线 `TextToSpeech` + 播报瞬间 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 短时闪避。
   - `WorkoutForegroundService`：`foregroundServiceType="mediaPlayback"` + `PARTIAL_WAKE_LOCK` + 低打扰常驻通知栏（展示 Level/层数/时长，支持快捷暂停与乘梯缓冲）。
3. **设置与校准（DataStore 离线持久化）**
   - 每层台阶数（默认 18 阶）、单阶高度（默认 16cm）、个人体重（默认 65kg）、3 种音色即时试听（单步与整层重音）、默认乘梯缓冲时长（30s / 45s / 60s）、震动/语音/屏幕常亮独立开关。

## 真机安装命令

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
