package com.stepbeat.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildingProfileDao {
    @Query("SELECT * FROM building_profiles ORDER BY isDefault DESC, createdAtMillis ASC")
    fun observeAll(): Flow<List<BuildingProfileEntity>>

    @Query("SELECT * FROM building_profiles WHERE isDefault = 1 LIMIT 1")
    fun observeDefault(): Flow<BuildingProfileEntity?>

    @Query("SELECT * FROM building_profiles WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultSnapshot(): BuildingProfileEntity?

    @Query("SELECT * FROM building_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BuildingProfileEntity?

    @Query("SELECT COUNT(*) FROM building_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BuildingProfileEntity): Long

    @Update
    suspend fun update(entity: BuildingProfileEntity)

    @Query("UPDATE building_profiles SET isDefault = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setDefault(id: Long)

    @Query("DELETE FROM building_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}
