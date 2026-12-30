# 阶拍（StepBeat）V3.0 完整版交付总结

- **版本号**：`3.0.0`（`versionCode = 3`）
- **构建产物**：`app/build/outputs/apk/debug/app-debug.apk`
- **编译状态**：`BUILD SUCCESSFUL`（0 Error / 0 Warning，Min SDK 26 / Target SDK 35，Room v1→v2 无损迁移）

## V3.0 全部 7 大核心模块

1. **动画新手引导 + 运动页聚光灯教程**：3 页矢量动画 `HorizontalPager`（试听一拍、乘梯与蓝牙动画、10 秒初始化与领养小宠）+ 首次进入运动页 `BlendMode.Clear` 3 步聚光灯挖孔引导；设置页支持「重看新手教程」。
2. **蓝牙耳机盲操调档（`MediaSessionCompat`）**：设置页与运动页独立开关，开启且运动中接管下一曲（升 1 档）、上一曲（降 1 档）、600ms 内三连击播放/暂停键（切换乘梯缓冲）并附短促 TTS 播报；关闭或结束运动立即释放归还音乐控制权。
3. **多楼栋「楼梯档案馆」（Room `MIGRATION_1_2` 无损升级）**：老版本历史记录 100% 保留，预置「家」「公司」默认场地，首页胶囊一键弹出底部抽屉切换场地与台阶参数，独立记录各楼栋最高层数与最快爬顶 PB，破纪录在战报页高亮 `NEW PB` 徽章。
4. **3x 透明底战报贴纸导出（`StickerExporter`）**：战报页支持 3 套模板（竖版数据条 / 强度柱徽章 / 地标进度印章）与纯白高光/深黑马卡龙一键反色，严格 `ARGB_8888` + `Color.TRANSPARENT` 无损 PNG 导出至相册 `Pictures/StepBeat/` 并支持一键分享。
5. **陪爬线条小宠与垂直生态箱（`PetTerrariumScreen`）**：线条小狗/线条小猫 + 每累计爬升 100m 解锁 1 件配饰（运动发带/蓝牙耳机/酷黑墨镜/超人披风/冠军奖杯）+ 4 层海拔背景（城市屋顶/柔软云层/璀璨星空/梦幻极光）+ 3 态打卡留存心情。
6. **马卡龙风桌面小组件（Jetpack Glance + WorkManager）**：2×2「地标与小宠进度卡」与 4×1「本周打卡与一键开练条」，训练保存、切换场地/小宠及每日跨零点自动 `updateAll()` 刷新。
7. **跨平台健康数据打通（Health Connect & 标准 `.TCX` 导出）**：设置页支持 Android Health Connect 授权与兼容降级，自动写入爬楼会话/步数/海拔/热量；战报与历史详情支持纯 Kotlin 导出标准 Garmin `.tcx` 文件（适配 Strava / 佳明 / 高驰）。
