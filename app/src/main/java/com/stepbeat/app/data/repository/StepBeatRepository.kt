package com.stepbeat.app.data.repository

import com.stepbeat.app.data.datastore.AuthPreferencesStore
import com.stepbeat.app.data.datastore.UserPreferencesStore
import com.stepbeat.app.data.db.StepBeatDatabase
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import com.stepbeat.app.data.db.entity.CustomCourseEntity
import com.stepbeat.app.data.db.entity.LandmarkProgressEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.network.CloudSyncData
import com.stepbeat.app.data.network.StepBeatCloudClient
import com.stepbeat.app.domain.model.WorkoutSessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class WeeklyCheckInSummary(
    val checkedDayIndices: Set<Int>, // 0 = 周一 .. 6 = 周日
    val streakDays: Int,
)

class StepBeatRepository(private val db: StepBeatDatabase) {

    val allRecordsFlow: Flow<List<WorkoutRecordEntity>> = db.workoutRecordDao().observeAll()

    val customCoursesFlow: Flow<List<CustomCourseEntity>> = db.customCourseDao().observeAll()

    val buildingsFlow: Flow<List<BuildingProfileEntity>> = db.buildingProfileDao().observeAll()

    val defaultBuildingFlow: Flow<BuildingProfileEntity?> = db.buildingProfileDao().observeDefault()

    val landmarkProgressMapFlow: Flow<Map<String, LandmarkProgressEntity>> =
        db.landmarkProgressDao().observeAll().map { list ->
            list.associateBy { it.landmarkId }
        }

    val weeklyCheckInFlow: Flow<WeeklyCheckInSummary> = allRecordsFlow.map { records ->
        computeWeeklyCheckIn(records)
    }

