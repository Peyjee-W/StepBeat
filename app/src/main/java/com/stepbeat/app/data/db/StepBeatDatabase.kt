package com.stepbeat.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.stepbeat.app.data.db.dao.BuildingProfileDao
import com.stepbeat.app.data.db.dao.CustomCourseDao
import com.stepbeat.app.data.db.dao.LandmarkProgressDao
import com.stepbeat.app.data.db.dao.WorkoutRecordDao
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import com.stepbeat.app.data.db.entity.CustomCourseEntity
import com.stepbeat.app.data.db.entity.LandmarkProgressEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity

@Database(
    entities = [
        WorkoutRecordEntity::class,
        CustomCourseEntity::class,
        LandmarkProgressEntity::class,
        BuildingProfileEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class StepBeatDatabase : RoomDatabase() {
    abstract fun workoutRecordDao(): WorkoutRecordDao
    abstract fun customCourseDao(): CustomCourseDao
    abstract fun landmarkProgressDao(): LandmarkProgressDao
    abstract fun buildingProfileDao(): BuildingProfileDao

    companion object {
        fun build(context: Context): StepBeatDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StepBeatDatabase::class.java,
                "stepbeat_offline.db",
            )
                .addMigrations(StepBeatMigrations.MIGRATION_1_2, StepBeatMigrations.MIGRATION_2_3)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            StepBeatMigrations.seedDefaultBuildings(db)
                        }
                    },
                )
                .build()
        }
    }
}
