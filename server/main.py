import hashlib
import hmac
import json
import os
import secrets
import time
from collections import defaultdict, deque
from datetime import datetime, timedelta, timezone
from typing import Deque, Dict, List, Optional

import jwt
from fastapi import Depends, FastAPI, Header, HTTPException, Query, Request, WebSocket, WebSocketDisconnect, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import HTMLResponse, JSONResponse
from pydantic import BaseModel, Field
from sqlalchemy import (
    Boolean,
    Column,
    Float,
    ForeignKey,
    Integer,
    String,
    Text,
    UniqueConstraint,
    delete,
    func,
    select,
    text,
)
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase

DB_FILE = os.environ.get("STEPBEAT_DB_PATH", "/opt/stepbeat-server/data/stepbeat_v4.db")
os.makedirs(os.path.dirname(DB_FILE) or ".", exist_ok=True)
DATABASE_URL = f"sqlite+aiosqlite:///{DB_FILE}"

JWT_ALGORITHM = "HS256"
JWT_EXPIRE_SECONDS = 30 * 24 * 3600


def load_or_create_secret() -> str:
    env_secret = os.environ.get("STEPBEAT_JWT_SECRET", "").strip()
    if env_secret:
        return env_secret
    secret_file = os.path.join(os.path.dirname(DB_FILE) or ".", ".jwt_secret")
    if os.path.exists(secret_file):
        with open(secret_file, "r", encoding="utf-8") as f:
            val = f.read().strip()
            if val:
                return val
    generated = secrets.token_hex(32)
    with open(secret_file, "w", encoding="utf-8") as f:
        f.write(generated)
    return generated


SECRET_KEY = load_or_create_secret()
ADMIN_JWT_EXPIRE_SECONDS = 12 * 3600


def load_or_create_admin_password() -> str:
    env_pwd = os.environ.get("STEPBEAT_ADMIN_PASSWORD", "").strip()
    if env_pwd:
        return env_pwd
    pwd_file = os.path.join(os.path.dirname(DB_FILE) or ".", ".admin_password")
    if os.path.exists(pwd_file):
        with open(pwd_file, "r", encoding="utf-8") as f:
            val = f.read().strip()
            if val:
                return val
    generated = secrets.token_urlsafe(12)
    with open(pwd_file, "w", encoding="utf-8") as f:
        f.write(generated)
    print(f"[StepBeat Admin] Initial admin password generated at: {pwd_file}")
    return generated


ADMIN_PASSWORD = load_or_create_admin_password()

engine = create_async_engine(DATABASE_URL, future=True)
SessionLocal = async_sessionmaker(engine, expire_on_commit=False, class_=AsyncSession)


class Base(DeclarativeBase):
    pass


# =========================================================================
# Async SQLAlchemy ORM Models
# =========================================================================

class User(Base):
    __tablename__ = "users"
    id = Column(Integer, primary_key=True, autoincrement=True)
    username = Column(String(32), unique=True, nullable=False, index=True)
    nickname = Column(String(32), nullable=False)
    buddy_code = Column(String(8), unique=True, nullable=False, index=True)
    avatar_style = Column(String(16), nullable=False, default="RUNNER")
    password_salt = Column(String(64), nullable=False)
    password_hash = Column(String(128), nullable=False)
    created_at = Column(Integer, nullable=False)


class WorkoutRecord(Base):
    __tablename__ = "workout_records"
    __table_args__ = (UniqueConstraint("user_id", "started_at_millis", name="uq_user_started"),)
    id = Column(Integer, primary_key=True, autoincrement=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    started_at_millis = Column(Integer, nullable=False)
    mode_name = Column(String(64), nullable=False)
    landmark_id = Column(String(64), nullable=False)
    building_name = Column(String(64), nullable=False, default="")
    duration_seconds = Column(Integer, nullable=False)
    total_steps = Column(Integer, nullable=False)
    completed_floors = Column(Integer, nullable=False)
    elevation_meters = Column(Float, nullable=False)
    calories_kcal = Column(Integer, nullable=False)
    average_spm = Column(Integer, nullable=False)
    peak_level = Column(Integer, nullable=False)
    minute_levels_csv = Column(Text, nullable=False)


class BuildingProfile(Base):
    __tablename__ = "building_profiles"
    __table_args__ = (UniqueConstraint("user_id", "created_at_millis", name="uq_user_building"),)
    id = Column(Integer, primary_key=True, autoincrement=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    created_at_millis = Column(Integer, nullable=False)
    custom_name = Column(String(64), nullable=False)
    total_floors = Column(Integer, nullable=False, default=18)
    steps_per_floor = Column(Integer, nullable=False, default=18)
    step_height_cm = Column(Integer, nullable=False, default=16)
    latitude = Column(Float, nullable=True)
    longitude = Column(Float, nullable=True)
    wifi_ssid = Column(String(64), nullable=True)
    best_floors = Column(Integer, nullable=False, default=0)


class CustomCourse(Base):
    __tablename__ = "custom_courses"
    __table_args__ = (UniqueConstraint("user_id", "created_at_millis", name="uq_user_course"),)
    id = Column(Integer, primary_key=True, autoincrement=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    created_at_millis = Column(Integer, nullable=False)
    name = Column(String(64), nullable=False)
    minute_levels_csv = Column(Text, nullable=False)


class LandmarkProgress(Base):
    __tablename__ = "landmark_progress"
    user_id = Column(Integer, ForeignKey("users.id"), primary_key=True)
    landmark_id = Column(String(64), primary_key=True)
    accumulated_meters = Column(Float, nullable=False, default=0.0)
    completed_count = Column(Integer, nullable=False, default=0)
    updated_at_millis = Column(Integer, nullable=False)


class UserPreference(Base):
    __tablename__ = "user_preferences"
    user_id = Column(Integer, ForeignKey("users.id"), primary_key=True)
    steps_per_floor = Column(Integer, nullable=False, default=18)
    step_height_cm = Column(Integer, nullable=False, default=16)
    weight_kg = Column(Integer, nullable=False, default=65)
    sound_timbre = Column(String(32), nullable=False, default="ELECTRONIC")
    default_buffer_seconds = Column(Integer, nullable=False, default=45)
    pet_type = Column(String(16), nullable=False, default="DOG")
    equipped_accessories_csv = Column(Text, nullable=False, default="")
    updated_at_millis = Column(Integer, nullable=False)


class BuddyRelation(Base):
    __tablename__ = "buddy_relations"
    __table_args__ = (UniqueConstraint("user_id", "buddy_user_id", name="uq_buddy_pair"),)
    id = Column(Integer, primary_key=True, autoincrement=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    buddy_user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    created_at = Column(Integer, nullable=False)


class BuddyNudge(Base):
    __tablename__ = "buddy_nudges"
    id = Column(Integer, primary_key=True, autoincrement=True)
    from_user_id = Column(Integer, ForeignKey("users.id"), nullable=False)
    to_user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    from_nickname = Column(String(32), nullable=False)
    message = Column(String(120), nullable=False)
    created_at = Column(Integer, nullable=False)
    delivered = Column(Boolean, nullable=False, default=False)


class GhostChallenge(Base):
    __tablename__ = "ghost_challenges"
    code = Column(String(8), primary_key=True)
    creator_nickname = Column(String(32), nullable=False)
    mode_name = Column(String(64), nullable=False)
    completed_floors = Column(Integer, nullable=False)
    duration_seconds = Column(Integer, nullable=False)
    average_spm = Column(Integer, nullable=False)
    minute_levels_csv = Column(Text, nullable=False)
    created_at = Column(Integer, nullable=False)


class CoClimbRoom(Base):
    __tablename__ = "co_climb_rooms"
    room_code = Column(String(8), primary_key=True)
    host_user_id = Column(Integer, ForeignKey("users.id"), nullable=False)
    title = Column(String(64), nullable=False)
    goal_label = Column(String(64), nullable=False)
    target_floors = Column(Integer, nullable=False, default=60)
    created_at = Column(Integer, nullable=False)


class AppConfig(Base):
    __tablename__ = "app_config"
    key = Column(String(64), primary_key=True)
    value = Column(Text, nullable=False)
    updated_at = Column(Integer, nullable=False)


class WeekendEventContribution(Base):
    __tablename__ = "weekend_event_contributions"
    __table_args__ = (UniqueConstraint("week_key", "actor_key", name="uq_weekend_actor"),)
    id = Column(Integer, primary_key=True, autoincrement=True)
    week_key = Column(String(16), nullable=False, index=True)
    actor_key = Column(String(64), nullable=False)
    meters = Column(Float, nullable=False, default=0.0)
    floors = Column(Integer, nullable=False, default=0)
    updated_at = Column(Integer, nullable=False)


# =========================================================================
# Auth Helpers
# =========================================================================

async def get_db():
    async with SessionLocal() as session:
        yield session


def hash_password(password: str, salt: Optional[str] = None) -> tuple[str, str]:
    used_salt = salt or secrets.token_hex(16)
    dk = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), used_salt.encode("utf-8"), 120_000)
    return used_salt, dk.hex()


def verify_password(password: str, salt: str, expected_hash: str) -> bool:
    _, computed = hash_password(password, salt)
    return hmac.compare_digest(computed, expected_hash)


def generate_buddy_code() -> str:
    digits = "".join(str(secrets.randbelow(10)) for _ in range(4))
    return f"SB{digits}"


def create_token(user_id: int, username: str) -> str:
    now = int(time.time())
    return jwt.encode(
        {"sub": str(user_id), "username": username, "role": "user", "iat": now, "exp": now + JWT_EXPIRE_SECONDS},
        SECRET_KEY,
        algorithm=JWT_ALGORITHM,
    )


def create_admin_token() -> str:
    now = int(time.time())
    return jwt.encode(
        {"sub": "admin", "role": "admin", "iat": now, "exp": now + ADMIN_JWT_EXPIRE_SECONDS},
        SECRET_KEY,
        algorithm=JWT_ALGORITHM,
    )


async def require_admin(authorization: Optional[str] = Header(default=None)) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="需要管理员登录")
    token = authorization.removeprefix("Bearer ").strip()
    try:
        payload = jwt.decode(token, SECRET_KEY, algorithms=[JWT_ALGORITHM])
        if payload.get("role") != "admin":
            raise ValueError("not admin")
        return str(payload.get("sub", "admin"))
    except Exception:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="管理员会话已失效，请重新登录")


