package com.stepbeat.app.core.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import java.time.Instant
import java.time.ZoneId

enum class HealthConnectStatus(val label: String) {
    AVAILABLE("可用"),
    NOT_INSTALLED("未安装 Health Connect"),
    NOT_SUPPORTED("当前设备暂不支持"),
}

/**
 * Android Health Connect 跨平台健康数据同步器：
 * - 自动检测安装状态与兼容降级（API 26+ 安全无崩溃）
 * - 写入爬楼运动会话、步数、累计海拔爬升、消耗热量 4 类标准记录
 */
class HealthConnectSyncManager(context: Context) {

    private val appContext = context.applicationContext

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(ElevationGainedRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
    )

    fun checkStatus(): HealthConnectStatus {
        return try {
            when (HealthConnectClient.getSdkStatus(appContext)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.NOT_INSTALLED
                else -> HealthConnectStatus.NOT_SUPPORTED
            }
        } catch (_: Throwable) {
            HealthConnectStatus.NOT_SUPPORTED
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        if (checkStatus() != HealthConnectStatus.AVAILABLE) return false
        return try {
            val client = HealthConnectClient.getOrCreate(appContext)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(requiredPermissions)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun writeWorkoutRecord(record: WorkoutRecordEntity): Result<Unit> {
        if (checkStatus() != HealthConnectStatus.AVAILABLE) {
            return Result.failure(Exception("设备未安装或不支持 Health Connect"))
        }
        return try {
            val client = HealthConnectClient.getOrCreate(appContext)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(requiredPermissions)) {
                return Result.failure(Exception("尚未授予 Health Connect 写入权限"))
            }

            val startInstant = Instant.ofEpochMilli(record.startedAtMillis)
            val endInstant = startInstant.plusSeconds(record.durationSeconds.coerceAtLeast(1).toLong())
            val offset = ZoneId.systemDefault().rules.getOffset(startInstant)

            val recordsToInsert = buildList {
                add(
                    ExerciseSessionRecord(
                        startTime = startInstant,
                        startZoneOffset = offset,
                        endTime = endInstant,
                        endZoneOffset = offset,
                        exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
                        title = "阶拍 · ${record.modeName} (${record.completedFloors}层)",
                    ),
                )
                if (record.totalSteps > 0) {
                    add(
                        StepsRecord(
                            startTime = startInstant,
                            startZoneOffset = offset,
                            endTime = endInstant,
                            endZoneOffset = offset,
                            count = record.totalSteps.toLong(),
                        ),
                    )
                }
                if (record.elevationMeters > 0.0) {
                    add(
                        ElevationGainedRecord(
                            startTime = startInstant,
                            startZoneOffset = offset,
                            endTime = endInstant,
                            endZoneOffset = offset,
                            elevation = Length.meters(record.elevationMeters),
                        ),
                    )
                }
                if (record.caloriesKcal > 0) {
                    add(
                        TotalCaloriesBurnedRecord(
                            startTime = startInstant,
                            startZoneOffset = offset,
                            endTime = endInstant,
                            endZoneOffset = offset,
                            energy = Energy.kilocalories(record.caloriesKcal.toDouble()),
                        ),
                    )
                }
            }

            client.insertRecords(recordsToInsert)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(Exception(e.localizedMessage ?: "写入 Health Connect 失败"))
        }
    }
}
