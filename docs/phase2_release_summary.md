# 阶拍（StepBeat）v1.0.0 完整版（Phase 2）交付总结

- **工程根目录**：`StepBeat/`
- **构建产物**：`app/build/outputs/apk/debug/app-debug.apk`
- **编译结果**：`BUILD SUCCESSFUL`（0 Error / 0 Warning，Room KSP + Compose + Target SDK 35）

## Phase 2 新增与补全功能清单

1. **完全离线 Room 数据库（`StepBeatDatabase`）**
   - `workout_records`：持久化每次训练的模式、时长、总步数、楼层、爬升高度、热量、均速 SPM、峰值 Level 与每分钟强度序列。
   - `custom_courses`：持久化用户自定义编排的每分钟强度课程。
   - `landmark_progress`：多次训练自动累计爬升高度至对应地标（东方明珠 468m / 台北 101 508m / 埃菲尔铁塔 330m / 哈利法塔 828m）。
   - 首页「本周打卡」已接入 Room 实时统计，自动计算本周一至周日打卡点亮状态与连续打卡天数。
2. **预设课程 + 自动换档引擎 + 3 秒前 TTS 语音倒计时**
   - 内置「燃脂波浪」「HIIT 间歇冲刺」「登山爬坡」三大课程，均支持 **10 / 15 / 20 / 30 分钟** 自由切换。
   - `WorkoutEngine` 课程模式下，每分钟换档前 3 秒自动发出短提示音 + 离线 TTS 播报（瞬间闪避背景音乐 `MAY_DUCK`），并在仪表盘脉冲卡内显示换档倒计时，课程结束自动入库并直达战报页。
3. **自定义课程拖拽编辑器（`CustomCourseEditorScreen`）**
   - 支持命名、选择 `5 / 10 / 15 / 20 / 30 分钟`、手指在圆角柱状图上点击或连续拖动实时绘制每分钟 Level 1–20，并提供 3 套快捷模板与预估楼层计算。
4. **训练历史与图 3 风格训练战报页（`HistoryScreen` & `ReportScreen`）**
   - 严格还原图 3 视觉：香芋紫主卡 + 举杯庆祝线条插画、全程强度分布圆角柱状图（高强峰值暖杏橘高亮）、三列马卡龙 KPI 小卡、地标累计进度条 + 悬浮纯黑百分比胶囊、纯黑通栏「保存并分享战报」按钮。
   - `ReportShareExporter`：原生 Canvas 离线渲染 `1080 × 1660` 马卡龙战报长图，自动保存至系统相册 `Pictures/StepBeat/` 并通过 `FileProvider` 调起系统分享。

## 真机安装与构建命令

```powershell
# 重新编译 Debug APK
./gradlew assembleDebug

# 安装到已连接的 Android 真机
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