async def get_current_user(
    authorization: Optional[str] = Header(default=None),
    db: AsyncSession = Depends(get_db),
) -> User:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="未登录或凭证缺失")
    token = authorization.removeprefix("Bearer ").strip()
    try:
        payload = jwt.decode(token, SECRET_KEY, algorithms=[JWT_ALGORITHM])
        user_id = int(payload["sub"])
    except Exception:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="登录已过期，请重新登录")

    res = await db.execute(select(User).where(User.id == user_id))
    user = res.scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户不存在")
    return user


# =========================================================================
# Pydantic Schemas
# =========================================================================

class RegisterRequest(BaseModel):
    username: str = Field(min_length=3, max_length=32)
    password: str = Field(min_length=6, max_length=64)
    nickname: Optional[str] = Field(default=None, max_length=24)
    avatarStyle: str = Field(default="RUNNER", max_length=16)


class LoginRequest(BaseModel):
    username: str = Field(min_length=1, max_length=32)
    password: str = Field(min_length=1, max_length=64)


class UserProfileDto(BaseModel):
    id: int
    username: str
    nickname: str
    buddyCode: str
    avatarStyle: str
    createdAt: int


class AuthResponse(BaseModel):
    token: str
    user: UserProfileDto


class WorkoutRecordDto(BaseModel):
    startedAtMillis: int
    modeName: str
    landmarkId: str
    buildingName: str = ""
    durationSeconds: int
    totalSteps: int
    completedFloors: int
    elevationMeters: float
    caloriesKcal: int
    averageSpm: int
    peakLevel: int
    minuteLevelsCsv: str


class BuildingProfileDto(BaseModel):
    createdAtMillis: int
    customName: str
    totalFloors: int = 18
    stepsPerFloor: int = 18
    stepHeightCm: int = 16
    latitude: Optional[float] = None
    longitude: Optional[float] = None
    wifiSsid: Optional[str] = None
    bestFloors: int = 0


class CustomCourseDto(BaseModel):
    createdAtMillis: int
    name: str
    minuteLevelsCsv: str


class LandmarkProgressDto(BaseModel):
    landmarkId: str
    accumulatedMeters: float
    completedCount: int
    updatedAtMillis: int


class PreferencesDto(BaseModel):
    stepsPerFloor: int = 18
    stepHeightCm: int = 16
    weightKg: int = 65
    soundTimbre: str = "ELECTRONIC"
    defaultBufferSeconds: int = 45
    petType: str = "DOG"
    equippedAccessoriesCsv: str = ""
    updatedAtMillis: int = 0


class SyncPayload(BaseModel):
    records: List[WorkoutRecordDto] = Field(default_factory=list)
    buildings: List[BuildingProfileDto] = Field(default_factory=list)
    customCourses: List[CustomCourseDto] = Field(default_factory=list)
    landmarkProgress: List[LandmarkProgressDto] = Field(default_factory=list)
    preferences: Optional[PreferencesDto] = None


class AddBuddyRequest(BaseModel):
    buddyCode: str = Field(min_length=4, max_length=12)


class NudgeBuddyRequest(BaseModel):
    targetUserId: int
    message: str = Field(default="楼梯间在等你，今天一起爬几层！", max_length=100)


class GhostShareRequest(BaseModel):
    modeName: str
    completedFloors: int
    durationSeconds: int
    averageSpm: int
    minuteLevelsCsv: str


