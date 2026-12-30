<p align="left">
  <img src="docs/screenshots/app_icon.png" width="84" align="left" alt="阶拍 StepBeat 图标" />
</p>

# 阶拍（StepBeat）

<p align="left">
  <a href="https://github.com/Peyjee-W/StepBeat/releases"><img src="https://img.shields.io/badge/Release-v3.3.0-111111?style=for-the-badge" alt="Release v3.3.0" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-9EB1F6?style=for-the-badge" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-DFB5F5?style=for-the-badge" alt="Kotlin Jetpack Compose" />
  <img src="https://img.shields.io/badge/Backend-FastAPI%20%2B%20WebSocket-F2A359?style=for-the-badge" alt="FastAPI" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-EBF7F0?style=for-the-badge" alt="MIT License" /></a>
</p>

> 把任意楼梯间变成一台超越商用爬楼机的智能闭环运动设备。
> **Android 原生（Kotlin + Jetpack Compose + Material 3）+ 轻量自托管 FastAPI 后端**

---

## 应用界面预览

| 首页与陪爬小宠 | 课程中心与剧情模式 | 训练记录与打卡统计 | 设置、档案馆与盲操 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpg" width="210" alt="阶拍首页" /> | <img src="docs/screenshots/courses.jpg" width="210" alt="课程中心" /> | <img src="docs/screenshots/history.jpg" width="210" alt="训练记录" /> | <img src="docs/screenshots/settings.jpg" width="210" alt="设置与阶梯校准" /> |

- **轻盈浅色多巴胺马卡龙美学**：微灰白画布（`#F8F9FB`）+ 长春花蓝（`#9EB1F6`）/ 香芋紫（`#DFB5F5`）/ 暖杏橘（`#F2A359`）+ 纯黑胶囊按钮（`#111111`）+ 100% Compose `Canvas` 手绘极简黑白线条插画（**零外部图片与音频素材依赖**）。

---

## 下载与安装

