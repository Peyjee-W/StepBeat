package com.stepbeat.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.stepbeat.app.data.db.entity.CustomCourseEntity
import com.stepbeat.app.data.db.entity.LandmarkProgressEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutRecordDao {
    @Insert
    suspend fun insert(record: WorkoutRecordEntity): Long

    @Query("SELECT * FROM workout_records ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<WorkoutRecordEntity>>

    @Query("SELECT * FROM workout_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorkoutRecordEntity?

    @Query("SELECT * FROM workout_records ORDER BY startedAtMillis DESC")
    suspend fun getAllSnapshot(): List<WorkoutRecordEntity>

    @Query("SELECT * FROM workout_records WHERE startedAtMillis = :startedAt LIMIT 1")
    suspend fun getByStartedAt(startedAt: Long): WorkoutRecordEntity?

    @Query("DELETE FROM workout_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CustomCourseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(course: CustomCourseEntity): Long

    @Query("SELECT * FROM custom_courses ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CustomCourseEntity>>

    @Query("SELECT * FROM custom_courses ORDER BY createdAtMillis DESC")
    suspend fun getAllSnapshot(): List<CustomCourseEntity>

    @Query("SELECT * FROM custom_courses WHERE createdAtMillis = :createdAt LIMIT 1")
    suspend fun getByCreatedAt(createdAt: Long): CustomCourseEntity?

    @Query("DELETE FROM custom_courses WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LandmarkProgressDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LandmarkProgressEntity)

    @Query("SELECT * FROM landmark_progress")
    fun observeAll(): Flow<List<LandmarkProgressEntity>>

    @Query("SELECT * FROM landmark_progress")
    suspend fun getAllSnapshot(): List<LandmarkProgressEntity>

    @Query("SELECT * FROM landmark_progress WHERE landmarkId = :landmarkId LIMIT 1")
    suspend fun getById(landmarkId: String): LandmarkProgressEntity?
}