class RoomCreateRequest(BaseModel):
    title: str = Field(default="阶拍共爬房", max_length=32)
    goalLabel: str = Field(default="合力爬完 60 层", max_length=32)
    targetFloors: int = Field(default=60, ge=5, le=2000)


# =========================================================================
# WebSocket Co-Climb Room Manager (2-6 Members)
# =========================================================================

class RoomConnectionManager:
    def __init__(self) -> None:
        # room_code -> {user_id: (WebSocket, state_dict)}
        self.rooms: Dict[str, Dict[int, tuple[WebSocket, dict]]] = {}

    async def connect(self, room_code: str, user_id: int, nickname: str, ws: WebSocket) -> bool:
        room = self.rooms.setdefault(room_code, {})
        if user_id not in room and len(room) >= 6:
            await ws.close(code=4001, reason="房间人数已满（最多 6 人）")
            return False
        await ws.accept()
        room[user_id] = (
            ws,
            {"userId": user_id, "nickname": nickname, "floors": 0, "spm": 72, "updatedAt": int(time.time() * 1000)},
        )
        await self.broadcast_roster(room_code)
        return True

    async def disconnect(self, room_code: str, user_id: int) -> None:
        room = self.rooms.get(room_code)
        if not room:
            return
        room.pop(user_id, None)
        if not room:
            self.rooms.pop(room_code, None)
        else:
            await self.broadcast_roster(room_code)

    async def update_progress(self, room_code: str, user_id: int, floors: int, spm: int) -> None:
        room = self.rooms.get(room_code)
        if not room or user_id not in room:
            return
        ws, st = room[user_id]
        st["floors"] = floors
        st["spm"] = spm
        st["updatedAt"] = int(time.time() * 1000)
        room[user_id] = (ws, st)
        await self.broadcast_roster(room_code)

    async def send_pat(self, room_code: str, from_user_id: int, from_nickname: str, target_user_id: int) -> None:
        room = self.rooms.get(room_code)
        if not room or target_user_id not in room:
            return
        target_ws, _ = room[target_user_id]
        try:
            await target_ws.send_text(
                json.dumps(
                    {
                        "type": "pat",
                        "fromUserId": from_user_id,
                        "fromNickname": from_nickname,
                        "message": f"搭子 {from_nickname} 拍了拍你，加油冲！",
                    },
                    ensure_ascii=False,
                )
            )
        except Exception:
            pass

    async def broadcast_roster(self, room_code: str) -> None:
        room = self.rooms.get(room_code)
        if not room:
            return
        members = [st for _, st in room.values()]
        payload = json.dumps({"type": "roster", "roomCode": room_code, "members": members}, ensure_ascii=False)
        for uid, (ws, _) in list(room.items()):
            try:
                await ws.send_text(payload)
            except Exception:
                room.pop(uid, None)


room_manager = RoomConnectionManager()


# =========================================================================
# FastAPI App & Routes
# =========================================================================

app = FastAPI(title="StepBeat Cloud & Buddy API", version="3.2.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

# =========================================================================
# Lightweight Anti-Abuse Protection (IP Rate Limit + Payload Size Limit)
# =========================================================================

MAX_BODY_BYTES = 1 * 1024 * 1024  # 1 MB max per request
RATE_WINDOW_SECONDS = 60
_rate_buckets: Dict[str, Deque[float]] = defaultdict(deque)
_last_cleanup_ts = 0.0


def _client_ip(request: Request) -> str:
    cf_ip = request.headers.get("cf-connecting-ip", "").strip()
    if cf_ip:
        return cf_ip
    xff = request.headers.get("x-forwarded-for", "").strip()
    if xff:
        return xff.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


@app.middleware("http")
async def anti_abuse_middleware(request: Request, call_next):
    global _last_cleanup_ts
    path = request.url.path

    # 1. Payload size guard
    content_length = request.headers.get("content-length")
    if content_length:
        try:
            if int(content_length) > MAX_BODY_BYTES:
                return JSONResponse(status_code=413, content={"detail": "请求体过大，单次上限 1MB"})
        except ValueError:
            pass

    # 2. Sliding-window IP rate limit for API routes
    if path.startswith("/api/") and path != "/api/health":
        ip = _client_ip(request)
        now = time.monotonic()

        if path == "/api/auth/register":
            bucket_key, limit = f"reg:{ip}", 6
        elif path == "/api/admin/login":
            bucket_key, limit = f"admin_login:{ip}", 5
        elif path == "/api/auth/login":
            bucket_key, limit = f"login:{ip}", 15
        else:
            bucket_key, limit = f"api:{ip}", 90

        q = _rate_buckets[bucket_key]
        cutoff = now - RATE_WINDOW_SECONDS
        while q and q[0] < cutoff:
            q.popleft()
        if len(q) >= limit:
            return JSONResponse(
                status_code=429,
                content={"detail": "请求过于频繁，请稍后再试"},
                headers={"Retry-After": str(RATE_WINDOW_SECONDS)},
            )
        q.append(now)

        # Periodic memory cleanup every 5 minutes
        if now - _last_cleanup_ts > 300:
            _last_cleanup_ts = now
            stale = [k for k, v in _rate_buckets.items() if not v or v[-1] < cutoff]
            for k in stale:
                _rate_buckets.pop(k, None)

    return await call_next(request)


@app.on_event("startup")
async def on_startup():
    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)
        # 兼容老版本 stepbeat.db 无损平滑补列（保留已有用户与训练记录）
        alter_statements = [
            "ALTER TABLE users ADD COLUMN buddy_code VARCHAR(8)",
            "ALTER TABLE users ADD COLUMN avatar_style VARCHAR(16) NOT NULL DEFAULT 'RUNNER'",
            "ALTER TABLE workout_records ADD COLUMN building_name VARCHAR(64) NOT NULL DEFAULT ''",
            "ALTER TABLE user_preferences ADD COLUMN pet_type VARCHAR(16) NOT NULL DEFAULT 'DOG'",
            "ALTER TABLE user_preferences ADD COLUMN equipped_accessories_csv TEXT NOT NULL DEFAULT ''",
        ]
        for stmt in alter_statements:
            try:
                await conn.execute(text(stmt))
            except Exception:
                pass
        # 为老用户自动补齐唯一 6 位搭子码
        rows = (await conn.execute(text("SELECT id FROM users WHERE buddy_code IS NULL OR buddy_code = ''"))).fetchall()
        for (uid,) in rows:
            code = generate_buddy_code()
            await conn.execute(text("UPDATE users SET buddy_code = :c WHERE id = :uid"), {"c": code, "uid": uid})


@app.get("/api/health")
async def health():
    return {"status": "ok", "service": "stepbeat-api", "version": "3.2.0", "time": int(time.time())}


