# 阶拍（StepBeat）云账号与数据同步接口说明

## 1. 自托管后端概览
- 后端源码位于仓库 `server/` 目录（FastAPI + Async SQLAlchemy `aiosqlite` + WebSockets + JWT）。
- 通过环境变量 `STEPBEAT_DB_PATH` 指定 SQLite 路径，`STEPBEAT_JWT_SECRET` 指定 JWT 签名密钥（未设置时将在数据目录自动生成随机密钥）。
- 健康检查接口：`GET http://<YOUR_SERVER_IP>:18080/api/health`

## 2. 已提供业务接口
- **认证模块**：`POST /api/auth/register`（自动生成唯一 6 位搭子码）、`POST /api/auth/login`、`GET /api/auth/me`
- **增量同步**：`POST /api/sync/push`、`GET /api/sync/pull`（运动记录、楼栋档案、自定义课程、地标进度与小宠装扮）
- **搭子互动**：`POST /api/buddies/add`、`GET /api/buddies/weekly-rank`、`POST /api/buddies/nudge`
- **影子战书**：`POST /api/ghost/share`、`GET /api/ghost/{code}`
- **实时共爬**：`POST /api/rooms/create`、`WS /ws/rooms/{room_code}`

## 3. 客户端配置
- 客户端默认离线优先；在「设置 → 云端服务器 Base URL 配置」或登录页中填入你的后端地址即可开启注册、云同步与搭子联机。
