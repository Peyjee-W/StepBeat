package com.stepbeat.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stepbeat.app.core.health.HealthConnectStatus
import com.stepbeat.app.core.location.CurrentPlaceSnapshot
import com.stepbeat.app.core.service.WorkoutForegroundService
import com.stepbeat.app.core.update.AppUpdateChecker
import com.stepbeat.app.core.update.AppUpdateInfo
import com.stepbeat.app.data.datastore.AuthState
import com.stepbeat.app.data.datastore.UserPreferences
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import com.stepbeat.app.data.network.BuddyRankItem
import com.stepbeat.app.data.network.EverestTeamInfo
import com.stepbeat.app.data.network.GhostShareReq
import com.stepbeat.app.data.network.WeekendClimbStatusResp
import com.stepbeat.app.data.repository.PresetCatalog
import com.stepbeat.app.data.repository.WeeklyCheckInSummary
import com.stepbeat.app.domain.model.AchievementBadge
import com.stepbeat.app.domain.model.PacingMode
import com.stepbeat.app.domain.model.PetAccessory
import com.stepbeat.app.domain.model.PetCompanionState
import com.stepbeat.app.domain.model.WorkoutPhase
import com.stepbeat.app.ui.components.AppUpdateDialog
import com.stepbeat.app.ui.components.BottomNavTab
import com.stepbeat.app.ui.components.StepBeatBottomBar
import com.stepbeat.app.ui.screens.auth.AuthScreen
import com.stepbeat.app.ui.screens.buddies.BuddyHubScreen
import com.stepbeat.app.ui.screens.buildings.BuildingArchiveScreen
import com.stepbeat.app.ui.screens.buildings.BuildingPickerSheet
import com.stepbeat.app.ui.screens.buildings.PreWorkoutLocationSheet
import com.stepbeat.app.ui.screens.courses.CoursesScreen
import com.stepbeat.app.ui.screens.courses.CustomCourseEditorScreen
import com.stepbeat.app.ui.screens.history.HistoryScreen
import com.stepbeat.app.ui.screens.home.HomeScreen
import com.stepbeat.app.ui.screens.onboarding.OnboardingScreen
import com.stepbeat.app.ui.screens.pet.PetTerrariumScreen
import com.stepbeat.app.ui.screens.report.ReportScreen
import com.stepbeat.app.ui.screens.settings.SettingsScreen
import com.stepbeat.app.ui.screens.stretch.PostWorkoutStretchScreen
import com.stepbeat.app.ui.screens.workout.WorkoutScreen
import com.stepbeat.app.ui.theme.StepBeatPalette
import com.stepbeat.app.ui.theme.StepBeatTheme
import com.stepbeat.app.widget.WidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var openWorkoutSignal by mutableStateOf(false)
    private var quickStartSignal by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_OPEN_WORKOUT, false) == true) {
            openWorkoutSignal = true
        }
        if (intent?.getBooleanExtra(EXTRA_QUICK_START, false) == true) {
            quickStartSignal = true
        }
        val container = (application as StepBeatApplication).container

        setContent {
            StepBeatTheme {
                StepBeatAppRoot(
                    container = container,
                    openWorkoutSignal = openWorkoutSignal,
                    quickStartSignal = quickStartSignal,
                    onConsumedOpenWorkout = { openWorkoutSignal = false },
                    onConsumedQuickStart = { quickStartSignal = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_WORKOUT, false)) {
            openWorkoutSignal = true
        }
        if (intent.getBooleanExtra(EXTRA_QUICK_START, false)) {
            quickStartSignal = true
        }
    }

    companion object {
        const val EXTRA_OPEN_WORKOUT = "extra_open_workout"
        const val EXTRA_QUICK_START = "extra_quick_start"
    }
}

private const val ROUTE_WORKOUT = "workout"
private const val ROUTE_CUSTOM_EDITOR = "custom_editor"
private const val ROUTE_REPORT = "report/{recordId}?justFinished={justFinished}"
private const val ROUTE_AUTH = "auth"
private const val ROUTE_STRETCH = "stretch"
private const val ROUTE_BUILDINGS = "buildings"
private const val ROUTE_PET = "pet"
private const val ROUTE_BUDDIES = "buddies"

private data class PendingWorkoutLaunch(
    val initialLevel: Int = 8,
    val modeName: String = "自由模式",
    val landmarkId: String = PresetCatalog.DEFAULT_LANDMARK_ID,
    val plannedMinuteLevels: List<Int>? = null,
    val isZombieMode: Boolean = false,
    val ghostAvgSpm: Int? = null,
    val ghostLabel: String? = null,
)

