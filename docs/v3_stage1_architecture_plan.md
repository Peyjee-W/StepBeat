# 阶拍（StepBeat）V3.0 第一阶段：架构与迁移确认书

> 本文档归档于 `docs/v3_stage1_architecture_plan.md`，为 V3.0 增量升级（7 大核心模块）的架构与数据库迁移规范。

## 一、新增 Gradle 依赖
- `androidx.media:media:1.7.0`（`MediaSessionCompat` 蓝牙耳机媒体键拦截）
- `androidx.glance:glance-appwidget:1.1.1` + `androidx.glance:glance-material3:1.1.1`（马卡龙桌面小组件）
- `androidx.work:work-runtime-ktx:2.10.0`（每日跨零点自动刷新小组件）
- `androidx.health.connect:connect-client:1.1.0-alpha11`（Android Health Connect 写入与兼容降级）

## 二、Room 无损迁移方案（`version 1 → 2`）
- 严禁破坏性迁移，使用 `MIGRATION_1_2`：
  1. 新建 `building_profiles` 表（楼栋名、总楼层、单层台阶、单阶高度、默认标记、最高层数 PB、最快爬顶秒数 PB、累计攀登次数）；
  2. 预置默认场地「家」与「公司」；
  3. 为 `workout_records` 无损追加 `buildingId` 与 `isNewPb` 两列。

## 三、蓝牙耳机盲操防冲突状态流
- 仅在运动活跃期且「蓝牙耳机盲操模式」开关开启时激活 `MediaSessionCompat`；
- 下一曲 = 升 1 档 + TTS 播报当前档位；上一曲 = 降 1 档 + TTS 播报；600ms 内三连击播放/暂停键 = 切换乘梯缓冲；
- 关闭开关或结束训练立即 `isActive = false` 交还系统音乐控制权。

## 四、新手引导双阶段状态机
- `hasCompletedOnboarding` 控制首次 3 页全屏矢量动画引导（含第 1 页「试听一拍」、第 3 页 10 秒初始化与小宠领养）；
- `hasCompletedWorkoutCoachMarks` 控制首次进入运动仪表盘的 `BlendMode.Clear` 3 步聚光灯挖孔微引导；
- 设置页提供「重看新手教程」入口，不清除用户历史数据。
