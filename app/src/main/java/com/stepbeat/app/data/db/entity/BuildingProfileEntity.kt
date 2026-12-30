package com.stepbeat.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "building_profiles")
data class BuildingProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String, // 用户自定义对外展示名称 (customName)
    val totalFloors: Int = 18,
    val stepsPerFloor: Int = 18,
    val stepHeightCm: Int = 16,
    val isDefault: Boolean = false,
    val bestFloors: Int = 0,
    val bestFullClimbSeconds: Int = 0,
    val climbCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val wifiSsid: String? = null,
)
