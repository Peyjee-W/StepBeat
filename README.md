# 阶拍（StepBeat）

> 把任意楼梯间变成一台超越商用爬楼机的智能闭环运动设备。
> **Android 原生（Kotlin + Jetpack Compose + Material 3）+ 轻量自托管 FastAPI 后端**

## 下载安装

前往本仓库右侧 **[Releases](https://github.com/Peyjee-W/StepBeat/releases)** 页面，下载最新的 `StepBeat-v*.apk` 直接安装到 Android 8.0+ 手机即可使用。
- 所有核心节拍、课程、传感器融合、小宠、桌面小组件、透明贴纸、Health Connect 与 `.TCX` 导出均**完全离线可用**；
- 云端「爬楼搭子」联机默认连接公开体验服（`https://beat.peyjee.wang`），也可随时在「设置 → 服务器 Base URL」中切换为你自己部署的后端地址。

## 核心亮点

- **轻盈浅色多巴胺马卡龙美学**：微灰白画布（`#F8F9FB`）+ 长春花蓝（`#9EB1F6`）/ 香芋紫（`#DFB5F5`）/ 暖杏橘（`#F2A359`）+ 纯黑胶囊按钮（`#111111`）+ 100% Compose `Canvas` 手绘极简黑白线条插画（零外部图片/音频素材）。
- **零漂移 `AudioTrack` 纯代码合成引擎**：
  - 内存实时合成 44.1kHz 16-bit PCM 波形：**电子清脆滴声 / 音游电子鼓点（左脚底鼓 + 右脚军鼓 + 整层和弦琶音）/ 木鱼敲击声 / 机械节拍器**；
  - `SystemClock.elapsedRealtimeNanos()` 绝对锚点调度，连续运行 1 小时零漂移；
  - 不抢占永久音频焦点，直接叠加在网易云/QQ音乐/播客之上；TTS 播报采用 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 瞬时闪避；
  - 前台服务（`mediaPlayback`）+ `PARTIAL_WAKE_LOCK`，锁屏揣兜持续发声与震动。
- **传感器融合 & 生理数据智能闭环**：
  - 气压计 + 加速度计融合：**全自动气压乘梯缓冲**、**步行下楼护膝警报**、**真实步频校准防摸鱼**；
  - **BLE 蓝牙心率直连（`0x180D / 0x2A37`）+ Zone 2 黄金燃脂自动巡航（ERG）**；
  - **蓝牙耳机盲操模式（`MediaSessionCompat`）**：运动中耳机切歌键接管升降档、三连击切换乘梯缓冲，结束自动交还音乐控制权。
- **趣味游戏化与护膝恢复闭环**：
  - 预设课程（燃脂波浪 / HIIT 间歇冲刺 / 登山爬坡 / **丧尸逃生 HIIT 剧情**）、可拖拽柱状图自定义课程、全球地标与脑洞垂直世界（东方明珠 / 台北 101 / 埃菲尔铁塔 / 哈利法塔 / 珠峰 / 马里亚纳海沟 / 太空电梯）；
  - **多楼栋「楼梯档案馆」**：150m 地理围栏 / Wi-Fi 智能选址提醒 + 独立楼栋 PB 徽章；
  - **练后「消耗美食」惊喜换算弹窗** + **练后 3 分钟防粗小腿语音拉伸**；
  - **3x 透明底 PNG 战报贴纸导出**（3 套模板 + 纯白/深黑反色 + 自定义运动地点与坐标水印）；
  - **陪爬线条小宠与垂直生态箱** + **Jetpack Glance 2×2 / 4×1 桌面小组件**；
  - **Android Health Connect 写入** & **标准 Garmin `.TCX` 导出**（适配 Strava / 佳明 / 高驰）。
- **离线优先 + 可选云端「爬楼搭子」联机**：
  - 断网完全可用；自建后端后支持 6 位搭子码互加好友、2–6 人 WebSocket 实时共爬房间（点击头像拍一拍双震动+语音加油）、异步影子战书口令、搭子周榜与催练。

---

## 目录结构

```text
StepBeat/
├── app/                     # Android 客户端（minSdk 26 / targetSdk 35, Kotlin + Compose + Room + Glance）
├── server/                  # 可选轻量云端后端（FastAPI + Async SQLAlchemy + WebSockets + JWT）
├── gradle/libs.versions.toml
└── docs/                    # 架构与迭代设计文档
```

---

## 快速构建

### 1. Android 客户端
1. 使用 Android Studio（JDK 17 / Android SDK 35）打开仓库根目录；
2. 同步 Gradle 后直接运行 `app` 或执行：
   ```bash
   ./gradlew assembleDebug
   ```

### 2. 可选：自建「爬楼搭子」云端后端（`/server`）
```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt

# 建议通过环境变量配置持久化数据库路径与随机 JWT 密钥
export STEPBEAT_DB_PATH="./data/stepbeat.db"
export STEPBEAT_JWT_SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(32))')"

uvicorn main:app --host 0.0.0.0 --port 18080
```
启动后在 App 的「设置 → 云端服务器 Base URL 配置」中填入你的服务器地址（如 `http://<YOUR_SERVER_IP>:18080` 或配置 HTTPS 域名）即可启用注册、云同步与搭子联机。

---

## 隐私与安全说明

- 本仓库**不包含**任何个人服务器 IP、账号密码、签名密钥（`.keystore`/`.jks`）或数据库文件；
- 客户端核心功能完全离线运行，位置权限仅在用户主动绑定楼栋或启用运动前选址时本地使用，所有对外展示与水印均仅使用用户自定义的楼栋名称；
- 默认配置的公开体验服仅用于快速体验搭子联机与云同步功能，不保证数据永久留存；如需长期稳定存储，推荐按上方说明自行部署 `/server` 后端并在 App 设置页切换。

## License

[MIT License](LICENSE)
