package com.stepbeat.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_records")
data class WorkoutRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAtMillis: Long,
    val modeName: String,
    val landmarkId: String,
    val durationSeconds: Int,
    val totalSteps: Int,
    val completedFloors: Int,
    val elevationMeters: Double,
    val caloriesKcal: Int,
    val averageSpm: Int,
    val peakLevel: Int,
    val minuteLevelsCsv: String,
    val buildingId: Long = 1L,
    val buildingName: String = "",
    val isNewPb: Boolean = false,
) {
    fun parsedMinuteLevels(): List<Int> {
        if (minuteLevelsCsv.isBlank()) return listOf(peakLevel.coerceAtLeast(1))
        return minuteLevelsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
    }
}

@Entity(tableName = "custom_courses")
data class CustomCourseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val minuteLevelsCsv: String,
    val createdAtMillis: Long,
) {
    fun parsedMinuteLevels(): List<Int> {
        if (minuteLevelsCsv.isBlank()) return List(10) { 6 }
        return minuteLevelsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.ifEmpty { List(10) { 6 } }
    }
}

@Entity(tableName = "landmark_progress")
data class LandmarkProgressEntity(
    @PrimaryKey
    val landmarkId: String,
    val accumulatedMeters: Double,
    val completedCount: Int,
    val updatedAtMillis: Long,
)