async def _read_app_version_config(db: AsyncSession) -> dict:
    default_latest = os.environ.get("STEPBEAT_LATEST_VERSION", "3.1.1").strip()
    default_notes = os.environ.get(
        "STEPBEAT_RELEASE_NOTES",
        "1. 全新「马卡龙阶梯小人」应用图标上线；\n2. 新增进入 App 自动检查新版本更新提示；\n3. 服务端新增防刷限流保护与稳定性优化。",
    ).strip()
    default_dl = os.environ.get(
        "STEPBEAT_DOWNLOAD_URL",
        f"https://github.com/Peyjee-W/StepBeat/releases/download/v{default_latest}/StepBeat-v{default_latest}.apk",
    ).strip()
    default_page = os.environ.get(
        "STEPBEAT_RELEASE_PAGE",
        f"https://github.com/Peyjee-W/StepBeat/releases/tag/v{default_latest}",
    ).strip()

    row = (await db.execute(select(AppConfig).where(AppConfig.key == "app_version"))).scalar_one_or_none()
    if row:
        try:
            saved = json.loads(row.value)
            return {
                "latestVersion": str(saved.get("latestVersion") or default_latest).strip(),
                "releaseNotes": str(saved.get("releaseNotes") or default_notes).strip(),
                "downloadUrl": str(saved.get("downloadUrl") or default_dl).strip(),
                "releasePageUrl": str(saved.get("releasePageUrl") or default_page).strip(),
            }
        except Exception:
            pass
    return {
        "latestVersion": default_latest,
        "releaseNotes": default_notes,
        "downloadUrl": default_dl,
        "releasePageUrl": default_page,
    }


@app.get("/api/app-version")
async def app_version(db: AsyncSession = Depends(get_db)):
    return await _read_app_version_config(db)


# --- 1. 认证模块 ---

@app.post("/api/auth/register", response_model=AuthResponse)
async def register(req: RegisterRequest, db: AsyncSession = Depends(get_db)):
    uname = req.username.strip()
    exists = (await db.execute(select(User).where(func.lower(User.username) == uname.lower()))).scalar_one_or_none()
    if exists:
        raise HTTPException(status_code=409, detail="该账号已被注册")

    code = generate_buddy_code()
    while (await db.execute(select(User).where(User.buddy_code == code))).scalar_one_or_none() is not None:
        code = generate_buddy_code()

    salt, pwd_hash = hash_password(req.password)
    now = int(time.time() * 1000)
    user = User(
        username=uname,
        nickname=(req.nickname or "").strip() or uname,
        buddy_code=code,
        avatar_style=req.avatarStyle,
        password_salt=salt,
        password_hash=pwd_hash,
        created_at=now,
    )
    db.add(user)
    await db.commit()
    await db.refresh(user)

    return AuthResponse(
        token=create_token(user.id, user.username),
        user=UserProfileDto(
            id=user.id,
            username=user.username,
            nickname=user.nickname,
            buddyCode=user.buddy_code,
            avatarStyle=user.avatar_style,
            createdAt=user.created_at,
        ),
    )


@app.post("/api/auth/login", response_model=AuthResponse)
async def login(req: LoginRequest, db: AsyncSession = Depends(get_db)):
    uname = req.username.strip()
    user = (await db.execute(select(User).where(func.lower(User.username) == uname.lower()))).scalar_one_or_none()
    if not user or not verify_password(req.password, user.password_salt, user.password_hash):
        raise HTTPException(status_code=401, detail="账号或密码错误")

    return AuthResponse(
        token=create_token(user.id, user.username),
        user=UserProfileDto(
            id=user.id,
            username=user.username,
            nickname=user.nickname,
            buddyCode=user.buddy_code,
            avatarStyle=user.avatar_style,
            createdAt=user.created_at,
        ),
    )


@app.get("/api/auth/me", response_model=UserProfileDto)
async def auth_me(user: User = Depends(get_current_user)):
    return UserProfileDto(
        id=user.id,
        username=user.username,
        nickname=user.nickname,
        buddyCode=user.buddy_code,
        avatarStyle=user.avatar_style,
        createdAt=user.created_at,
    )


# --- 2. 云端增量同步 ---