    suspend fun saveCompletedWorkout(state: WorkoutSessionState): Long {
        val safeDuration = state.elapsedSeconds.coerceAtLeast(1)
        val avgSpm = if (state.totalSteps > 0) {
            ((state.totalSteps * 60.0) / safeDuration).roundToInt().coerceIn(24, 155)
        } else {
            state.currentSpm
        }
        val recordedMinutes = state.minuteLevels.ifEmpty { listOf(state.currentLevel) }
        val peakLevel = recordedMinutes.maxOrNull() ?: state.currentLevel
        val landmarkId = state.landmarkId.ifBlank { PresetCatalog.DEFAULT_LANDMARK_ID }

        // 检查本次训练关联的楼栋场地并更新独立 PB（若用户选择「暂不记录位置」则不关联楼栋）
        val activeBuilding = if (state.buildingId > 0L) {
            db.buildingProfileDao().getById(state.buildingId)
        } else {
            null
        }
        var isNewPb = false
        val buildingId = activeBuilding?.id ?: 0L
        val buildingName = state.buildingName.ifBlank { activeBuilding?.name ?: "" }
        if (activeBuilding != null && state.completedFloors > 0) {
            val beatFloorsPb = state.completedFloors > activeBuilding.bestFloors
            val reachedTop = state.completedFloors >= activeBuilding.totalFloors
            val beatTopTimePb = reachedTop && (
                activeBuilding.bestFullClimbSeconds == 0 || safeDuration < activeBuilding.bestFullClimbSeconds
                )
            isNewPb = beatFloorsPb || beatTopTimePb
            db.buildingProfileDao().update(
                activeBuilding.copy(
                    bestFloors = maxOf(activeBuilding.bestFloors, state.completedFloors),
                    bestFullClimbSeconds = if (beatTopTimePb) safeDuration else activeBuilding.bestFullClimbSeconds,
                    climbCount = activeBuilding.climbCount + 1,
                ),
            )
        }

        val record = WorkoutRecordEntity(
            startedAtMillis = System.currentTimeMillis() - safeDuration * 1000L,
            modeName = state.modeName,
            landmarkId = landmarkId,
            durationSeconds = safeDuration,
            totalSteps = state.totalSteps,
            completedFloors = state.completedFloors,
            elevationMeters = state.elevationMeters,
            caloriesKcal = state.caloriesKcal.roundToInt(),
            averageSpm = avgSpm,
            peakLevel = peakLevel,
            minuteLevelsCsv = recordedMinutes.joinToString(","),
            buildingId = buildingId,
            buildingName = buildingName,
            isNewPb = isNewPb,
        )
        val recordId = db.workoutRecordDao().insert(record)

        // 累计爬升高度至地标挑战进度
        if (state.elevationMeters > 0.0) {
            val landmark = PresetCatalog.landmarkById(landmarkId)
            val existing = db.landmarkProgressDao().getById(landmarkId)
            val prevMeters = existing?.accumulatedMeters ?: 0.0
            val newMeters = prevMeters + state.elevationMeters
            val prevCompleted = existing?.completedCount ?: 0
            val addedCompletions = (newMeters / landmark.heightMeters).toInt() - (prevMeters / landmark.heightMeters).toInt()
            db.landmarkProgressDao().upsert(
                LandmarkProgressEntity(
                    landmarkId = landmarkId,
                    accumulatedMeters = newMeters,
                    completedCount = (prevCompleted + addedCompletions.coerceAtLeast(0)),
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        }
        return recordId
    }

    suspend fun getRecordById(id: Long): WorkoutRecordEntity? {
        return db.workoutRecordDao().getById(id)
    }

    suspend fun deleteRecord(id: Long) {
        db.workoutRecordDao().deleteById(id)
    }

    suspend fun saveCustomCourse(name: String, minuteLevels: List<Int>, existingId: Long = 0L): Long {
        val cleanName = name.trim().ifBlank { "自定义节奏 ${minuteLevels.size} 分钟" }
        return db.customCourseDao().upsert(
            CustomCourseEntity(
                id = existingId,
                name = cleanName,
                minuteLevelsCsv = minuteLevels.joinToString(","),
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteCustomCourse(id: Long) {
        db.customCourseDao().deleteById(id)
    }

    suspend fun selectDefaultBuilding(building: BuildingProfileEntity, preferencesStore: UserPreferencesStore) {
        db.buildingProfileDao().setDefault(building.id)
        val curPrefs = preferencesStore.preferencesFlow.first()
        preferencesStore.updateCalibration(
            stepsPerFloor = building.stepsPerFloor,
            stepHeightCm = building.stepHeightCm,
            weightKg = curPrefs.weightKg,
        )
    }

    suspend fun saveBuilding(
        name: String,
        totalFloors: Int,
        stepsPerFloor: Int,
        stepHeightCm: Int,
        latitude: Double? = null,
        longitude: Double? = null,
        wifiSsid: String? = null,
        existing: BuildingProfileEntity? = null,
        setAsDefault: Boolean = false,
        preferencesStore: UserPreferencesStore? = null,
    ): Long {
        val cleanName = name.trim().ifBlank { "未命名楼栋" }
        val entity = if (existing != null) {
            existing.copy(
                name = cleanName,
                totalFloors = totalFloors.coerceIn(3, 150),
                stepsPerFloor = stepsPerFloor.coerceIn(10, 30),
                stepHeightCm = stepHeightCm.coerceIn(12, 24),
                latitude = latitude ?: existing.latitude,
                longitude = longitude ?: existing.longitude,
                wifiSsid = wifiSsid ?: existing.wifiSsid,
            )
        } else {
            BuildingProfileEntity(
                name = cleanName,
                totalFloors = totalFloors.coerceIn(3, 150),
                stepsPerFloor = stepsPerFloor.coerceIn(10, 30),
                stepHeightCm = stepHeightCm.coerceIn(12, 24),
                isDefault = setAsDefault,
                latitude = latitude,
                longitude = longitude,
                wifiSsid = wifiSsid,
            )
        }
        val id = db.buildingProfileDao().insert(entity)
        if (setAsDefault && preferencesStore != null) {
            selectDefaultBuilding(entity.copy(id = if (existing != null) existing.id else id), preferencesStore)
        }
        return id
    }

    suspend fun deleteBuilding(id: Long) {
        if (db.buildingProfileDao().count() <= 1) return
        db.buildingProfileDao().deleteById(id)
        if (db.buildingProfileDao().getDefaultSnapshot() == null) {
            val all = db.buildingProfileDao().observeAll().first()
            all.firstOrNull()?.let { db.buildingProfileDao().setDefault(it.id) }
        }
    }

    /**
     * 双向云端同步：
     * 1. 先将本地所有运动记录、自定义课程、地标累计进度与校准设置推送至云服务器；
     * 2. 再拉取云端完整数据并按时间戳/地标ID幂等合并到本地 Room，避免重复记录。
     */
    suspend fun syncWithCloud(
        preferencesStore: UserPreferencesStore,
        authStore: AuthPreferencesStore,
        cloudClient: StepBeatCloudClient,
    ): Result<Long> {
        val auth = authStore.current()
        if (!auth.isLoggedIn) {
            return Result.failure(Exception("请先登录云账号"))
        }

        val localPayload = CloudSyncData(
            records = db.workoutRecordDao().getAllSnapshot(),
            customCourses = db.customCourseDao().getAllSnapshot(),
            landmarkProgress = db.landmarkProgressDao().getAllSnapshot(),
            preferences = preferencesStore.preferencesFlow.first(),
        )

        val pushResult = cloudClient.pushSync(auth.serverBaseUrl, auth.token, localPayload)
        if (pushResult.isFailure) return pushResult

        val pullResult = cloudClient.pullSync(auth.serverBaseUrl, auth.token)
        if (pullResult.isFailure) {
            return Result.failure(pullResult.exceptionOrNull() ?: Exception("拉取云端数据失败"))
        }

        val remote = pullResult.getOrThrow()
        mergeCloudData(remote, preferencesStore)

        val syncedAt = pushResult.getOrDefault(System.currentTimeMillis())
        authStore.updateLastSynced(syncedAt)
        return Result.success(syncedAt)
    }

    private suspend fun mergeCloudData(
        remote: CloudSyncData,
        preferencesStore: UserPreferencesStore,
    ) {
        remote.records.forEach { r ->
            val exists = db.workoutRecordDao().getByStartedAt(r.startedAtMillis)
            if (exists == null) {
                db.workoutRecordDao().insert(r.copy(id = 0L))
            }
        }
        remote.customCourses.forEach { c ->
            val exists = db.customCourseDao().getByCreatedAt(c.createdAtMillis)
            if (exists == null) {
                db.customCourseDao().upsert(c.copy(id = 0L))
            }
        }
        remote.landmarkProgress.forEach { lp ->
            val existing = db.landmarkProgressDao().getById(lp.landmarkId)
            val mergedMeters = maxOf(existing?.accumulatedMeters ?: 0.0, lp.accumulatedMeters)
            val mergedCount = maxOf(existing?.completedCount ?: 0, lp.completedCount)
            val mergedUpdated = maxOf(existing?.updatedAtMillis ?: 0L, lp.updatedAtMillis)
            db.landmarkProgressDao().upsert(
                LandmarkProgressEntity(
                    landmarkId = lp.landmarkId,
                    accumulatedMeters = mergedMeters,
                    completedCount = mergedCount,
                    updatedAtMillis = mergedUpdated,
                ),
            )
        }
        remote.preferences?.let { p ->
            preferencesStore.updateCalibration(p.stepsPerFloor, p.stepHeightCm, p.weightKg)
            preferencesStore.updateTimbre(p.soundTimbre)
            preferencesStore.updateDefaultBufferSeconds(p.defaultBufferSeconds)
        }
    }

    private fun computeWeeklyCheckIn(records: List<WorkoutRecordEntity>): WeeklyCheckInSummary {
        if (records.isEmpty()) {
            return WeeklyCheckInSummary(checkedDayIndices = emptySet(), streakDays = 0)
        }
        val zone = ZoneId.systemDefault()
        val workoutDates: Set<LocalDate> = records.map { rec ->
            Instant.ofEpochMilli(rec.startedAtMillis).atZone(zone).toLocalDate()
        }.toSet()

        val today = LocalDate.now(zone)
        val monday = today.with(DayOfWeek.MONDAY)
        val checkedIndices = mutableSetOf<Int>()
        for (i in 0..6) {
            if (monday.plusDays(i.toLong()) in workoutDates) {
                checkedIndices.add(i)
            }
        }

        // 计算截至今天（或昨天）的连续打卡天数
        var streak = 0
        var cursor = if (today in workoutDates) today else today.minusDays(1)
        while (cursor in workoutDates) {
            streak++
            cursor = cursor.minusDays(1)
        }

        return WeeklyCheckInSummary(
            checkedDayIndices = checkedIndices,
            streakDays = streak,
        )
    }
}