@Composable
private fun StepBeatAppRoot(
    container: AppContainer,
    openWorkoutSignal: Boolean,
    quickStartSignal: Boolean,
    onConsumedOpenWorkout: () -> Unit,
    onConsumedQuickStart: () -> Unit,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val sessionState by container.workoutEngine.state.collectAsStateWithLifecycle()
    val loadedPrefs by container.preferencesStore.preferencesFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val userPrefs = loadedPrefs ?: UserPreferences()
    val authState by container.authStore.authStateFlow
        .collectAsStateWithLifecycle(initialValue = AuthState())
    val bleState by container.bleHeartRateManager.state.collectAsStateWithLifecycle()
    val sensorSnapshot by container.sensorFusionEngine.snapshot.collectAsStateWithLifecycle()
    val coClimbRoom by container.buddyRoomClient.roomState.collectAsStateWithLifecycle()
    val allRecords by container.repository.allRecordsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val customCourses by container.repository.customCoursesFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val buildings by container.repository.buildingsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val defaultBuilding by container.repository.defaultBuildingFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val landmarkProgressMap by container.repository.landmarkProgressMapFlow
        .collectAsStateWithLifecycle(initialValue = emptyMap())
    val weeklySummary by container.repository.weeklyCheckInFlow
        .collectAsStateWithLifecycle(initialValue = WeeklyCheckInSummary(emptySet(), 0))

    var isSyncing by remember { mutableStateOf(false) }
    var isAuthLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var everestTeam by remember { mutableStateOf(EverestTeamInfo()) }
    var showBuildingPicker by remember { mutableStateOf(false) }
    var replayingOnboarding by remember { mutableStateOf(false) }

    // 智能选址确认流状态
    var pendingLaunch by remember { mutableStateOf<PendingWorkoutLaunch?>(null) }
    var locatingPreWorkout by remember { mutableStateOf(false) }
    var preWorkoutPlace by remember { mutableStateOf(CurrentPlaceSnapshot()) }
    var preWorkoutMatched by remember { mutableStateOf<BuildingProfileEntity?>(null) }
    var pendingPlaceCallback by remember { mutableStateOf<((CurrentPlaceSnapshot) -> Unit)?>(null) }

    // 搭子周榜与催练状态
    var buddyRanking by remember { mutableStateOf<List<BuddyRankItem>>(emptyList()) }
    var latestBuddyNudge by remember { mutableStateOf<String?>(null) }

    // 全服「周末合力登顶」限时共爬活动状态 + 宇航员头盔本地持久化解锁标志
    val eventPrefs = remember { context.getSharedPreferences("stepbeat_events", android.content.Context.MODE_PRIVATE) }
    var helmetUnlockedLocal by remember { mutableStateOf(eventPrefs.getBoolean("astronaut_helmet_unlocked", false)) }
    var weekendEvent by remember { mutableStateOf<WeekendClimbStatusResp?>(null) }
    var selectedPacingMode by remember {
        mutableStateOf(
            if (eventPrefs.getString("pacing_mode", "METRONOME") == "STEP_DRIVEN") PacingMode.STEP_DRIVEN else PacingMode.METRONOME,
        )
    }

    // 应用版本更新提示状态 + 铃铛未读红点持久化（点击后切页/重启不再重复亮起，直到新版本到来）
    val currentAppVersion = remember { AppUpdateChecker.getCurrentVersionName(context) }
    val currentVersionChangelog = remember {
        "• 修复运动页传感提示导致的界面上下抖动：将下楼护膝、走平地/拐弯过滤、丧尸追逐等动态提醒升级为顶部悬浮浮层（脱离布局流），提示弹出与消失时页面零位移；\n• 将运动页心率/耳机盲操/实测步频胶囊行改为常驻单行横向滚动，杜绝步频归零或恢复时整页跳动；\n• 修复桌面应用图标在圆形/圆角矩形遮罩下被裁剪的问题：将全套自适应图标与传统图标严格居中并缩放至 Android 安全区内，完整无切边。"
    }
    var pendingUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var hasAutoCheckedUpdate by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var lastReadInstalledVer by remember { mutableStateOf(eventPrefs.getString("last_read_installed_ver", "") ?: "") }
    var lastReadRemoteVer by remember { mutableStateOf(eventPrefs.getString("last_read_remote_ver", "") ?: "") }
    val hasUnreadBellNotice = (lastReadInstalledVer != currentAppVersion) ||
        (pendingUpdateInfo != null && lastReadRemoteVer != pendingUpdateInfo?.latestVersion)

    fun openUpdateDownload(target: AppUpdateInfo) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.downloadUrl)))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.releasePageUrl)))
            }
        }
    }

    LaunchedEffect(authState.serverBaseUrl, authState.token) {
        container.buddyApiClient.getWeekendClimb(authState.serverBaseUrl, authState.token)
            .onSuccess { ev ->
                weekendEvent = ev
                if (ev.helmetUnlocked && !helmetUnlockedLocal) {
                    helmetUnlockedLocal = true
                    eventPrefs.edit().putBoolean("astronaut_helmet_unlocked", true).apply()
                }
            }
    }

    LaunchedEffect(authState.serverBaseUrl) {
        if (!hasAutoCheckedUpdate) {
            hasAutoCheckedUpdate = true
            delay(1500)
            val found = AppUpdateChecker.checkForUpdate(context, authState.serverBaseUrl)
            if (found != null) {
                pendingUpdateInfo = found
                showUpdateDialog = true
            }
        }
    }

    val petState = remember(userPrefs.petType, userPrefs.equippedAccessoriesCsv, allRecords, helmetUnlockedLocal) {
        PetCompanionState.compute(
            speciesCode = userPrefs.petType,
            equippedCsv = userPrefs.equippedAccessoriesCsv,
            records = allRecords,
            astronautHelmetUnlocked = helmetUnlockedLocal,
        )
    }
    val allUnlockedBadges = remember(allRecords, weeklySummary.streakDays) {
        AchievementBadge.evaluateAllUnlocked(allRecords, weeklySummary.streakDays)
    }
    val healthConnectStatus = remember { container.healthConnectManager.checkStatus() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {},
    )

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            val granted = results.values.any { it }
            val cb = pendingPlaceCallback
            pendingPlaceCallback = null
            if (granted && cb != null) {
                scope.launch { cb(container.locationHelper.fetchCurrentPlace(includeGeocode = true)) }
            } else if (cb != null) {
                cb(CurrentPlaceSnapshot())
                Toast.makeText(context, "未授予定位权限，可手动输入名称", Toast.LENGTH_SHORT).show()
            }
        },
    )

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            if (results.values.all { it }) {
                container.bleHeartRateManager.startScan()
            } else {
                Toast.makeText(context, "需要蓝牙权限才能扫描心率设备", Toast.LENGTH_SHORT).show()
            }
        },
    )

    val healthConnectPermLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
        onResult = { granted ->
            val ok = granted.containsAll(container.healthConnectManager.requiredPermissions)
            scope.launch { container.preferencesStore.setHealthConnectEnabled(ok) }
            Toast.makeText(
                context,
                if (ok) "Health Connect 授权成功，完赛将自动同步" else "未获得 Health Connect 写入权限",
                Toast.LENGTH_SHORT,
            ).show()
        },
    )

    fun refreshBuddyRankAndTeam() {
        if (!authState.isLoggedIn) {
            everestTeam = EverestTeamInfo(joined = false)
            buddyRanking = emptyList()
            return
        }
        scope.launch {
            container.cloudClient.getMyTeam(authState.serverBaseUrl, authState.token)
                .onSuccess { everestTeam = it }
            container.buddyApiClient.getWeeklyRank(authState.serverBaseUrl, authState.token)
                .onSuccess { resp ->
                    buddyRanking = resp.ranking
                    if (resp.myBuddyCode.isNotBlank()) {
                        container.authStore.updateBuddyCode(resp.myBuddyCode)
                    }
                    resp.nudges.firstOrNull()?.let { n ->
                        latestBuddyNudge = "🔔 ${n.fromNickname} 催你爬楼：${n.message}"
                    }
                }
        }
    }

    LaunchedEffect(authState.isLoggedIn, authState.token) {
        refreshBuddyRankAndTeam()
    }

    // 共爬房间在线状态下，每 5 秒上报一次当前层数与 SPM（断网静默容错）
    LaunchedEffect(coClimbRoom.isInRoom, sessionState.phase) {
        if (!coClimbRoom.isInRoom || sessionState.phase != WorkoutPhase.RUNNING) return@LaunchedEffect
        while (true) {
            val s = container.workoutEngine.state.value
            container.buddyRoomClient.sendProgress(s.completedFloors, s.currentSpm)
            delay(5_000L)
        }
    }

    if (loadedPrefs != null && (!loadedPrefs!!.hasCompletedOnboarding || replayingOnboarding) && !quickStartSignal) {
        OnboardingScreen(
            initialStepsPerFloor = userPrefs.stepsPerFloor,
            initialWeightKg = userPrefs.weightKg,
            initialPetType = userPrefs.petType,
            onPreviewOneBeat = {
                container.workoutEngine.previewTimbre(userPrefs.soundTimbre, isFloorAccent = false)
            },
            onComplete = { steps, weight, pet ->
                scope.launch {
                    container.preferencesStore.updateCalibration(steps, userPrefs.stepHeightCm, weight)
                    container.preferencesStore.updatePet(petType = pet)
                    container.preferencesStore.setOnboardingCompleted(true)
                    replayingOnboarding = false
                }
            },
            onSkip = {
                scope.launch {
                    container.preferencesStore.setOnboardingCompleted(true)
                    replayingOnboarding = false
                }
            },
        )
        return
    }

    fun triggerCloudSync(showToast: Boolean) {
        if (isSyncing) return
        scope.launch {
            isSyncing = true
            val res = container.repository.syncWithCloud(
                preferencesStore = container.preferencesStore,
                authStore = container.authStore,
                cloudClient = container.cloudClient,
            )
            isSyncing = false
            refreshBuddyRankAndTeam()
            if (showToast) {
                val msg = if (res.isSuccess) "云端双向同步完成" else (res.exceptionOrNull()?.message ?: "同步失败")
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startWorkoutImmediately(
        spec: PendingWorkoutLaunch,
        building: BuildingProfileEntity?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        scope.launch {
            if (building != null) {
                container.repository.selectDefaultBuilding(building, container.preferencesStore)
            }
            if (!container.workoutEngine.state.value.isActiveSession) {
                container.workoutEngine.startWorkoutSession(
                    initialLevel = spec.initialLevel,
                    modeName = spec.modeName,
                    landmarkId = spec.landmarkId,
                    buildingId = building?.id ?: 0L,
                    buildingName = building?.name ?: "",
                    plannedMinuteLevels = spec.plannedMinuteLevels,
                    isZombieMode = spec.isZombieMode,
                    ghostAvgSpm = spec.ghostAvgSpm,
                    ghostLabel = spec.ghostLabel,
                    pacingMode = selectedPacingMode,
                )
            }
            try {
                WorkoutForegroundService.startWorkout(
                    context = context,
                    initialLevel = spec.initialLevel,
                    modeName = spec.modeName,
                    landmarkId = spec.landmarkId,
                    plannedMinuteLevels = spec.plannedMinuteLevels,
                )
            } catch (_: Exception) {
            }
            navController.navigate(ROUTE_WORKOUT) {
                launchSingleTop = true
            }
        }
    }

    /** 运动前智能选址提醒：轻量定位/Wi-Fi 150m 匹配 -> 弹出底部确认抽屉 */
    fun requestStartWorkoutWithLocationCheck(spec: PendingWorkoutLaunch) {
        if (sessionState.isActiveSession) {
            navController.navigate(ROUTE_WORKOUT) { launchSingleTop = true }
            return
        }
        pendingLaunch = spec
        locatingPreWorkout = true
        preWorkoutPlace = CurrentPlaceSnapshot()
        preWorkoutMatched = null
        scope.launch {
            val place = container.locationHelper.fetchCurrentPlace(includeGeocode = true)
            preWorkoutPlace = place
            preWorkoutMatched = container.locationHelper.matchBuilding(buildings, place)
            locatingPreWorkout = false
        }
    }

    fun persistAndOpenReport() {
        val snapshot = container.workoutEngine.state.value
        WorkoutForegroundService.stopWorkout(context)
        container.buddyRoomClient.leaveRoom()
        scope.launch {
            val recordId = container.repository.saveCompletedWorkout(snapshot)
            container.workoutEngine.resetToIdle()
            if (userPrefs.healthConnectEnabled) {
                container.repository.getRecordById(recordId)?.let { saved ->
                    container.healthConnectManager.writeWorkoutRecord(saved)
                }
            }
            WidgetUpdater.refreshAll(context)
            // 自动将本次爬升汇入全服「周末合力登顶」活动进度
            if (snapshot.elevationMeters > 0.0 || snapshot.completedFloors > 0) {
                container.buddyApiClient.contributeWeekendClimb(
                    baseUrl = authState.serverBaseUrl,
                    token = authState.token,
                    meters = snapshot.elevationMeters,
                    floors = snapshot.completedFloors,
                ).onSuccess { ev ->
                    weekendEvent = ev
                    if (ev.helmetUnlocked && !helmetUnlockedLocal) {
                        helmetUnlockedLocal = true
                        eventPrefs.edit().putBoolean("astronaut_helmet_unlocked", true).apply()
                        Toast.makeText(context, "🪐 恭喜解锁限定小宠装扮「宇航员头盔」！", Toast.LENGTH_LONG).show()
                    }
                }
            }
            if (authState.isLoggedIn) {
                triggerCloudSync(showToast = false)
            }
            navController.navigate("report/$recordId?justFinished=true") {
                popUpTo(ROUTE_WORKOUT) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(quickStartSignal, loadedPrefs) {
        if (quickStartSignal && loadedPrefs != null) {
            onConsumedQuickStart()
            if (!loadedPrefs!!.hasCompletedOnboarding) {
                container.preferencesStore.setOnboardingCompleted(true)
            }
            startWorkoutImmediately(PendingWorkoutLaunch(), defaultBuilding)
        }
    }

    LaunchedEffect(sessionState.phase) {
        if (sessionState.phase == WorkoutPhase.FINISHED && sessionState.elapsedSeconds > 0) {
            persistAndOpenReport()
        }
    }

    LaunchedEffect(openWorkoutSignal) {
        if (openWorkoutSignal) {
            onConsumedOpenWorkout()
            navController.navigate(ROUTE_WORKOUT) { launchSingleTop = true }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BottomNavTab.HOME.route
    val currentTab = remember(currentRoute) {
        BottomNavTab.entries.firstOrNull { it.route == currentRoute }
    }

    Scaffold(
        containerColor = StepBeatPalette.CanvasBackground,
        bottomBar = {
            if (currentTab != null) {
                StepBeatBottomBar(
                    currentTab = currentTab,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(BottomNavTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding: PaddingValues ->
        NavHost(
            navController = navController,
            startDestination = BottomNavTab.HOME.route,
            enterTransition = {
                fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            },
            exitTransition = {
                fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.98f, animationSpec = tween(200, easing = FastOutSlowInEasing))
            },
            popEnterTransition = {
                fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.97f, animationSpec = tween(240, easing = FastOutSlowInEasing))
            },
            popExitTransition = {
                fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = 0.96f, animationSpec = tween(200, easing = FastOutSlowInEasing))
            },
        ) {
            composable(BottomNavTab.HOME.route) {
                HomeScreen(
                    sessionState = sessionState,
                    weeklySummary = weeklySummary,
                    userNickname = if (authState.isLoggedIn) authState.nickname else null,
                    activeBuildingName = defaultBuilding?.name ?: "家",
                    activeBuildingSteps = defaultBuilding?.stepsPerFloor ?: userPrefs.stepsPerFloor,
                    petState = petState,
                    latestBuddyNudge = latestBuddyNudge,
                    weekendEvent = weekendEvent,
                    selectedPacingMode = selectedPacingMode,
                    onSelectPacingMode = { mode ->
                        selectedPacingMode = mode
                        eventPrefs.edit().putString("pacing_mode", mode.name).apply()
                    },
                    pendingUpdateInfo = pendingUpdateInfo,
                    hasUnreadNotice = hasUnreadBellNotice,
                    currentAppVersion = currentAppVersion,
                    currentVersionChangelog = currentVersionChangelog,
                    onMarkNoticeRead = {
                        lastReadInstalledVer = currentAppVersion
                        val remoteVer = pendingUpdateInfo?.latestVersion ?: lastReadRemoteVer
                        lastReadRemoteVer = remoteVer
                        eventPrefs.edit()
                            .putString("last_read_installed_ver", currentAppVersion)
                            .putString("last_read_remote_ver", remoteVer)
                            .apply()
                    },
                    onDownloadAppUpdate = { openUpdateDownload(it) },
                    onOpenPetTerrarium = { navController.navigate(ROUTE_PET) },
                    onOpenBuddyHub = {
                        refreshBuddyRankAndTeam()
                        navController.navigate(ROUTE_BUDDIES)
                    },
                    onOpenBuildingPicker = { showBuildingPicker = true },
                    onOpenAccount = {
                        if (authState.isLoggedIn) {
                            navController.navigate(BottomNavTab.SETTINGS.route) {
                                popUpTo(BottomNavTab.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        } else {
                            authError = null
                            navController.navigate(ROUTE_AUTH)
                        }
                    },
                    onStartFreeWorkout = { level, mode ->
                        requestStartWorkoutWithLocationCheck(PendingWorkoutLaunch(initialLevel = level, modeName = mode))
                    },
                    onStartPlannedCourse = { modeName, plan, isZombie ->
                        requestStartWorkoutWithLocationCheck(
                            PendingWorkoutLaunch(
                                initialLevel = plan.firstOrNull() ?: 6,
                                modeName = modeName,
                                plannedMinuteLevels = plan,
                                isZombieMode = isZombie,
                            ),
                        )
                    },
                    onStartLandmarkChallenge = { landmark ->
                        requestStartWorkoutWithLocationCheck(
                            PendingWorkoutLaunch(
                                initialLevel = landmark.defaultLevel,
                                modeName = "${landmark.name}挑战",
                                landmarkId = landmark.id,
                            ),
                        )
                    },
                    onResumeActiveWorkout = {
                        navController.navigate(ROUTE_WORKOUT) { launchSingleTop = true }
                    },
                    contentPadding = innerPadding,
                )
            }

            composable(BottomNavTab.COURSES.route) {
                val bestGhost = remember(allRecords) { allRecords.maxByOrNull { it.completedFloors } }
                CoursesScreen(
                    customCourses = customCourses,
                    landmarkProgressMap = landmarkProgressMap,
                    bestGhostRecord = bestGhost,
                    everestTeam = everestTeam,
                    isLoggedIn = authState.isLoggedIn,
                    onStartPlannedCourse = { modeName, levels, isZombie ->
                        requestStartWorkoutWithLocationCheck(
                            PendingWorkoutLaunch(
                                initialLevel = levels.firstOrNull() ?: 6,
                                modeName = modeName,
                                plannedMinuteLevels = levels,
                                isZombieMode = isZombie,
                            ),
                        )
                    },
                    onStartGhostRace = { rec ->
                        requestStartWorkoutWithLocationCheck(
                            PendingWorkoutLaunch(
                                initialLevel = 8,
                                modeName = "👻 影子竞速",
                                ghostAvgSpm = rec.averageSpm,
                                ghostLabel = "${rec.completedFloors}层纪录",
                            ),
                        )
                    },
                    onStartLandmarkChallenge = { landmark ->
                        requestStartWorkoutWithLocationCheck(
                            PendingWorkoutLaunch(
                                initialLevel = landmark.defaultLevel,
                                modeName = "${landmark.name}挑战",
                                landmarkId = landmark.id,
                            ),
                        )
                    },
                    onCreateEverestTeam = { name ->
                        scope.launch {
                            container.cloudClient.createTeam(authState.serverBaseUrl, authState.token, name)
                                .onSuccess {
                                    everestTeam = it
                                    Toast.makeText(context, "珠峰小队创建成功，邀请码：${it.inviteCode}", Toast.LENGTH_LONG).show()
                                }
                                .onFailure { Toast.makeText(context, it.message ?: "创建失败", Toast.LENGTH_SHORT).show() }
                        }
                    },
                    onJoinEverestTeam = { code ->
                        scope.launch {
                            container.cloudClient.joinTeam(authState.serverBaseUrl, authState.token, code)
                                .onSuccess {
                                    everestTeam = it
                                    Toast.makeText(context, "已加入小队「${it.name}」", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { Toast.makeText(context, it.message ?: "加入失败", Toast.LENGTH_SHORT).show() }
                        }
                    },
                    onOpenAuthForTeam = {
                        authError = null
                        navController.navigate(ROUTE_AUTH)
                    },
                    onOpenCustomEditor = { navController.navigate(ROUTE_CUSTOM_EDITOR) },
                    onDeleteCustomCourse = { id -> scope.launch { container.repository.deleteCustomCourse(id) } },
                    contentPadding = innerPadding,
                )
            }

            composable(BottomNavTab.HISTORY.route) {
                HistoryScreen(
                    records = allRecords,
                    weeklySummary = weeklySummary,
                    onOpenReport = { recordId -> navController.navigate("report/$recordId?justFinished=false") },
                    onStartFreeWorkout = { requestStartWorkoutWithLocationCheck(PendingWorkoutLaunch()) },
                    contentPadding = innerPadding,
                )
            }

            composable(BottomNavTab.SETTINGS.route) {
                SettingsScreen(
                    prefs = userPrefs,
                    authState = authState,
                    bleState = bleState,
                    sensorSnapshot = sensorSnapshot,
                    activeBuildingName = defaultBuilding?.name ?: "家",
                    buildingCount = buildings.size,
                    healthConnectStatus = healthConnectStatus,
                    isSyncing = isSyncing,
                    onOpenAuth = {
                        authError = null
                        navController.navigate(ROUTE_AUTH)
                    },
                    onOpenBuildingArchive = { navController.navigate(ROUTE_BUILDINGS) },
                    onReplayOnboarding = {
                        scope.launch {
                            container.preferencesStore.setWorkoutCoachMarksCompleted(false)
                            replayingOnboarding = true
                        }
                    },
                    onToggleBluetoothBlindControl = { enabled ->
                        scope.launch { container.preferencesStore.setBluetoothMediaControl(enabled) }
                    },
                    onToggleHealthConnect = { enabled ->
                        if (!enabled) {
                            scope.launch { container.preferencesStore.setHealthConnectEnabled(false) }
                        } else if (healthConnectStatus != HealthConnectStatus.AVAILABLE) {
                            Toast.makeText(context, "当前设备未安装或暂不支持 Health Connect", Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                if (container.healthConnectManager.hasAllPermissions()) {
                                    container.preferencesStore.setHealthConnectEnabled(true)
                                    Toast.makeText(context, "已开启 Health Connect 自动同步", Toast.LENGTH_SHORT).show()
                                } else {
                                    healthConnectPermLauncher.launch(container.healthConnectManager.requiredPermissions)
                                }
                            }
                        }
                    },
                    onUpdateServerBaseUrl = { newUrl ->
                        scope.launch {
                            container.authStore.updateServerBaseUrl(newUrl)
                            Toast.makeText(context, "已保存服务器地址", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSyncNow = { triggerCloudSync(showToast = true) },
                    onLogout = {
                        scope.launch {
                            container.authStore.clearSession()
                            everestTeam = EverestTeamInfo(joined = false)
                            buddyRanking = emptyList()
                            Toast.makeText(context, "已退出云账号（本地记录已保留）", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onStartSensorPreview = { container.sensorFusionEngine.start() },
                    onStopSensorPreview = { container.sensorFusionEngine.stop() },
                    onTestKneeGuard = {
                        container.workoutEngine.testKneeGuardAlert()
                        Toast.makeText(context, "已触发下楼护膝警报语音与震动测试", Toast.LENGTH_SHORT).show()
                    },
                    onTestAltitudeWind = {
                        container.workoutEngine.testAltitudeWind()
                        Toast.makeText(context, "正在播放高空海拔风声", Toast.LENGTH_SHORT).show()
                    },
                    onTestZombieAlarm = {
                        container.workoutEngine.testZombieAlarm()
                        Toast.makeText(context, "已触发丧尸追逐警报音效与语音", Toast.LENGTH_SHORT).show()
                    },
                    onStartBleScan = {
                        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                        if (perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) {
                            container.bleHeartRateManager.startScan()
                        } else {
                            blePermissionLauncher.launch(perms)
                        }
                    },
                    onConnectBle = { addr -> container.bleHeartRateManager.connect(addr) },
                    onDisconnectBle = { container.bleHeartRateManager.disconnect() },
                    onToggleSimHr = { enabled -> container.bleHeartRateManager.setSimulatedMode(enabled) },
                    onUpdateSmartClosedLoop = { autoEl, knee, pace, z2, z2Min, z2Max, wind ->
                        scope.launch {
                            container.preferencesStore.updateSmartClosedLoop(
                                autoElevator = autoEl,
                                kneeGuard = knee,
                                paceCalibration = pace,
                                zone2Cruise = z2,
                                zone2MinBpm = z2Min,
                                zone2MaxBpm = z2Max,
                                altitudeSoundscape = wind,
                            )
                        }
                    },
                    onUpdateCalibration = { steps, height, weight ->
                        scope.launch { container.preferencesStore.updateCalibration(steps, height, weight) }
                    },
                    onSelectTimbre = { timbre -> scope.launch { container.preferencesStore.updateTimbre(timbre) } },
                    onPreviewTimbre = { timbre, isAccent -> container.workoutEngine.previewTimbre(timbre, isAccent) },
                    onToggleHaptics = { enabled -> scope.launch { container.preferencesStore.updateHaptics(enabled) } },
                    onToggleVoiceCoach = { enabled -> scope.launch { container.preferencesStore.updateVoiceCoach(enabled) } },
                    onToggleKeepScreenOn = { enabled -> scope.launch { container.preferencesStore.updateKeepScreenOn(enabled) } },
                    onSelectBufferSeconds = { seconds -> scope.launch { container.preferencesStore.updateDefaultBufferSeconds(seconds) } },
                    appVersionName = currentAppVersion,
                    onCheckAppUpdate = {
                        scope.launch {
                            Toast.makeText(context, "正在检查新版本…", Toast.LENGTH_SHORT).show()
                            val found = AppUpdateChecker.checkForUpdate(context, authState.serverBaseUrl)
                            if (found != null) {
                                pendingUpdateInfo = found
                                showUpdateDialog = true
                            } else {
                                Toast.makeText(context, "当前已是最新版本 v$currentAppVersion", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    contentPadding = innerPadding,
                )
            }

            composable(ROUTE_AUTH) {
                AuthScreen(
                    initialServerUrl = authState.serverBaseUrl,
                    isLoading = isAuthLoading,
                    errorMessage = authError,
                    onLogin = { serverUrl, username, password ->
                        scope.launch {
                            isAuthLoading = true
                            authError = null
                            val res = container.cloudClient.login(serverUrl, username, password)
                            if (res.isSuccess) {
                                val data = res.getOrThrow()
                                container.authStore.saveSession(
                                    token = data.token,
                                    userId = data.userId,
                                    username = data.username,
                                    nickname = data.nickname,
                                    serverBaseUrl = serverUrl,
                                    buddyCode = data.buddyCode,
                                )
                                container.repository.syncWithCloud(container.preferencesStore, container.authStore, container.cloudClient)
                                isAuthLoading = false
                                Toast.makeText(context, "登录成功，数据已同步", Toast.LENGTH_SHORT).show()
                                navController.popBackStack()
                            } else {
                                isAuthLoading = false
                                authError = res.exceptionOrNull()?.message ?: "登录失败"
                            }
                        }
                    },
                    onRegister = { serverUrl, username, password, nickname ->
                        scope.launch {
                            isAuthLoading = true
                            authError = null
                            val res = container.cloudClient.register(serverUrl, username, password, nickname)
                            if (res.isSuccess) {
                                val data = res.getOrThrow()
                                container.authStore.saveSession(
                                    token = data.token,
                                    userId = data.userId,
                                    username = data.username,
                                    nickname = data.nickname,
                                    serverBaseUrl = serverUrl,
                                    buddyCode = data.buddyCode,
                                )
                                container.repository.syncWithCloud(container.preferencesStore, container.authStore, container.cloudClient)
                                isAuthLoading = false
                                Toast.makeText(context, "注册成功，专属搭子码：${data.buddyCode}", Toast.LENGTH_LONG).show()
                                navController.popBackStack()
                            } else {
                                isAuthLoading = false
                                authError = res.exceptionOrNull()?.message ?: "注册失败"
                            }
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(ROUTE_BUDDIES) {
                BuddyHubScreen(
                    isLoggedIn = authState.isLoggedIn,
                    myBuddyCode = authState.buddyCode,
                    ranking = buddyRanking,
                    unlockedBadges = allUnlockedBadges,
                    onOpenAuth = { navController.navigate(ROUTE_AUTH) },
                    onAddBuddy = { code ->
                        scope.launch {
                            container.buddyApiClient.addBuddy(authState.serverBaseUrl, authState.token, code)
                                .onSuccess {
                                    Toast.makeText(context, "已添加搭子「${it.buddyNickname}」", Toast.LENGTH_SHORT).show()
                                    refreshBuddyRankAndTeam()
                                }
                                .onFailure { Toast.makeText(context, it.message ?: "添加失败", Toast.LENGTH_SHORT).show() }
                        }
                    },
                    onNudgeBuddy = { targetId, nick ->
                        scope.launch {
                            container.buddyApiClient.nudgeBuddy(
                                authState.serverBaseUrl,
                                authState.token,
                                targetId,
                                "楼梯间在等你，快一起爬几层！",
                            ).onSuccess {
                                Toast.makeText(context, "已向「$nick」发送催练提醒！", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, it.message ?: "发送失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onCreateCoClimbRoom = {
                        scope.launch {
                            container.buddyApiClient.createRoom(authState.serverBaseUrl, authState.token, "合力爬完 60 层", 60)
                                .onSuccess { room ->
                                    container.buddyRoomClient.joinRoom(authState.serverBaseUrl, room.roomCode, authState.token)
                                    Toast.makeText(context, "共爬房 ${room.roomCode} 已创建，快分享给搭子！", Toast.LENGTH_LONG).show()
                                    startWorkoutImmediately(
                                        PendingWorkoutLaunch(modeName = "共爬房 ${room.roomCode}"),
                                        defaultBuilding,
                                    )
                                }
                                .onFailure { Toast.makeText(context, it.message ?: "创建房间失败", Toast.LENGTH_SHORT).show() }
                        }
                    },
                    onJoinCoClimbRoom = { roomCode ->
                        container.buddyRoomClient.joinRoom(authState.serverBaseUrl, roomCode, authState.token)
                        Toast.makeText(context, "已加入共爬房 $roomCode", Toast.LENGTH_SHORT).show()
                        startWorkoutImmediately(
                            PendingWorkoutLaunch(modeName = "共爬房 $roomCode"),
                            defaultBuilding,
                        )
                    },
                    onAcceptGhostCode = { code ->
                        scope.launch {
                            container.buddyApiClient.fetchGhost(authState.serverBaseUrl, code)
                                .onSuccess { ghost ->
                                    Toast.makeText(context, "已下载「${ghost.creatorNickname}」战书，支持离线竞速！", Toast.LENGTH_SHORT).show()
                                    startWorkoutImmediately(
                                        PendingWorkoutLaunch(
                                            initialLevel = 8,
                                            modeName = "👻 挑战 ${ghost.creatorNickname}",
                                            ghostAvgSpm = ghost.averageSpm,
                                            ghostLabel = "${ghost.completedFloors}层战书",
                                        ),
                                        defaultBuilding,
                                    )
                                }
                                .onFailure { Toast.makeText(context, it.message ?: "口令无效", Toast.LENGTH_SHORT).show() }
                        }
                    },
                    onRefresh = { refreshBuddyRankAndTeam() },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(ROUTE_WORKOUT) {
                WorkoutScreen(
                    state = sessionState,
                    keepScreenOn = userPrefs.keepScreenOn,
                    bluetoothBlindControlEnabled = userPrefs.bluetoothMediaControlEnabled,
                    showCoachMarks = !userPrefs.hasCompletedWorkoutCoachMarks,
                    coClimbRoom = coClimbRoom,
                    onPatBuddy = { targetId ->
                        container.buddyRoomClient.sendPat(targetId)
                        Toast.makeText(context, "👏 已拍一拍搭子加油！", Toast.LENGTH_SHORT).show()
                    },
                    onDismissCoachMarks = {
                        scope.launch { container.preferencesStore.setWorkoutCoachMarksCompleted(true) }
                    },
                    onToggleBluetoothBlindControl = { enabled ->
                        scope.launch { container.preferencesStore.setBluetoothMediaControl(enabled) }
                    },
                    onSelectPacingMode = { mode ->
                        selectedPacingMode = mode
                        eventPrefs.edit().putString("pacing_mode", mode.name).apply()
                        container.workoutEngine.setPacingMode(mode)
                    },
                    onManualStep = { container.workoutEngine.recordManualStep() },
                    onStepDown = { container.workoutEngine.stepDownLevel() },
                    onStepUp = { container.workoutEngine.stepUpLevel() },
                    onStartBuffer = { container.workoutEngine.startElevatorBuffer() },
                    onSkipBuffer = { container.workoutEngine.skipElevatorBuffer() },
                    onPause = { container.workoutEngine.pauseWorkout() },
                    onResume = { container.workoutEngine.resumeWorkout() },
                    onCycleTimbre = { container.workoutEngine.cycleSoundTimbre() },
                    onToggleZone2Cruise = { enabled -> container.workoutEngine.toggleZone2Cruise(enabled) },
                    onToggleTouchLock = { locked -> container.workoutEngine.setTouchLocked(locked) },
                    onFinishAndExit = { persistAndOpenReport() },
                    onMinimizeToHome = { navController.popBackStack() },
                )
            }

            composable(ROUTE_CUSTOM_EDITOR) {
                CustomCourseEditorScreen(
                    onSave = { name, levels ->
                        scope.launch {
                            container.repository.saveCustomCourse(name, levels)
                            if (authState.isLoggedIn) triggerCloudSync(showToast = false)
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = ROUTE_REPORT,
                arguments = listOf(
                    navArgument("recordId") { type = NavType.LongType },
                    navArgument("justFinished") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                ),
            ) { backStackEntry ->
                val recordId = backStackEntry.arguments?.getLong("recordId") ?: 0L
                val justFinished = backStackEntry.arguments?.getBoolean("justFinished") ?: false
                var loadedRecord by remember(recordId) { mutableStateOf<WorkoutRecordEntity?>(null) }

                LaunchedEffect(recordId) {
                    loadedRecord = container.repository.getRecordById(recordId)
                }

                val record = loadedRecord ?: allRecords.firstOrNull { it.id == recordId }
                if (record != null) {
                    val landmark = PresetCatalog.landmarkById(record.landmarkId)
                    val accMeters = landmarkProgressMap[landmark.id]?.accumulatedMeters ?: record.elevationMeters
                    val matchedBuilding = remember(record.buildingId, buildings) {
                        buildings.firstOrNull { it.id == record.buildingId }
                    }
                    val customName = record.buildingName.takeIf { it.isNotBlank() } ?: matchedBuilding?.name
                    val droppedBadges = remember(record.id, allRecords, weeklySummary.streakDays) {
                        AchievementBadge.evaluateForRecord(record, allRecords, weeklySummary.streakDays)
                    }

                    ReportScreen(
                        record = record,
                        landmark = landmark,
                        accumulatedLandmarkMeters = accMeters,
                        buildingCustomName = customName,
                        buildingLatitude = matchedBuilding?.latitude,
                        buildingLongitude = matchedBuilding?.longitude,
                        showFoodRewardOnEnter = justFinished,
                        droppedBadges = droppedBadges,
                        onShareGhostChallenge = {
                            if (!authState.isLoggedIn) {
                                Toast.makeText(context, "请先登录云账号再生成影子战书口令", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    container.buddyApiClient.shareGhost(
                                        authState.serverBaseUrl,
                                        authState.token,
                                        GhostShareReq(
                                            modeName = record.modeName,
                                            completedFloors = record.completedFloors,
                                            durationSeconds = record.durationSeconds,
                                            averageSpm = record.averageSpm,
                                            minuteLevelsCsv = record.minuteLevelsCsv,
                                        ),
                                    ).onSuccess { resp ->
                                        val shareText = "我在阶拍爬了 ${record.completedFloors} 层（均速 ${record.averageSpm} SPM），输入影子战书口令【${resp.code}】来挑战我！"
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "发送影子战书给搭子"))
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "生成战书失败", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        onStartPostStretch = { navController.navigate(ROUTE_STRETCH) },
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            composable(ROUTE_STRETCH) {
                PostWorkoutStretchScreen(
                    onPlayChime = { container.workoutEngine.playStretchChime() },
                    onSpeak = { msg -> container.workoutEngine.speakCoach(msg) },
                    onFinish = { navController.popBackStack() },
                )
            }

            composable(ROUTE_BUILDINGS) {
                BuildingArchiveScreen(
                    buildings = buildings,
                    onSelectDefault = { b ->
                        scope.launch {
                            container.repository.selectDefaultBuilding(b, container.preferencesStore)
                            WidgetUpdater.refreshAll(context)
                            Toast.makeText(context, "已切换默认场地为「${b.name}」", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestCurrentPlace = { cb ->
                        if (container.locationHelper.hasLocationPermission()) {
                            scope.launch { cb(container.locationHelper.fetchCurrentPlace(includeGeocode = true)) }
                        } else {
                            pendingPlaceCallback = cb
                            locationPermissionLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                            )
                        }
                    },
                    onSaveBuilding = { name, floors, steps, height, lat, lng, ssid, existing ->
                        scope.launch {
                            container.repository.saveBuilding(
                                name = name,
                                totalFloors = floors,
                                stepsPerFloor = steps,
                                stepHeightCm = height,
                                latitude = lat,
                                longitude = lng,
                                wifiSsid = ssid,
                                existing = existing,
                                setAsDefault = existing?.isDefault == true,
                                preferencesStore = container.preferencesStore,
                            )
                        }
                    },
                    onDeleteBuilding = { id -> scope.launch { container.repository.deleteBuilding(id) } },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(ROUTE_PET) {
                PetTerrariumScreen(
                    petState = petState,
                    onSelectSpecies = { sp ->
                        scope.launch {
                            container.preferencesStore.updatePet(petType = sp.code)
                            WidgetUpdater.refreshAll(context)
                        }
                    },
                    onToggleAccessory = { acc ->
                        val next = petState.equippedAccessories.toMutableSet().apply {
                            if (acc in this) remove(acc) else add(acc)
                        }
                        scope.launch {
                            container.preferencesStore.updatePet(equippedAccessoriesCsv = PetAccessory.serializeEquipped(next))
                            WidgetUpdater.refreshAll(context)
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    if (showBuildingPicker) {
        BuildingPickerSheet(
            buildings = buildings,
            onSelectBuilding = { b ->
                scope.launch {
                    container.repository.selectDefaultBuilding(b, container.preferencesStore)
                    WidgetUpdater.refreshAll(context)
                    Toast.makeText(context, "已切换场地「${b.name}」（${b.stepsPerFloor}阶/层）", Toast.LENGTH_SHORT).show()
                }
            },
            onRequestCurrentPlace = { cb ->
                if (container.locationHelper.hasLocationPermission()) {
                    scope.launch { cb(container.locationHelper.fetchCurrentPlace(includeGeocode = true)) }
                } else {
                    pendingPlaceCallback = cb
                    locationPermissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                }
            },
            onSaveBuilding = { name, floors, steps, height, lat, lng, ssid, existing ->
                scope.launch {
                    container.repository.saveBuilding(
                        name = name,
                        totalFloors = floors,
                        stepsPerFloor = steps,
                        stepHeightCm = height,
                        latitude = lat,
                        longitude = lng,
                        wifiSsid = ssid,
                        existing = existing,
                        setAsDefault = existing?.isDefault == true || existing == null,
                        preferencesStore = container.preferencesStore,
                    )
                }
            },
            onDeleteBuilding = { id ->
                scope.launch {
                    container.repository.deleteBuilding(id)
                    Toast.makeText(context, "已删除该爬楼地点", Toast.LENGTH_SHORT).show()
                }
            },
            onManageBuildings = { navController.navigate(ROUTE_BUILDINGS) },
            onDismiss = { showBuildingPicker = false },
        )
    }

    // 运动前智能选址确认底部抽屉
    pendingLaunch?.let { spec ->
        PreWorkoutLocationSheet(
            buildings = buildings,
            matchedBuilding = preWorkoutMatched,
            currentPlace = preWorkoutPlace,
            isLocating = locatingPreWorkout,
            onConfirmWithBuilding = { chosen ->
                pendingLaunch = null
                startWorkoutImmediately(spec, chosen)
            },
            onSaveNewAndStart = { customName, stepsPerFloor, place ->
                pendingLaunch = null
                scope.launch {
                    val newId = container.repository.saveBuilding(
                        name = customName,
                        totalFloors = 20,
                        stepsPerFloor = stepsPerFloor,
                        stepHeightCm = userPrefs.stepHeightCm,
                        latitude = place.latitude,
                        longitude = place.longitude,
                        wifiSsid = place.wifiSsid,
                        setAsDefault = true,
                        preferencesStore = container.preferencesStore,
                    )
                    val created = BuildingProfileEntity(
                        id = newId,
                        name = customName,
                        totalFloors = 20,
                        stepsPerFloor = stepsPerFloor,
                        stepHeightCm = userPrefs.stepHeightCm,
                        isDefault = true,
                        latitude = place.latitude,
                        longitude = place.longitude,
                        wifiSsid = place.wifiSsid,
                    )
                    startWorkoutImmediately(spec, created)
                }
            },
            onStartWithoutLocation = {
                pendingLaunch = null
                startWorkoutImmediately(spec, null)
            },
            onManageBuildings = {
                pendingLaunch = null
                navController.navigate(ROUTE_BUILDINGS)
            },
            onDismiss = { pendingLaunch = null },
        )
    }

    // 发现新版本更新提示弹窗（关闭后仍保留在首页右上角铃铛通知中）
    val dialogInfo = pendingUpdateInfo
    if (showUpdateDialog && dialogInfo != null) {
        AppUpdateDialog(
            info = dialogInfo,
            onDismiss = { showUpdateDialog = false },
            onDownloadNow = { target ->
                showUpdateDialog = false
                openUpdateDownload(target)
            },
        )
    }
}