前往本仓库右侧 **[Releases](https://github.com/Peyjee-W/StepBeat/releases)** 页面，下载最新的 **`StepBeat-v3.3.0.apk`** 直接安装到 Android 8.0+ 手机即可使用。

- **离线优先**：所有核心节拍、课程、传感器融合、陪爬小宠、桌面小组件、透明底贴纸、Health Connect 与 `.TCX` 导出均**完全离线可用**；
- **云端联机**：云端「爬楼搭子」联机默认连接公开体验服（`https://beat.peyjee.wang`），也可随时在「设置 → 服务器 Base URL」中切换为你自己部署的后端地址。

---

## 核心功能亮点

### 1. 零漂移 `AudioTrack` 纯代码节拍引擎
- **4 种内存实时合成 44.1kHz PCM 音色**：电子清脆滴声 / 音游电子鼓点（左脚底鼓 + 右脚军鼓 + 整层和弦琶音）/ 木鱼敲击声 / 机械节拍器；
- **Level 1（24 SPM）至 Level 20（155 SPM）** 精准梯度步频，`SystemClock.elapsedRealtimeNanos()` 绝对锚点调度，连续运动 1 小时零漂移；
- **音乐混音不打断**：发声不抢占永久音频焦点，直接叠加在网易云/QQ音乐/播客之上；TTS 换档倒计时与里程碑播报采用 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 瞬时闪避；
- **锁屏揣兜不断音**：`mediaPlayback` 前台服务 + `PARTIAL_WAKE_LOCK` + 常驻控制通知栏 + 干脆短震动反馈（单拍 25ms / 整层重音 60ms）。

### 2. 传感器融合与生理数据智能闭环
- **气压计 + 加速度计融合**：
  - **全自动气压乘梯缓冲**：识别“步态静止 + 气压骤升（乘梯下行）”自动暂停滴声与计步，出梯迈步无缝续练；
  - **下楼护膝语音警报**：识别“高频冲击步态 + 气压持续升高（步行下楼）”立刻语音温柔提醒改乘电梯护膝；
  - **真实步频校准与温柔降档**：连续 10 秒实测掉速超 10 SPM 自动降 1 档保护；
- **BLE 蓝牙心率直连（`0x180D / 0x2A37`）+ Zone 2 黄金燃脂自动巡航（ERG）**：自动随心率区间微调档位，把燃脂效率稳在最佳区间；
- **蓝牙耳机盲操模式（`MediaSessionCompat`）**：运动期间耳机切歌键接管升/降档，三连击切换乘梯缓冲，附短促语音确认；运动结束无痕交还音乐控制权。

### 3. 丰富课程、趣味游戏化与恢复闭环
- **多元训练模式**：自由模式、预设课程（燃脂波浪 / HIIT 间歇冲刺 / 登山爬坡 / **丧尸逃生 HIIT 剧情**）、可拖拽柱状图自定义课程、**影子竞速（Ghost Mode）**；
- **全球地标与脑洞垂直世界**：东方明珠（468m）、台北 101、埃菲尔铁塔、哈利法塔、珠穆朗玛峰（8848m）、马里亚纳海沟、太空电梯，多次训练累计爬升进度；
- **多楼栋「楼梯档案馆」**：支持 GPS / Wi-Fi 智能选址提醒（150m 地理围栏）、自定义楼栋名与每层台阶数、独立楼栋 PB 纪录；
- **练后惊喜与防粗腿闭环**：练后自动弹出**「消耗美食」惊喜换算弹窗**（如半糖珍珠奶茶、烤肠、蛋挞等）+ **3 分钟防粗小腿语音拉伸引导**；
- **3x 透明底 PNG 战报贴纸**：3 套极简模板 + 纯白高光 / 深黑马卡龙反色 + 自定义运动地点与经纬度水印，无黑底直接贴在运动照片上；
- **陪爬线条小宠 & 桌面小组件**：累计爬升解锁发带、耳机、墨镜、小披风与高度层场景；内置 Jetpack Glance **2×2 地标小宠卡**与 **4×1 本周打卡一键开练条**；
- **跨平台健康数据打通**：支持写入 **Android Health Connect**，以及零依赖导出标准 Garmin **`.TCX`** 文件（适配 Strava / 佳明 / 高驰）。

### 4. 可选云端「爬楼搭子」联机（`/server`）
- 极简注册/登录自动生成唯一 6 位**搭子码**，互加好友查看本周爬升排行与一键催练；
- **2–6 人 WebSocket 实时共爬房间**：每 5 秒同步层数与 SPM，点击搭子头像发送「拍一拍加油」（触发对方双震动 + 语音播报）；
- **异步影子战书**：生成战书口令发给搭子，对方离线也能与你的真实配速轨迹同屏竞速；
- 后端内置轻量 IP 滑动窗口限流与请求体大小保护，可直接部署在低配轻量云服务器上。

---

## 目录结构

```text
StepBeat/
├── app/                     # Android 客户端（minSdk 26 / targetSdk 35, Kotlin + Compose + Room + Glance）
├── server/                  # 可选轻量云端后端（FastAPI + Async SQLAlchemy + WebSockets + JWT）
├── gradle/libs.versions.toml
└── docs/                    # 架构设计文档与应用截图
```

---

## 快速构建

### 1. Android 客户端
1. 使用 Android Studio（JDK 17 / Android SDK 35）打开仓库根目录；
2. 同步 Gradle 后直接运行 `app` 或执行：
   ```bash
   ./gradlew assembleDebug
   ```
   如需打正式签名包，可在本地 `local.properties`（已被 `.gitignore` 忽略）中配置 `stepbeat.storeFile`、`stepbeat.storePassword`、`stepbeat.keyAlias`、`stepbeat.keyPassword` 后执行 `./gradlew assembleRelease`。

### 2. 可选：自建「爬楼搭子」云端后端（`/server`）
```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt

# 建议通过环境变量配置持久化数据库路径、随机 JWT 密钥与管理后台密码
export STEPBEAT_DB_PATH="./data/stepbeat.db"
export STEPBEAT_JWT_SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(32))')"
export STEPBEAT_ADMIN_PASSWORD="你的强管理员密码"

uvicorn main:app --host 0.0.0.0 --port 18080
```
启动后：
- 在 App 的「设置 → 云端服务器 Base URL 配置」中填入你的服务器地址（推荐配合 HTTPS 域名与 WebSocket 反向代理）即可启用注册、云同步与搭子联机；
- 浏览器访问 `https://<你的域名>/admin` 即可登录**马卡龙风 Web 管理后台**（支持数据总览、用户搜索/详情/改昵称/重置密码/级联删除、实时共爬房间监控与在线下发 App 版本更新提示）。

---

## 隐私与安全说明

- 本仓库**不包含**任何个人服务器 IP、账号密码、签名密钥（`.keystore`/`.jks`）或数据库文件；
- 客户端核心功能完全离线运行，位置权限仅在用户主动绑定楼栋或启用运动前选址时本地使用，所有对外展示与水印均仅使用用户自定义的楼栋名称；
- 默认配置的公开体验服仅用于快速体验搭子联机与云同步功能，不保证数据永久留存；如需长期稳定存储，推荐按上方说明自行部署 `/server` 后端并在 App 设置页切换。

## License

[MIT License](LICENSE)