@app.post("/api/sync/push")
async def sync_push(payload: SyncPayload, user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    for r in payload.records:
        existing = (
            await db.execute(
                select(WorkoutRecord).where(
                    WorkoutRecord.user_id == user.id,
                    WorkoutRecord.started_at_millis == r.startedAtMillis,
                )
            )
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                WorkoutRecord(
                    user_id=user.id,
                    started_at_millis=r.startedAtMillis,
                    mode_name=r.modeName,
                    landmark_id=r.landmarkId,
                    building_name=r.buildingName,
                    duration_seconds=r.durationSeconds,
                    total_steps=r.totalSteps,
                    completed_floors=r.completedFloors,
                    elevation_meters=r.elevationMeters,
                    calories_kcal=r.caloriesKcal,
                    average_spm=r.averageSpm,
                    peak_level=r.peakLevel,
                    minute_levels_csv=r.minuteLevelsCsv,
                )
            )

    for b in payload.buildings:
        existing = (
            await db.execute(
                select(BuildingProfile).where(
                    BuildingProfile.user_id == user.id,
                    BuildingProfile.created_at_millis == b.createdAtMillis,
                )
            )
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                BuildingProfile(
                    user_id=user.id,
                    created_at_millis=b.createdAtMillis,
                    custom_name=b.customName,
                    total_floors=b.totalFloors,
                    steps_per_floor=b.stepsPerFloor,
                    step_height_cm=b.stepHeightCm,
                    latitude=b.latitude,
                    longitude=b.longitude,
                    wifi_ssid=b.wifiSsid,
                    best_floors=b.bestFloors,
                )
            )
        else:
            existing.custom_name = b.customName
            existing.total_floors = b.totalFloors
            existing.steps_per_floor = b.stepsPerFloor
            existing.step_height_cm = b.stepHeightCm
            existing.latitude = b.latitude
            existing.longitude = b.longitude
            existing.wifi_ssid = b.wifiSsid
            existing.best_floors = max(existing.best_floors, b.bestFloors)

    for c in payload.customCourses:
        existing = (
            await db.execute(
                select(CustomCourse).where(
                    CustomCourse.user_id == user.id,
                    CustomCourse.created_at_millis == c.createdAtMillis,
                )
            )
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                CustomCourse(
                    user_id=user.id,
                    created_at_millis=c.createdAtMillis,
                    name=c.name,
                    minute_levels_csv=c.minuteLevelsCsv,
                )
            )

    for lp in payload.landmarkProgress:
        existing = (
            await db.execute(
                select(LandmarkProgress).where(
                    LandmarkProgress.user_id == user.id,
                    LandmarkProgress.landmark_id == lp.landmarkId,
                )
            )
        ).scalar_one_or_none()
        if existing is None:
            db.add(
                LandmarkProgress(
                    user_id=user.id,
                    landmark_id=lp.landmarkId,
                    accumulated_meters=lp.accumulatedMeters,
                    completed_count=lp.completedCount,
                    updated_at_millis=lp.updatedAtMillis,
                )
            )
        else:
            existing.accumulated_meters = max(existing.accumulated_meters, lp.accumulatedMeters)
            existing.completed_count = max(existing.completed_count, lp.completedCount)
            existing.updated_at_millis = max(existing.updated_at_millis, lp.updatedAtMillis)

    if payload.preferences is not None:
        p = payload.preferences
        existing = (await db.execute(select(UserPreference).where(UserPreference.user_id == user.id))).scalar_one_or_none()
        now = p.updatedAtMillis or int(time.time() * 1000)
        if existing is None:
            db.add(
                UserPreference(
                    user_id=user.id,
                    steps_per_floor=p.stepsPerFloor,
                    step_height_cm=p.stepHeightCm,
                    weight_kg=p.weightKg,
                    sound_timbre=p.soundTimbre,
                    default_buffer_seconds=p.defaultBufferSeconds,
                    pet_type=p.petType,
                    equipped_accessories_csv=p.equippedAccessoriesCsv,
                    updated_at_millis=now,
                )
            )
        else:
            existing.steps_per_floor = p.stepsPerFloor
            existing.step_height_cm = p.stepHeightCm
            existing.weight_kg = p.weightKg
            existing.sound_timbre = p.soundTimbre
            existing.default_buffer_seconds = p.defaultBufferSeconds
            existing.pet_type = p.petType
            existing.equipped_accessories_csv = p.equippedAccessoriesCsv
            existing.updated_at_millis = now

    await db.commit()
    return {"ok": True, "syncedAt": int(time.time() * 1000)}


@app.get("/api/sync/pull", response_model=SyncPayload)
async def sync_pull(user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    recs = (
        await db.execute(select(WorkoutRecord).where(WorkoutRecord.user_id == user.id).order_by(WorkoutRecord.started_at_millis.desc()))
    ).scalars().all()
    blds = (await db.execute(select(BuildingProfile).where(BuildingProfile.user_id == user.id))).scalars().all()
    courses = (await db.execute(select(CustomCourse).where(CustomCourse.user_id == user.id))).scalars().all()
    lms = (await db.execute(select(LandmarkProgress).where(LandmarkProgress.user_id == user.id))).scalars().all()
    pref = (await db.execute(select(UserPreference).where(UserPreference.user_id == user.id))).scalar_one_or_none()

    return SyncPayload(
        records=[
            WorkoutRecordDto(
                startedAtMillis=r.started_at_millis,
                modeName=r.mode_name,
                landmarkId=r.landmark_id,
                buildingName=r.building_name,
                durationSeconds=r.duration_seconds,
                totalSteps=r.total_steps,
                completedFloors=r.completed_floors,
                elevationMeters=r.elevation_meters,
                caloriesKcal=r.calories_kcal,
                averageSpm=r.average_spm,
                peakLevel=r.peak_level,
                minuteLevelsCsv=r.minute_levels_csv,
            )
            for r in recs
        ],
        buildings=[
            BuildingProfileDto(
                createdAtMillis=b.created_at_millis,
                customName=b.custom_name,
                totalFloors=b.total_floors,
                stepsPerFloor=b.steps_per_floor,
                stepHeightCm=b.step_height_cm,
                latitude=b.latitude,
                longitude=b.longitude,
                wifiSsid=b.wifi_ssid,
                bestFloors=b.best_floors,
            )
            for b in blds
        ],
        customCourses=[
            CustomCourseDto(createdAtMillis=c.created_at_millis, name=c.name, minuteLevelsCsv=c.minute_levels_csv)
            for c in courses
        ],
        landmarkProgress=[
            LandmarkProgressDto(
                landmarkId=l.landmark_id,
                accumulatedMeters=l.accumulated_meters,
                completedCount=l.completed_count,
                updatedAtMillis=l.updated_at_millis,
            )
            for l in lms
        ],
        preferences=PreferencesDto(
            stepsPerFloor=pref.steps_per_floor,
            stepHeightCm=pref.step_height_cm,
            weightKg=pref.weight_kg,
            soundTimbre=pref.sound_timbre,
            defaultBufferSeconds=pref.default_buffer_seconds,
            petType=pref.pet_type,
            equippedAccessoriesCsv=pref.equipped_accessories_csv,
            updatedAtMillis=pref.updated_at_millis,
        )
        if pref
        else None,
    )


# --- 3. 搭子互动：加好友、周榜、催练 ---

@app.post("/api/buddies/add")
async def add_buddy(req: AddBuddyRequest, user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    code = req.buddyCode.strip().upper()
    target = (await db.execute(select(User).where(User.buddy_code == code))).scalar_one_or_none()
    if not target:
        raise HTTPException(status_code=404, detail="搭子码不存在，请核对后重试")
    if target.id == user.id:
        raise HTTPException(status_code=400, detail="不能添加自己为爬楼搭子")

    now = int(time.time() * 1000)
    for u1, u2 in ((user.id, target.id), (target.id, user.id)):
        exists = (
            await db.execute(
                select(BuddyRelation).where(BuddyRelation.user_id == u1, BuddyRelation.buddy_user_id == u2)
            )
        ).scalar_one_or_none()
        if exists is None:
            db.add(BuddyRelation(user_id=u1, buddy_user_id=u2, created_at=now))
    await db.commit()
    return {"ok": True, "buddyNickname": target.nickname, "buddyCode": target.buddy_code}


@app.get("/api/buddies/weekly-rank")
async def buddies_weekly_rank(user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    seven_days_ago = int((time.time() - 7 * 86400) * 1000)
    now_ms = int(time.time() * 1000)

    rel_rows = (await db.execute(select(BuddyRelation.buddy_user_id).where(BuddyRelation.user_id == user.id))).scalars().all()
    participant_ids = list({user.id, *rel_rows})

    users_list = (await db.execute(select(User).where(User.id.in_(participant_ids)))).scalars().all()
    ranking = []
    for u in users_list:
        recs = (
            await db.execute(
                select(WorkoutRecord).where(WorkoutRecord.user_id == u.id).order_by(WorkoutRecord.started_at_millis.desc())
            )
        ).scalars().all()
        weekly_meters = round(sum(r.elevation_meters for r in recs if r.started_at_millis >= seven_days_ago), 1)
        weekly_floors = sum(r.completed_floors for r in recs if r.started_at_millis >= seven_days_ago)
        last_ts = recs[0].started_at_millis if recs else 0
        inactive_days = int((now_ms - last_ts) / 86_400_000) if last_ts > 0 else 99
        ranking.append(
            {
                "userId": u.id,
                "nickname": u.nickname,
                "buddyCode": u.buddy_code,
                "isMe": u.id == user.id,
                "weeklyMeters": weekly_meters,
                "weeklyFloors": weekly_floors,
                "inactiveDays": inactive_days,
                "canNudge": (u.id != user.id and inactive_days >= 2),
            }
        )
    ranking.sort(key=lambda item: item["weeklyMeters"], reverse=True)

    # 同时拉取发给当前用户的未读催练提醒
    nudges = (
        await db.execute(
            select(BuddyNudge).where(BuddyNudge.to_user_id == user.id, BuddyNudge.delivered == False)  # noqa: E712
        )
    ).scalars().all()
    nudge_msgs = [{"fromNickname": n.from_nickname, "message": n.message, "createdAt": n.created_at} for n in nudges]
    for n in nudges:
        n.delivered = True
    await db.commit()

    return {"myBuddyCode": user.buddy_code, "ranking": ranking, "nudges": nudge_msgs}


@app.post("/api/buddies/nudge")
async def nudge_buddy(req: NudgeBuddyRequest, user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    db.add(
        BuddyNudge(
            from_user_id=user.id,
            to_user_id=req.targetUserId,
            from_nickname=user.nickname,
            message=req.message.strip() or f"{user.nickname} 催你去爬楼啦！",
            created_at=int(time.time() * 1000),
            delivered=False,
        )
    )
    await db.commit()
    return {"ok": True}


# --- 4. 异步影子战书 ---

@app.post("/api/ghost/share")
async def share_ghost(req: GhostShareRequest, user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    code = f"G{secrets.token_hex(2).upper()}{secrets.randbelow(9)}"
    challenge = GhostChallenge(
        code=code,
        creator_nickname=user.nickname,
        mode_name=req.modeName,
        completed_floors=req.completedFloors,
        duration_seconds=req.durationSeconds,
        average_spm=req.averageSpm,
        minute_levels_csv=req.minuteLevelsCsv,
        created_at=int(time.time() * 1000),
    )
    db.add(challenge)
    await db.commit()
    return {"code": code, "creatorNickname": user.nickname}


@app.get("/api/ghost/{code}")
async def get_ghost(code: str, db: AsyncSession = Depends(get_db)):
    c = (await db.execute(select(GhostChallenge).where(GhostChallenge.code == code.strip().upper()))).scalar_one_or_none()
    if not c:
        raise HTTPException(status_code=404, detail="战书口令无效或已过期")
    return {
        "code": c.code,
        "creatorNickname": c.creator_nickname,
        "modeName": c.mode_name,
        "completedFloors": c.completed_floors,
        "durationSeconds": c.duration_seconds,
        "averageSpm": c.average_spm,
        "minuteLevelsCsv": c.minute_levels_csv,
    }


# --- 5. 实时共爬房间（2-6 人） + WebSocket 进度广播与拍一拍 ---

@app.post("/api/rooms/create")
async def create_room(req: RoomCreateRequest, user: User = Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    code = "".join(str(secrets.randbelow(10)) for _ in range(4))
    while (await db.execute(select(CoClimbRoom).where(CoClimbRoom.room_code == code))).scalar_one_or_none() is not None:
        code = "".join(str(secrets.randbelow(10)) for _ in range(4))
    room = CoClimbRoom(
        room_code=code,
        host_user_id=user.id,
        title=req.title,
        goal_label=req.goalLabel,
        target_floors=req.targetFloors,
        created_at=int(time.time() * 1000),
    )
    db.add(room)
    await db.commit()
    return {
        "roomCode": room.room_code,
        "title": room.title,
        "goalLabel": room.goal_label,
        "targetFloors": room.target_floors,
    }


@app.websocket("/ws/rooms/{room_code}")
async def room_websocket(websocket: WebSocket, room_code: str, token: str = ""):
    try:
        payload = jwt.decode(token, SECRET_KEY, algorithms=[JWT_ALGORITHM])
        user_id = int(payload["sub"])
        async with SessionLocal() as db:
            user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
            nickname = user.nickname if user else f"爬楼人{user_id}"
    except Exception:
        await websocket.close(code=4401, reason="鉴权失败")
        return

    accepted = await room_manager.connect(room_code, user_id, nickname, websocket)
    if not accepted:
        return
    try:
        while True:
            raw = await websocket.receive_text()
            msg = json.loads(raw)
            msg_type = msg.get("type")
            if msg_type == "progress":
                await room_manager.update_progress(
                    room_code,
                    user_id,
                    floors=int(msg.get("floors", 0)),
                    spm=int(msg.get("spm", 72)),
                )
            elif msg_type == "pat":
                target_id = int(msg.get("targetUserId", 0))
                if target_id > 0:
                    await room_manager.send_pat(room_code, user_id, nickname, target_id)
    except WebSocketDisconnect:
        await room_manager.disconnect(room_code, user_id)
    except Exception:
        await room_manager.disconnect(room_code, user_id)


# =========================================================================
# 5.5 全服「周末合力登顶」限时共爬活动（无需加好友，零社交压力）
# =========================================================================

WEEKEND_TARGET_METERS = 1_000_000.0


class WeekendContributeRequest(BaseModel):
    meters: float = Field(ge=0.0, le=50000.0)
    floors: int = Field(ge=0, le=5000)


def _current_weekend_meta() -> tuple[str, bool, str]:
    tz_cn = timezone(timedelta(hours=8))
    now_cn = datetime.now(tz_cn)
    iso = now_cn.isocalendar()
    week_key = f"{iso.year}-W{iso.week:02d}"
    is_weekend = now_cn.weekday() >= 4  # 周五(4) ~ 周日(6)
    status_label = "周末限时进行中" if is_weekend else "周五开启 · 提前热身可计入"
    return week_key, is_weekend, status_label


def _optional_actor_key(request: Request, authorization: Optional[str]) -> str:
    if authorization and authorization.startswith("Bearer "):
        token = authorization.removeprefix("Bearer ").strip()
        try:
            payload = jwt.decode(token, SECRET_KEY, algorithms=[JWT_ALGORITHM])
            uid = payload.get("sub")
            if uid:
                return f"u:{uid}"
        except Exception:
            pass
    return f"ip:{hashlib.sha256(_client_ip(request).encode('utf-8')).hexdigest()[:16]}"


async def _build_weekend_status(db: AsyncSession, actor_key: str) -> dict:
    week_key, is_weekend, status_label = _current_weekend_meta()
    agg = (
        await db.execute(
            select(
                func.coalesce(func.sum(WeekendEventContribution.meters), 0.0),
                func.count(WeekendEventContribution.id),
            ).where(WeekendEventContribution.week_key == week_key)
        )
    ).one()
    total_meters = round(float(agg[0] or 0.0), 1)
    participants = int(agg[1] or 0)

    mine = (
        await db.execute(
            select(WeekendEventContribution).where(
                WeekendEventContribution.week_key == week_key,
                WeekendEventContribution.actor_key == actor_key,
            )
        )
    ).scalar_one_or_none()
    my_meters = round(float(mine.meters), 1) if mine else 0.0
    # 参与贡献或全服达标后自动解锁限定版小宠宇航员头盔
    helmet_unlocked = (my_meters > 0.0 and total_meters >= WEEKEND_TARGET_METERS) or (my_meters >= 10.0)

    return {
        "weekKey": week_key,
        "title": "全服周末合力登顶",
        "subtitle": "合力爬升 100 万米，冲向空间站",
        "isActiveWeekend": is_weekend,
        "statusLabel": status_label,
        "totalMeters": total_meters,
        "targetMeters": WEEKEND_TARGET_METERS,
        "participantCount": participants,
        "myMeters": my_meters,
        "rewardLabel": "宇航员头盔（小宠限定装扮）",
        "helmetUnlocked": helmet_unlocked,
    }


@app.get("/api/events/weekend-climb")
async def get_weekend_climb(
    request: Request,
    authorization: Optional[str] = Header(default=None),
    db: AsyncSession = Depends(get_db),
):
    actor_key = _optional_actor_key(request, authorization)
    return await _build_weekend_status(db, actor_key)


@app.post("/api/events/weekend-climb/contribute")
async def contribute_weekend_climb(
    req: WeekendContributeRequest,
    request: Request,
    authorization: Optional[str] = Header(default=None),
    db: AsyncSession = Depends(get_db),
):
    week_key, _, _ = _current_weekend_meta()
    actor_key = _optional_actor_key(request, authorization)
    now_ms = int(time.time() * 1000)
    row = (
        await db.execute(
            select(WeekendEventContribution).where(
                WeekendEventContribution.week_key == week_key,
                WeekendEventContribution.actor_key == actor_key,
            )
        )
    ).scalar_one_or_none()
    if row:
        row.meters = float(row.meters) + float(req.meters)
        row.floors = int(row.floors) + int(req.floors)
        row.updated_at = now_ms
    else:
        db.add(
            WeekendEventContribution(
                week_key=week_key,
                actor_key=actor_key,
                meters=float(req.meters),
                floors=int(req.floors),
                updated_at=now_ms,
            )
        )
    await db.commit()
    return await _build_weekend_status(db, actor_key)


# =========================================================================
# 6. Admin Management Dashboard & APIs (/admin + /api/admin/*)
# =========================================================================

class AdminLoginRequest(BaseModel):
    password: str = Field(min_length=1, max_length=128)


class AdminResetPasswordRequest(BaseModel):
    newPassword: str = Field(min_length=6, max_length=64)


class AdminUpdateNicknameRequest(BaseModel):
    nickname: str = Field(min_length=1, max_length=24)


class AdminAppVersionUpdateRequest(BaseModel):
    latestVersion: str = Field(min_length=1, max_length=32)
    releaseNotes: str = Field(min_length=1, max_length=2000)
    downloadUrl: str = Field(min_length=1, max_length=512)
    releasePageUrl: str = Field(min_length=1, max_length=512)


@app.get("/admin", response_class=HTMLResponse)
async def admin_dashboard_page():
    html_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "admin.html")
    if not os.path.exists(html_path):
        return HTMLResponse("<h3>admin.html not found</h3>", status_code=404)
    with open(html_path, "r", encoding="utf-8") as f:
        return HTMLResponse(f.read())


@app.post("/api/admin/login")
async def admin_login(req: AdminLoginRequest):
    if not hmac.compare_digest(req.password.strip(), ADMIN_PASSWORD):
        raise HTTPException(status_code=401, detail="管理员密码错误")
    return {"token": create_admin_token(), "expiresIn": ADMIN_JWT_EXPIRE_SECONDS}


@app.get("/api/admin/overview")
async def admin_overview(_: str = Depends(require_admin), db: AsyncSession = Depends(get_db)):
    now_ms = int(time.time() * 1000)
    day_start_ms = now_ms - 24 * 3600 * 1000

    total_users = (await db.execute(select(func.count(User.id)))).scalar() or 0
    today_new_users = (
        await db.execute(select(func.count(User.id)).where(User.created_at >= day_start_ms))
    ).scalar() or 0

    workout_agg = (
        await db.execute(
            select(
                func.count(WorkoutRecord.id),
                func.coalesce(func.sum(WorkoutRecord.completed_floors), 0),
                func.coalesce(func.sum(WorkoutRecord.elevation_meters), 0.0),
                func.coalesce(func.sum(WorkoutRecord.calories_kcal), 0),
            )
        )
    ).one()

    total_buildings = (await db.execute(select(func.count(BuildingProfile.id)))).scalar() or 0
    total_ghosts = (await db.execute(select(func.count(GhostChallenge.code)))).scalar() or 0

    recent_rows = (
        await db.execute(
            select(WorkoutRecord, User.nickname, User.username)
            .join(User, User.id == WorkoutRecord.user_id)
            .order_by(WorkoutRecord.started_at_millis.desc())
            .limit(10)
        )
    ).all()

    recent_workouts = [
        {
            "id": rec.id,
            "userId": rec.user_id,
            "username": uname,
            "nickname": nick,
            "modeName": rec.mode_name,
            "buildingName": rec.building_name,
            "completedFloors": rec.completed_floors,
            "elevationMeters": round(float(rec.elevation_meters), 1),
            "caloriesKcal": rec.calories_kcal,
            "durationSeconds": rec.duration_seconds,
            "startedAtMillis": rec.started_at_millis,
        }
        for rec, nick, uname in recent_rows
    ]

    active_rooms_count = len(room_manager.rooms)
    active_members_count = sum(len(members) for members in room_manager.rooms.values())

    return {
        "totalUsers": int(total_users),
        "todayNewUsers": int(today_new_users),
        "totalWorkouts": int(workout_agg[0] or 0),
        "totalFloors": int(workout_agg[1] or 0),
        "totalMeters": round(float(workout_agg[2] or 0.0), 1),
        "totalCalories": int(workout_agg[3] or 0),
        "totalBuildings": int(total_buildings),
        "totalGhosts": int(total_ghosts),
        "activeRoomsCount": active_rooms_count,
        "activeRoomMembersCount": active_members_count,
        "recentWorkouts": recent_workouts,
    }


@app.get("/api/admin/users")
async def admin_list_users(
    q: str = Query(default="", max_length=64),
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, ge=1, le=100),
    _: str = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    kw = q.strip().lower()
    stmt = select(User)
    count_stmt = select(func.count(User.id))
    if kw:
        like_pat = f"%{kw}%"
        cond = (
            func.lower(User.username).like(like_pat)
            | func.lower(User.nickname).like(like_pat)
            | func.lower(User.buddy_code).like(like_pat)
        )
        stmt = stmt.where(cond)
        count_stmt = count_stmt.where(cond)

    total = int((await db.execute(count_stmt)).scalar() or 0)
    users = (
        await db.execute(
            stmt.order_by(User.created_at.desc()).offset((page - 1) * page_size).limit(page_size)
        )
    ).scalars().all()

    user_ids = [u.id for u in users]
    workout_stats: Dict[int, tuple] = {}
    building_counts: Dict[int, int] = {}

    if user_ids:
        w_rows = (
            await db.execute(
                select(
                    WorkoutRecord.user_id,
                    func.count(WorkoutRecord.id),
                    func.coalesce(func.sum(WorkoutRecord.completed_floors), 0),
                    func.coalesce(func.sum(WorkoutRecord.elevation_meters), 0.0),
                    func.max(WorkoutRecord.started_at_millis),
                )
                .where(WorkoutRecord.user_id.in_(user_ids))
                .group_by(WorkoutRecord.user_id)
            )
        ).all()
        for uid, cnt, floors, meters, last_ts in w_rows:
            workout_stats[uid] = (int(cnt), int(floors or 0), round(float(meters or 0.0), 1), int(last_ts or 0))

        b_rows = (
            await db.execute(
                select(BuildingProfile.user_id, func.count(BuildingProfile.id))
                .where(BuildingProfile.user_id.in_(user_ids))
                .group_by(BuildingProfile.user_id)
            )
        ).all()
        for uid, bcnt in b_rows:
            building_counts[uid] = int(bcnt)

    items = []
    for u in users:
        cnt, floors, meters, last_ts = workout_stats.get(u.id, (0, 0, 0.0, 0))
        items.append(
            {
                "id": u.id,
                "username": u.username,
                "nickname": u.nickname,
                "buddyCode": u.buddy_code,
                "avatarStyle": u.avatar_style,
                "createdAt": u.created_at,
                "workoutCount": cnt,
                "totalFloors": floors,
                "totalMeters": meters,
                "buildingCount": building_counts.get(u.id, 0),
                "lastActiveAt": last_ts,
            }
        )

    return {"total": total, "page": page, "pageSize": page_size, "items": items}


@app.get("/api/admin/users/{user_id}")
async def admin_user_detail(user_id: int, _: str = Depends(require_admin), db: AsyncSession = Depends(get_db)):
    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")

    workouts = (
        await db.execute(
            select(WorkoutRecord)
            .where(WorkoutRecord.user_id == user_id)
            .order_by(WorkoutRecord.started_at_millis.desc())
            .limit(20)
        )
    ).scalars().all()
    buildings = (
        await db.execute(
            select(BuildingProfile).where(BuildingProfile.user_id == user_id).order_by(BuildingProfile.id.desc())
        )
    ).scalars().all()
    landmarks = (
        await db.execute(select(LandmarkProgress).where(LandmarkProgress.user_id == user_id))
    ).scalars().all()
    buddy_ids = (
        await db.execute(select(BuddyRelation.buddy_user_id).where(BuddyRelation.user_id == user_id))
    ).scalars().all()
    buddies = []
    if buddy_ids:
        b_users = (await db.execute(select(User).where(User.id.in_(buddy_ids)))).scalars().all()
        buddies = [{"id": b.id, "username": b.username, "nickname": b.nickname, "buddyCode": b.buddy_code} for b in b_users]

    return {
        "user": {
            "id": user.id,
            "username": user.username,
            "nickname": user.nickname,
            "buddyCode": user.buddy_code,
            "avatarStyle": user.avatar_style,
            "createdAt": user.created_at,
        },
        "workouts": [
            {
                "id": r.id,
                "modeName": r.mode_name,
                "buildingName": r.building_name,
                "completedFloors": r.completed_floors,
                "elevationMeters": round(float(r.elevation_meters), 1),
                "caloriesKcal": r.calories_kcal,
                "averageSpm": r.average_spm,
                "peakLevel": r.peak_level,
                "durationSeconds": r.duration_seconds,
                "startedAtMillis": r.started_at_millis,
            }
            for r in workouts
        ],
        "buildings": [
            {
                "id": b.id,
                "customName": b.custom_name,
                "totalFloors": b.total_floors,
                "stepsPerFloor": b.steps_per_floor,
                "bestFloors": b.best_floors,
            }
            for b in buildings
        ],
        "landmarks": [
            {
                "landmarkId": lp.landmark_id,
                "accumulatedMeters": round(float(lp.accumulated_meters), 1),
                "completedCount": lp.completed_count,
            }
            for lp in landmarks
        ],
        "buddies": buddies,
    }


@app.put("/api/admin/users/{user_id}/password")
async def admin_reset_password(
    user_id: int,
    req: AdminResetPasswordRequest,
    _: str = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    salt, pwd_hash = hash_password(req.newPassword)
    user.password_salt = salt
    user.password_hash = pwd_hash
    await db.commit()
    return {"ok": True}


@app.put("/api/admin/users/{user_id}/nickname")
async def admin_update_nickname(
    user_id: int,
    req: AdminUpdateNicknameRequest,
    _: str = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")
    user.nickname = req.nickname.strip()
    await db.commit()
    return {"ok": True, "nickname": user.nickname}


@app.delete("/api/admin/users/{user_id}")
async def admin_delete_user(
    user_id: int,
    _: str = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="用户不存在")

    await db.execute(delete(WorkoutRecord).where(WorkoutRecord.user_id == user_id))
    await db.execute(delete(BuildingProfile).where(BuildingProfile.user_id == user_id))
    await db.execute(delete(CustomCourse).where(CustomCourse.user_id == user_id))
    await db.execute(delete(LandmarkProgress).where(LandmarkProgress.user_id == user_id))
    await db.execute(delete(UserPreference).where(UserPreference.user_id == user_id))
    await db.execute(
        delete(BuddyRelation).where((BuddyRelation.user_id == user_id) | (BuddyRelation.buddy_user_id == user_id))
    )
    await db.execute(
        delete(BuddyNudge).where((BuddyNudge.from_user_id == user_id) | (BuddyNudge.to_user_id == user_id))
    )
    await db.execute(delete(CoClimbRoom).where(CoClimbRoom.host_user_id == user_id))
    await db.delete(user)
    await db.commit()
    return {"ok": True}


@app.get("/api/admin/rooms")
async def admin_active_rooms(_: str = Depends(require_admin)):
    rooms = []
    for code, members_map in room_manager.rooms.items():
        rooms.append(
            {
                "roomCode": code,
                "memberCount": len(members_map),
                "members": [st for _, st in members_map.values()],
            }
        )
    return {"rooms": rooms}


@app.get("/api/admin/app-version")
async def admin_get_app_version(_: str = Depends(require_admin), db: AsyncSession = Depends(get_db)):
    return await _read_app_version_config(db)


@app.put("/api/admin/app-version")
async def admin_update_app_version(
    req: AdminAppVersionUpdateRequest,
    _: str = Depends(require_admin),
    db: AsyncSession = Depends(get_db),
):
    payload = {
        "latestVersion": req.latestVersion.strip().lstrip("vV"),
        "releaseNotes": req.releaseNotes.strip(),
        "downloadUrl": req.downloadUrl.strip(),
        "releasePageUrl": req.releasePageUrl.strip(),
    }
    now_ms = int(time.time() * 1000)
    row = (await db.execute(select(AppConfig).where(AppConfig.key == "app_version"))).scalar_one_or_none()
    if row:
        row.value = json.dumps(payload, ensure_ascii=False)
        row.updated_at = now_ms
    else:
        db.add(AppConfig(key="app_version", value=json.dumps(payload, ensure_ascii=False), updated_at=now_ms))
    await db.commit()
    return {"ok": True, **payload}
