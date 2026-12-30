import hashlib
import hmac
import json
import os
import secrets
import time
from collections import defaultdict, deque
from typing import Deque, Dict, List, Optional

import jwt
from fastapi import Depends, FastAPI, Header, HTTPException, Request, WebSocket, WebSocketDisconnect, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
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
        {"sub": str(user_id), "username": username, "iat": now, "exp": now + JWT_EXPIRE_SECONDS},
        SECRET_KEY,
        algorithm=JWT_ALGORITHM,
    )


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

app = FastAPI(title="StepBeat Cloud & Buddy API", version="3.1.1")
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
    return {"status": "ok", "service": "stepbeat-api", "version": "3.1.1", "time": int(time.time())}


@app.get("/api/app-version")
async def app_version():
    latest = os.environ.get("STEPBEAT_LATEST_VERSION", "3.1.1").strip()
    notes = os.environ.get(
        "STEPBEAT_RELEASE_NOTES",
        "1. 全新「马卡龙阶梯小人」应用图标上线；\n2. 新增进入 App 自动检查新版本更新提示；\n3. 服务端新增防刷限流保护与稳定性优化。",
    ).strip()
    download_url = os.environ.get(
        "STEPBEAT_DOWNLOAD_URL",
        f"https://github.com/Peyjee-W/StepBeat/releases/download/v{latest}/StepBeat-v{latest}.apk",
    ).strip()
    release_page = os.environ.get(
        "STEPBEAT_RELEASE_PAGE",
        f"https://github.com/Peyjee-W/StepBeat/releases/tag/v{latest}",
    ).strip()
    return {
        "latestVersion": latest,
        "releaseNotes": notes,
        "downloadUrl": download_url,
        "releasePageUrl": release_page,
    }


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
