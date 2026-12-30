package com.stepbeat.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object StepBeatMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS building_profiles (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    totalFloors INTEGER NOT NULL,
                    stepsPerFloor INTEGER NOT NULL,
                    stepHeightCm INTEGER NOT NULL,
                    isDefault INTEGER NOT NULL,
                    bestFloors INTEGER NOT NULL,
                    bestFullClimbSeconds INTEGER NOT NULL,
                    climbCount INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            seedDefaultBuildings(db)
            db.execSQL("ALTER TABLE workout_records ADD COLUMN buildingId INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE workout_records ADD COLUMN isNewPb INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * v2 -> v3 无损迁移：
     * 1. building_profiles 增加 latitude / longitude / wifiSsid 字段支持 150m 地理围栏与 Wi-Fi 智能选址；
     * 2. workout_records 增加 buildingName 快照字段，用于透明底战报贴纸自定义地点水印。
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE building_profiles ADD COLUMN latitude REAL")
            db.execSQL("ALTER TABLE building_profiles ADD COLUMN longitude REAL")
            db.execSQL("ALTER TABLE building_profiles ADD COLUMN wifiSsid TEXT")
            db.execSQL("ALTER TABLE workout_records ADD COLUMN buildingName TEXT NOT NULL DEFAULT ''")
        }
    }

    fun seedDefaultBuildings(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        db.execSQL(
            """
            INSERT INTO building_profiles (
                name, totalFloors, stepsPerFloor, stepHeightCm, isDefault,
                bestFloors, bestFullClimbSeconds, climbCount, createdAtMillis,
                latitude, longitude, wifiSsid
            ) VALUES ('家', 18, 18, 16, 1, 0, 0, 0, $now, NULL, NULL, NULL)
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO building_profiles (
                name, totalFloors, stepsPerFloor, stepHeightCm, isDefault,
                bestFloors, bestFullClimbSeconds, climbCount, createdAtMillis,
                latitude, longitude, wifiSsid
            ) VALUES ('公司', 24, 18, 16, 0, 0, 0, 0, ${now + 1}, NULL, NULL, NULL)
            """.trimIndent(),
        )
    }
}
