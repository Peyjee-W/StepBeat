package com.stepbeat.app

import android.app.Application
import com.stepbeat.app.core.audio.MetronomeAudioPlayer
import com.stepbeat.app.core.ble.BleHeartRateManager
import com.stepbeat.app.core.engine.WorkoutEngine
import com.stepbeat.app.core.haptics.HapticPulseEngine
import com.stepbeat.app.core.health.HealthConnectSyncManager
import com.stepbeat.app.core.location.BuildingLocationHelper
import com.stepbeat.app.core.sensors.StairSensorFusionEngine
import com.stepbeat.app.core.tts.VoiceCoachManager
import com.stepbeat.app.data.datastore.AuthPreferencesStore
import com.stepbeat.app.data.datastore.UserPreferencesStore
import com.stepbeat.app.data.db.StepBeatDatabase
import com.stepbeat.app.data.network.BuddyRoomWebSocketClient
import com.stepbeat.app.data.network.StepBeatBuddyApiClient
import com.stepbeat.app.data.network.StepBeatCloudClient
import com.stepbeat.app.data.repository.StepBeatRepository
import com.stepbeat.app.widget.WidgetUpdater

class AppContainer(application: Application) {
    val preferencesStore = UserPreferencesStore(application)
    val authStore = AuthPreferencesStore(application)
    val cloudClient = StepBeatCloudClient()
    val buddyApiClient = StepBeatBuddyApiClient()
    val locationHelper = BuildingLocationHelper(application)
    val database = StepBeatDatabase.build(application)
    val repository = StepBeatRepository(database)
    val audioPlayer = MetronomeAudioPlayer()
    val hapticPulseEngine = HapticPulseEngine(application)
    val voiceCoachManager = VoiceCoachManager(application)
    val sensorFusionEngine = StairSensorFusionEngine(application)
    val bleHeartRateManager = BleHeartRateManager(application)
    val healthConnectManager = HealthConnectSyncManager(application)
    val workoutEngine = WorkoutEngine(
        preferencesStore = preferencesStore,
        audioPlayer = audioPlayer,
        haptics = hapticPulseEngine,
        voiceCoach = voiceCoachManager,
        sensorFusion = sensorFusionEngine,
        bleHeartRate = bleHeartRateManager,
    )
    val buddyRoomClient = BuddyRoomWebSocketClient(
        okHttpClient = buddyApiClient.okHttpClient,
        onPatReceived = { fromNickname, message ->
            workoutEngine.handleBuddyPat(fromNickname, message)
        },
    )
}

class StepBeatApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WidgetUpdater.scheduleMidnightRefresh(this)
    }
}
