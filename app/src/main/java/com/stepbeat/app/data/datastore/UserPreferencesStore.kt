package com.stepbeat.app.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stepbeat.app.core.audio.SoundTimbre
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stepBeatDataStore: DataStore<Preferences> by preferencesDataStore(name = "stepbeat_prefs")

data class UserPreferences(
    val stepsPerFloor: Int = 18,
    val stepHeightCm: Int = 16,
    val weightKg: Int = 65,
    val soundTimbre: SoundTimbre = SoundTimbre.ELECTRONIC,
    val hapticsEnabled: Boolean = true,
    val voiceCoachEnabled: Boolean = true,
    val defaultBufferSeconds: Int = 45,
    val keepScreenOn: Boolean = true,
    // 智能闭环开关
    val autoElevatorEnabled: Boolean = true,
    val kneeGuardEnabled: Boolean = true,
    val paceCalibrationEnabled: Boolean = true,
    val zone2CruiseEnabled: Boolean = false,
    val zone2MinBpm: Int = 135,
    val zone2MaxBpm: Int = 148,
    val altitudeSoundscapeEnabled: Boolean = true,
    // V3.0 新增偏好
    val hasCompletedOnboarding: Boolean = false,
    val hasCompletedWorkoutCoachMarks: Boolean = false,
    val bluetoothMediaControlEnabled: Boolean = false,
    val petType: String = "DOG", // "DOG" | "CAT"
    val equippedAccessoriesCsv: String = "",
    val healthConnectEnabled: Boolean = false,
) {
    val stepHeightMeters: Double get() = stepHeightCm / 100.0
}

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val STEPS_PER_FLOOR = intPreferencesKey("steps_per_floor")
        val STEP_HEIGHT_CM = intPreferencesKey("step_height_cm")
        val WEIGHT_KG = intPreferencesKey("weight_kg")
        val SOUND_TIMBRE = stringPreferencesKey("sound_timbre")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val VOICE_COACH_ENABLED = booleanPreferencesKey("voice_coach_enabled")
        val DEFAULT_BUFFER_SECONDS = intPreferencesKey("default_buffer_seconds")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_ELEVATOR = booleanPreferencesKey("auto_elevator_enabled")
        val KNEE_GUARD = booleanPreferencesKey("knee_guard_enabled")
        val PACE_CALIBRATION = booleanPreferencesKey("pace_calibration_enabled")
        val ZONE2_CRUISE = booleanPreferencesKey("zone2_cruise_enabled")
        val ZONE2_MIN_BPM = intPreferencesKey("zone2_min_bpm")
        val ZONE2_MAX_BPM = intPreferencesKey("zone2_max_bpm")
        val ALTITUDE_SOUNDSCAPE = booleanPreferencesKey("altitude_soundscape_enabled")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val HAS_COMPLETED_COACH_MARKS = booleanPreferencesKey("has_completed_workout_coach_marks")
        val BLUETOOTH_MEDIA_CONTROL = booleanPreferencesKey("bluetooth_media_control_enabled")
        val PET_TYPE = stringPreferencesKey("pet_type")
        val EQUIPPED_ACCESSORIES = stringPreferencesKey("equipped_accessories_csv")
        val HEALTH_CONNECT_ENABLED = booleanPreferencesKey("health_connect_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.stepBeatDataStore.data.map { prefs ->
        UserPreferences(
            stepsPerFloor = (prefs[Keys.STEPS_PER_FLOOR] ?: 18).coerceIn(10, 30),
            stepHeightCm = (prefs[Keys.STEP_HEIGHT_CM] ?: 16).coerceIn(12, 24),
            weightKg = (prefs[Keys.WEIGHT_KG] ?: 65).coerceIn(35, 150),
            soundTimbre = SoundTimbre.fromName(prefs[Keys.SOUND_TIMBRE]),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            voiceCoachEnabled = prefs[Keys.VOICE_COACH_ENABLED] ?: true,
            defaultBufferSeconds = prefs[Keys.DEFAULT_BUFFER_SECONDS] ?: 45,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            autoElevatorEnabled = prefs[Keys.AUTO_ELEVATOR] ?: true,
            kneeGuardEnabled = prefs[Keys.KNEE_GUARD] ?: true,
            paceCalibrationEnabled = prefs[Keys.PACE_CALIBRATION] ?: true,
            zone2CruiseEnabled = prefs[Keys.ZONE2_CRUISE] ?: false,
            zone2MinBpm = (prefs[Keys.ZONE2_MIN_BPM] ?: 135).coerceIn(100, 170),
            zone2MaxBpm = (prefs[Keys.ZONE2_MAX_BPM] ?: 148).coerceIn(115, 185),
            altitudeSoundscapeEnabled = prefs[Keys.ALTITUDE_SOUNDSCAPE] ?: true,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            hasCompletedWorkoutCoachMarks = prefs[Keys.HAS_COMPLETED_COACH_MARKS] ?: false,
            bluetoothMediaControlEnabled = prefs[Keys.BLUETOOTH_MEDIA_CONTROL] ?: false,
            petType = prefs[Keys.PET_TYPE] ?: "DOG",
            equippedAccessoriesCsv = prefs[Keys.EQUIPPED_ACCESSORIES] ?: "",
            healthConnectEnabled = prefs[Keys.HEALTH_CONNECT_ENABLED] ?: false,
        )
    }

    suspend fun updateCalibration(stepsPerFloor: Int, stepHeightCm: Int, weightKg: Int) {
        context.stepBeatDataStore.edit { prefs ->
            prefs[Keys.STEPS_PER_FLOOR] = stepsPerFloor.coerceIn(10, 30)
            prefs[Keys.STEP_HEIGHT_CM] = stepHeightCm.coerceIn(12, 24)
            prefs[Keys.WEIGHT_KG] = weightKg.coerceIn(35, 150)
        }
    }

    suspend fun updateTimbre(timbre: SoundTimbre) {
        context.stepBeatDataStore.edit { prefs -> prefs[Keys.SOUND_TIMBRE] = timbre.name }
    }

    suspend fun updateHaptics(enabled: Boolean) {
        context.stepBeatDataStore.edit { prefs -> prefs[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun updateVoiceCoach(enabled: Boolean) {
        context.stepBeatDataStore.edit { prefs -> prefs[Keys.VOICE_COACH_ENABLED] = enabled }
    }

    suspend fun updateDefaultBufferSeconds(seconds: Int) {
        context.stepBeatDataStore.edit { prefs -> prefs[Keys.DEFAULT_BUFFER_SECONDS] = seconds }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.stepBeatDataStore.edit { prefs -> prefs[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateSmartClosedLoop(
        autoElevator: Boolean? = null,
        kneeGuard: Boolean? = null,
        paceCalibration: Boolean? = null,
        zone2Cruise: Boolean? = null,
        zone2MinBpm: Int? = null,
        zone2MaxBpm: Int? = null,
        altitudeSoundscape: Boolean? = null,
    ) {
        context.stepBeatDataStore.edit { prefs ->
            autoElevator?.let { prefs[Keys.AUTO_ELEVATOR] = it }
            kneeGuard?.let { prefs[Keys.KNEE_GUARD] = it }
            paceCalibration?.let { prefs[Keys.PACE_CALIBRATION] = it }
            zone2Cruise?.let { prefs[Keys.ZONE2_CRUISE] = it }
            zone2MinBpm?.let { prefs[Keys.ZONE2_MIN_BPM] = it.coerceIn(100, 170) }
            zone2MaxBpm?.let { prefs[Keys.ZONE2_MAX_BPM] = it.coerceIn(115, 185) }
            altitudeSoundscape?.let { prefs[Keys.ALTITUDE_SOUNDSCAPE] = it }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.stepBeatDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setWorkoutCoachMarksCompleted(completed: Boolean) {
        context.stepBeatDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_COACH_MARKS] = completed
        }
    }

    suspend fun setBluetoothMediaControl(enabled: Boolean) {
        context.stepBeatDataStore.edit { prefs ->
            prefs[Keys.BLUETOOTH_MEDIA_CONTROL] = enabled
        }
    }

    suspend fun updatePet(petType: String? = null, equippedAccessoriesCsv: String? = null) {
        context.stepBeatDataStore.edit { prefs ->
            petType?.let { prefs[Keys.PET_TYPE] = it }
            equippedAccessoriesCsv?.let { prefs[Keys.EQUIPPED_ACCESSORIES] = it }
        }
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) {
        context.stepBeatDataStore.edit { prefs ->
            prefs[Keys.HEALTH_CONNECT_ENABLED] = enabled
        }
    }
}
