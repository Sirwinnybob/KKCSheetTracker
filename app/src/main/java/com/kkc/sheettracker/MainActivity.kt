package com.kkc.sheettracker

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import com.kkc.sheettracker.clock.ClockInNotificationContract
import com.kkc.sheettracker.crash.CrashReporter
import com.kkc.sheettracker.perf.CpuSpikeMonitor
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.ProgressStore
import com.kkc.sheettracker.data.ScanCoordinator
import com.kkc.sheettracker.data.AppStateFeatureFlags
import com.kkc.sheettracker.data.AppStateStore
import com.kkc.sheettracker.data.AdminSyncConfig
import com.kkc.sheettracker.data.SupplyLiveClient
import com.kkc.sheettracker.data.SupplyLiveStateStore
import com.kkc.sheettracker.data.SupplyRepository
import com.kkc.sheettracker.data.SupplySubscriptionManager
import com.kkc.sheettracker.data.TrackerLamportClock
import com.kkc.sheettracker.data.models.RefreshReason
import com.kkc.sheettracker.data.ClockInState
import com.kkc.sheettracker.data.IdleActivityTracker
import com.kkc.sheettracker.data.InputResetThrottle
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.data.IdlePowerSaveConfig
import com.kkc.sheettracker.data.IdlePowerSaveStore
import com.kkc.sheettracker.ui.components.LowEndModeFlags
import com.kkc.sheettracker.ui.components.WebViewBlurGate
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.navigation.CalculatorRoot
import com.kkc.sheettracker.ui.effects.ThemeEffectsHost
import com.kkc.sheettracker.ui.components.LocalScrollPreviewLabelOnly
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.snowball.SnowballHost
import com.kkc.sheettracker.ui.snowball.LocalSnowballIcon
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import com.kkc.sheettracker.ui.components.LocalIdlePollIntervalOverrideMs
import com.kkc.sheettracker.ui.components.LocalIdleReset
import com.kkc.sheettracker.logging.AppLog
import com.kkc.sheettracker.navigation.AppNavigation
import com.kkc.sheettracker.navigation.ExternalNavRequests
import com.kkc.sheettracker.navigation.KkcNavBarContract
import com.kkc.sheettracker.navigation.WorkMode
import com.kkc.sheettracker.onboarding.OnboardingStep
import com.kkc.sheettracker.onboarding.PermissionFlowController
import com.kkc.sheettracker.onboarding.PermissionSnapshot
import com.kkc.sheettracker.ui.cnc.SpoilboardAlerts
import com.kkc.sheettracker.sync.DataStoreSyncthingPreferencesStore
import com.kkc.sheettracker.sync.SyncthingInstallResolver
import com.kkc.sheettracker.sync.SyncthingIntentConfig
import com.kkc.sheettracker.sync.SyncthingRuntimeConfig
import com.kkc.sheettracker.sync.SyncthingServiceStatus
import com.kkc.sheettracker.sync.SyncthingSupervisor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.kkc.sheettracker.ui.migration.MigrationRequiredScreen
import com.kkc.sheettracker.ui.onboarding.OnboardingGate
import com.kkc.sheettracker.ui.components.PersistentNavigationBarHider
import com.kkc.sheettracker.ui.theme.KKCThemeRepository
import com.kkc.sheettracker.ui.theme.KKCTheme
import com.kkc.sheettracker.ui.theme.SharedPreferencesKKCThemePreferenceStore
import com.kkc.sheettracker.ui.theme.ThemeCatalogState
import com.kkc.sheettracker.ui.theme.rememberShopThemePurchases
import com.kkc.sheettracker.ui.theme.withShopThemeAccess
import com.kkc.sheettracker.ui.components.EmergencyUpdateOverlay
import com.kkc.sheettracker.ui.viewer.awaitPendingMarkupSaves
import com.kkc.sheettracker.update.ExternalAppUpdate
import com.kkc.sheettracker.update.IdleSnapshot
import com.kkc.sheettracker.update.OverlayPermissionPrompt
import com.kkc.sheettracker.update.PreInstallFlush
import com.kkc.sheettracker.update.ResumeRequests
import com.kkc.sheettracker.update.ResumeStore
import com.kkc.sheettracker.update.SelfInstallInFlight
import com.kkc.sheettracker.update.UpdateManager
import com.kkc.sheettracker.update.WindowEntryDetector
import com.kkc.sheettracker.update.isInUpdateWindow
import com.kkc.sheettracker.update.hasPendingUpdateNotification
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {
    private lateinit var updateManager: UpdateManager
    private lateinit var scanCoordinator: ScanCoordinator
    private lateinit var appStateStore: AppStateStore
    private lateinit var syncthingSupervisor: SyncthingSupervisor
    private lateinit var clockInState: ClockInState
    private lateinit var supplySubscriptionManager: SupplySubscriptionManager
    private var supplyLiveClient: SupplyLiveClient? = null
    private lateinit var idleActivityTracker: IdleActivityTracker
    private val idleInputThrottle = InputResetThrottle()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshOnboardingStep() }

    private val onboardingSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingSettingsReturnAction
        pendingSettingsReturnAction = null
        if (action != null) action() else refreshOnboardingStep()
    }

    private var pendingOnboardingStep by mutableStateOf<OnboardingStep?>(null)
    private val overlayPermissionPrompt = OverlayPermissionPrompt(this)
    private var pendingSettingsReturnAction: (() -> Unit)? = null

    private companion object {
        const val EXTRA_VIEW_ONLY_MODE = "extra_view_only_mode"
        const val SYNCTHING_PROMPT_INTERVAL_MS = 12 * 60 * 60 * 1000L
        const val SYNCTHING_VISIBLE_LAUNCH_QUIET_MS = 60_000L
        // Shared with UpdateManager: a failed auto install is retried no faster than this.
        const val UPDATE_RESCAN_INTERVAL_MS = com.kkc.sheettracker.update.UPDATE_RESCAN_INTERVAL_MS
        const val AUTO_INSTALL_TICK_MS = 5_000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CpuSpikeMonitor.beginActivityStartup()
        super.onCreate(savedInstanceState)
        CpuSpikeMonitor.noteStartupStage("edge_to_edge_setup")
        enableEdgeToEdge()
        CpuSpikeMonitor.noteStartupStage("edge_to_edge_ready")
        window.decorView.doOnPreDraw { CpuSpikeMonitor.finishActivityStartup() }

        CpuSpikeMonitor.noteStartupStage("permissions_check")
        refreshOnboardingStep()
        if (pendingOnboardingStep != null) {
            setContent {
                CpuSpikeMonitor.noteStartupStage("onboarding_composition")
                KKCTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
                    PersistentNavigationBarHider()
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val step = pendingOnboardingStep
                        if (step != null) {
                            OnboardingGate(
                                step = step,
                                notificationsBlocked = notificationsPermanentlyBlocked(),
                                onRequestNotifications = {
                                    getSharedPreferences("kkc_tracker", MODE_PRIVATE).edit()
                                        .putBoolean("notif_permission_requested", true)
                                        .apply()
                                    requestPermissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                },
                                onOpenNotificationSettings = {
                                    launchNotificationSettingsIntent()
                                },
                                onConfirmStorageAccess = {
                                    launchOnboardingSettingsIntent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                                },
                                onConfirmInstallPermission = {
                                    launchOnboardingSettingsIntent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                                }
                            )
                        }
                    }
                }
            }
            return
        }

        CpuSpikeMonitor.noteStartupStage("load_preferences")
        val prefs = getSharedPreferences("kkc_tracker", MODE_PRIVATE)
        // One-time rollout (8.5.8): turn Flexible Mode on for every tablet once. The marker keeps
        // a later manual opt-out from being overridden by future updates.
        if (!prefs.getBoolean("flexible_mode_default_applied_v1", false)) {
            prefs.edit()
                .putBoolean("flexible_mode_enabled", true)
                .putBoolean("flexible_mode_default_applied_v1", true)
                .apply()
        }
        com.kkc.sheettracker.data.AdminModeController.init(this)
        var tabletId = prefs.getString("tablet_id", null)
        if (tabletId == null) {
            tabletId = "${Build.MODEL}-${System.currentTimeMillis() % 10000}"
            prefs.edit().putString("tablet_id", tabletId).apply()
        }

        val basePath = prefs.getString("base_path", null)
            ?: findDefaultBasePath()
                .also { discoveredPath ->
                    prefs.edit().putString("base_path", discoveredPath).apply()
                }
        com.kkc.sheettracker.update.TabletUpdateStatusWorker.schedule(this)
        CrashReporter.updateContext(
            tabletId = tabletId,
            basePath = basePath,
            workMode = prefs.getString("work_mode", null) ?: WorkMode.CNC.name,
            employeeName = prefs.getString("employee_name", "") ?: ""
        )
        CpuSpikeMonitor.noteStartupStage("pending_report_flush")
        CrashReporter.flushPending(basePath)
        CpuSpikeMonitor.updateContext(
            tabletId = tabletId,
            basePath = basePath,
            workMode = prefs.getString("work_mode", null) ?: WorkMode.CNC.name,
            employeeName = prefs.getString("employee_name", "") ?: ""
        )
        CpuSpikeMonitor.flushPending(basePath)

        updateManager = UpdateManager(
            activity = this,
            onRequestInstallPermission = { onGranted ->
                pendingSettingsReturnAction = {
                    if (packageManager.canRequestPackageInstalls()) {
                        onGranted()
                    }
                }
                launchOnboardingSettingsIntent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            }
        ).apply {
            this.basePath = basePath
            this.tabletId = tabletId
        }
        updateManager.checkForUpdates(checkSelf = true)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(UPDATE_RESCAN_INTERVAL_MS)
                    updateManager.checkForUpdates(checkSelf = true)
                }
            }
        }
        // Per-job stores skip writes to renamed/archived jobs; tell the user once per job per 10 s.
        val jobGuardDebouncer = com.kkc.sheettracker.data.JobFolderGuardDebouncer()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                com.kkc.sheettracker.data.JobFolderGuardEvents.skipped.collect { job ->
                    if (jobGuardDebouncer.shouldShow(job, android.os.SystemClock.elapsedRealtime())) {
                        android.widget.Toast.makeText(
                            applicationContext,
                            com.kkc.sheettracker.data.JobFolderGuardEvents.toastText(job),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
        // After a self-update relaunch: put the user back where they were (file is always deleted).
        // Consumed before the migration screen's early return so a leftover file never replays on a later launch.
        // Skipped while a self install is in flight: an activity recreated before the process dies must keep the file.
        // A launch from Hours Tracker's navbar copy names its own destination; it wins over a resume file a
        // background install may have left hours ago (the file is still consumed).
        if (!SelfInstallInFlight.active) {
            val snapshot = ResumeStore.forContext(this).consume(BuildConfig.VERSION_CODE.toLong())
            val navTap = intent?.hasExtra(KkcNavBarContract.EXTRA_NAV_DESTINATION) == true
            com.kkc.sheettracker.update.resumeToReplay(snapshot, navTap)?.let(ResumeRequests::post)
        }
        val migrationMarkerPath = File(basePath, ".appupdates/migration_complete.json")
        val migrationReady = migrationMarkerPath.isFile
        val persistedViewOnlyOptIn = prefs.getBoolean("allow_view_only_without_migration", false)
        val forceViewOnlyMode = (intent?.getBooleanExtra(EXTRA_VIEW_ONLY_MODE, false) == true) || persistedViewOnlyOptIn
        val isViewOnlyMode = !migrationReady && forceViewOnlyMode

        if (migrationReady && persistedViewOnlyOptIn) {
            prefs.edit().putBoolean("allow_view_only_without_migration", false).apply()
        }

        if (!migrationReady && !forceViewOnlyMode) {
            // The migration screen composes no root dialogs, so the "Appear on top" prompt (onResume) may show here.
            overlayPermissionPrompt.composeDialogShowing = false
            setContent {
                CpuSpikeMonitor.noteStartupStage("migration_composition")
                val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
                val followSystemTheme = prefs.getBoolean("follow_system_theme", true)
                val darkThemeOverride = prefs.getBoolean("dark_theme", false)
                val isDarkTheme = if (followSystemTheme) systemDark else darkThemeOverride
                val themePrefs = remember { SharedPreferencesKKCThemePreferenceStore(prefs) }
                val themeRepository = remember(basePath) { KKCThemeRepository(File(basePath), themePrefs) }
                val themeScope = rememberCoroutineScope()
                val themeState = remember(themeRepository) { ThemeCatalogState(themeScope, themeRepository::loadCatalog) }
                val rawThemeCatalog by themeState.catalog.collectAsState()
                val purchased = rememberShopThemePurchases(lifecycle, basePath, prefs.getString("employee_name", "").orEmpty())
                val themeCatalog = remember(rawThemeCatalog, purchased) { rawThemeCatalog.withShopThemeAccess(purchased) }
                KKCTheme(darkTheme = isDarkTheme, themeTokens = themeCatalog.activeTheme.tokens) {
                    PersistentNavigationBarHider()
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        MigrationRequiredScreen(
                            basePath = basePath,
                            markerPath = migrationMarkerPath.absolutePath,
                            onRetry = { recreate() },
                            onContinueViewOnly = {
                                prefs.edit().putBoolean("allow_view_only_without_migration", true).apply()
                                startActivity(
                                    Intent(this@MainActivity, MainActivity::class.java).apply {
                                        putExtra(EXTRA_VIEW_ONLY_MODE, true)
                                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                                finish()
                            },
                            onExit = { finishAffinity() }
                        )
                    }
                }
            }
            return
        }

        CpuSpikeMonitor.noteStartupStage("syncthing_start")
        val syncthingTarget = SyncthingInstallResolver.resolve(applicationContext)
        syncthingSupervisor = SyncthingSupervisor(
            context = applicationContext,
            runtimeConfig = SyncthingRuntimeConfig(
                intents = SyncthingIntentConfig(
                    packageName = syncthingTarget.packageName,
                    startAction = syncthingTarget.startAction,
                    stopAction = syncthingTarget.stopAction
                )
            ),
            preferencesStore = DataStoreSyncthingPreferencesStore.create(applicationContext),
            // Opening the Syncthing app takes over the screen for a few seconds, so the automatic
            // fallback waits until nobody has touched the tablet for a minute.
            visibleLaunchAllowed = {
                ::idleActivityTracker.isInitialized &&
                    idleActivityTracker.msSinceInteraction() >= SYNCTHING_VISIBLE_LAUNCH_QUIET_MS
            }
        )
        syncthingSupervisor.startMonitoring()

        val idlePowerSaveStore = IdlePowerSaveStore(applicationContext)
        val idlePowerSaveConfig = idlePowerSaveStore.configFlow.stateIn(
            lifecycleScope, SharingStarted.Eagerly, IdlePowerSaveConfig()
        )
        idleActivityTracker = IdleActivityTracker(config = idlePowerSaveConfig)
        idleActivityTracker.start()
        // Auto-install (UpdateManager decides per update): Emergency goes on the next tick; Sheet Tracker
        // General only inside an update window (break time); companion General waits for idle.
        val currentIdleSnapshot = {
            IdleSnapshot(
                phase = idleActivityTracker.phase.value,
                idleSaveEnabled = idlePowerSaveConfig.value.enabled,
                msSinceInteraction = idleActivityTracker.msSinceInteraction()
            )
        }
        val windowEntry = WindowEntryDetector()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(AUTO_INSTALL_TICK_MS)
                    val inWindow = isInUpdateWindow(java.time.ZonedDateTime.now())
                    // An APK published since the last 20-min scan should still go in this window.
                    if (windowEntry.entered(inWindow)) updateManager.checkForUpdates(checkSelf = true)
                    updateManager.autoInstallTick(currentIdleSnapshot(), inWindow)
                }
            }
        }

        CpuSpikeMonitor.noteStartupStage("repositories_start")
        val baseDir = File(basePath)
        val jobRepository = JobRepository(baseDir, isDebugBuild = BuildConfig.DEBUG)
        TrackerLamportClock.init(File(filesDir, "state"))
        val progressStore = ProgressStore(
            baseDir = baseDir,
            tabletId = tabletId,
            localStateDir = File(filesDir, "state"),
            readOnly = isViewOnlyMode
        )
        scanCoordinator = ScanCoordinator(baseDir, jobRepository)
        appStateStore = AppStateStore(scanCoordinator, progressStore)
        val supplyRepository = SupplyRepository(basePath)
        supplySubscriptionManager = SupplySubscriptionManager(applicationContext, supplyRepository)
        // Read-only supply feed from Hours Tracker; SupplyRepository falls back to .supply files
        // whenever the store is not live (spec 2026-09-28-supply-live-websocket-design).
        supplyLiveClient = SupplyLiveClient(
            config = AdminSyncConfig.create(applicationContext),
            tabletId = tabletId,
            onSupply = { SupplyLiveStateStore.shared.applyLive(it) },
            onConnectionState = { connected ->
                if (!connected) SupplyLiveStateStore.shared.setDisconnected()
            }
        )
        clockInState = ClockInState.create(this)
        // Self-updates replace the process; these make sure nothing is still queued when that happens.
        // Capture the app-scoped singleton, not the activity, so the global registry cannot leak it.
        val clockInForFlush = clockInState
        PreInstallFlush.register("clock-in") { clockInForFlush.flushToDisk() }
        PreInstallFlush.register("pdf-markup") { awaitPendingMarkupSaves() }
        // PDF viewers save their page with apply() (reference, assembly, hardwoods in kkc_ui_prefs; the
        // main-view reference pane in kkc_tracker). commit() writes any queued page before the install.
        val appForFlush = applicationContext
        PreInstallFlush.register("viewer-pages") {
            for (name in listOf("kkc_ui_prefs", "kkc_tracker")) {
                appForFlush.getSharedPreferences(name, MODE_PRIVATE).edit().commit()
            }
        }
        if (clockInState.snapshot.isActive) {
            ClockInNotificationContract.startOrUpdateService(this)
        } else {
            ClockInNotificationContract.stopService(this)
        }
        handleNotificationIntent(intent)
        if (savedInstanceState == null) handleKkcNavIntent(intent)
        scanCoordinator.refresh(RefreshReason.APP_START, force = true)

        setContent {
            CpuSpikeMonitor.noteStartupStage("initial_composition")
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val idlePhase by idleActivityTracker.phase.collectAsState()
            var followSystemTheme by remember { mutableStateOf(prefs.getBoolean("follow_system_theme", true)) }
            var darkThemeOverride by remember { mutableStateOf(prefs.getBoolean("dark_theme", false)) }
            val isDarkTheme = if (idlePhase != IdlePhase.ACTIVE) {
                true
            } else if (followSystemTheme) {
                systemDark
            } else {
                darkThemeOverride
            }
            var useStandardSheets by remember { mutableStateOf(prefs.getBoolean("use_standard_sheets", false)) }
            var continuousScrollDefault by remember { mutableStateOf(prefs.getBoolean("continuous_scroll_default", false)) }
            var employeeName by rememberSaveable { mutableStateOf(prefs.getString("employee_name", "") ?: "") }
            var workMode by remember {
                mutableStateOf(
                    WorkMode.fromStored(prefs.getString("work_mode", null))
                )
            }
            var flexibleModeEnabled by remember {
                mutableStateOf(prefs.getBoolean("flexible_mode_enabled", false))
            }
            LaunchedEffect(workMode) {
                CrashReporter.updateContext(workMode = workMode.name)
                CpuSpikeMonitor.updateContext(workMode = workMode.name)
            }
            val syncthingStatus by syncthingSupervisor.status.collectAsState()
            val syncthingApiKey by syncthingSupervisor.apiKey.collectAsState()
            val composeScope = rememberCoroutineScope()
            var showSyncthingSetupPrompt by rememberSaveable { mutableStateOf(shouldPromptForSyncthingKey(prefs)) }
            var setupApiKeyInput by rememberSaveable { mutableStateOf("") }
            var acknowledgedSyncFailureAttemptAtMs by rememberSaveable { mutableStateOf<Long?>(null) }
            var showViewOnlyNotice by rememberSaveable { mutableStateOf(isViewOnlyMode) }
            val themePrefs = remember { SharedPreferencesKKCThemePreferenceStore(prefs) }
            val themeRepository = remember(basePath) { KKCThemeRepository(File(basePath), themePrefs) }
            val themeState = remember(themeRepository) { ThemeCatalogState(composeScope, themeRepository::loadCatalog) }
            val rawThemeCatalog by themeState.catalog.collectAsState()
            var purchaseReload by remember { mutableStateOf(0) }
            val purchased = rememberShopThemePurchases(lifecycle, basePath, employeeName, purchaseReload)
            val themeCatalog = remember(rawThemeCatalog, purchased) { rawThemeCatalog.withShopThemeAccess(purchased) }
            fun reloadThemeCatalog() {
                themeState.reload()
            }

            val featureFlags = remember { AppStateFeatureFlags(prefs, BuildConfig.DEBUG) }
            val flagsSnapshot by featureFlags.snapshotFlow.collectAsState(initial = featureFlags.snapshot())
            // A visible WebView (3D pane) turns all blur off for as long as it is on screen; this is
            // a transient override, so the user's saved low-end settings are never touched.
            val webViewShowing by WebViewBlurGate.shared.isActive.collectAsState()
            val lowEndFlags = remember(flagsSnapshot, webViewShowing) {
                LowEndModeFlags(
                    masterEnabled = flagsSnapshot.lowEndMode,
                    animationsEnabled = !flagsSnapshot.lowEndMode || flagsSnapshot.animationsEnabled,
                    shadowsEnabled = !flagsSnapshot.lowEndMode || flagsSnapshot.shadowsEnabled,
                    blurEnabled = !flagsSnapshot.lowEndMode || flagsSnapshot.blurEnabled,
                    lazyLoadingEnabled = !flagsSnapshot.lowEndMode || flagsSnapshot.lazyLoadingEnabled,
                    webViewBlurSuppressed = webViewShowing,
                )
            }
            val scrollPreviewLabelOnly = remember(flagsSnapshot) { flagsSnapshot.scrollPreviewLabelOnly }

            KKCTheme(darkTheme = isDarkTheme, themeTokens = themeCatalog.activeTheme.tokens) {
                PersistentNavigationBarHider()
                if (appStateStore.machineStatusEnabled) {
                    SpoilboardAlerts(workMode, tabletId, readOnly = isViewOnlyMode)
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalLowEndMode provides lowEndFlags,
                        LocalScrollPreviewLabelOnly provides scrollPreviewLabelOnly,
                        LocalIdlePhase provides idleActivityTracker.phase,
                        LocalIdlePollIntervalOverrideMs provides idleActivityTracker.pollIntervalOverrideMs,
                        LocalIdleReset provides idleActivityTracker::reset
                    ) {
                        CalculatorRoot {
                        // Christmas snow and the like: a no-op wrapper unless the theme has effects.
                        ThemeEffectsHost(
                            effects = themeCatalog.activeTheme.tokens.effects,
                            darkTheme = isDarkTheme,
                            userEnabled = flagsSnapshot.themeEffectsEnabled,
                            msSinceInteraction = idleActivityTracker::msSinceInteraction
                        ) {
                            // Snowballs thrown from Hours Tracker land on whoever this tablet is set to.
                            // A throw back from here carries this tablet's theme look (SnowballIcons.kt).
                            val activeTheme = themeCatalog.activeTheme
                            val snowballIcon = remember(activeTheme, isDarkTheme) {
                                SnowballIconCode.forKkc(
                                    themeId = activeTheme.id,
                                    category = activeTheme.category,
                                    primary = activeTheme.tokens.light.primary.toArgb().toLong() and 0xFFFFFFFFL,
                                    secondary = activeTheme.tokens.light.secondary?.let { it.toArgb().toLong() and 0xFFFFFFFFL },
                                    isDark = isDarkTheme
                                )
                            }
                            CompositionLocalProvider(LocalSnowballIcon provides snowballIcon) {
                            SnowballHost(
                                basePath = basePath,
                                employeeName = if (isViewOnlyMode) "" else employeeName
                            ) {
                            AppNavigation(
                            scanCoordinator = scanCoordinator,
                            appStateStore = appStateStore,
                            jobRepository = jobRepository,
                            progressStore = progressStore,
                            isViewOnlyMode = isViewOnlyMode,
                            appStateFlags = AppStateFeatureFlags(prefs, BuildConfig.DEBUG),
                            tabletId = tabletId,
                            basePath = basePath,
                            isDebugBuild = BuildConfig.DEBUG,
                            isDarkTheme = isDarkTheme,
                            followSystemTheme = followSystemTheme,
                            darkThemeOverride = darkThemeOverride,
                            useStandardSheets = if (idlePhase != IdlePhase.ACTIVE) false else useStandardSheets,
                            continuousScrollDefault = continuousScrollDefault,
                            workMode = workMode,
                            flexibleModeEnabled = flexibleModeEnabled,
                            employeeName = employeeName,
                            supplySubscriptionManager = supplySubscriptionManager,
                            onEmployeeNameChanged = { name ->
                                employeeName = name
                                prefs.edit().putString("employee_name", name).apply()
                                com.kkc.sheettracker.update.TabletUpdateStatusWorker.refresh(this@MainActivity)
                                CrashReporter.updateContext(employeeName = name)
                                CpuSpikeMonitor.updateContext(employeeName = name)
                            },
                            clockInState = clockInState,
                            onThemeChanged = { dark ->
                                darkThemeOverride = dark
                                prefs.edit().putBoolean("dark_theme", dark).apply()
                            },
                            onFollowSystemThemeChanged = { follow ->
                                followSystemTheme = follow
                                prefs.edit().putBoolean("follow_system_theme", follow).apply()
                            },
                            onUseStandardSheetsChanged = { useStd ->
                                useStandardSheets = useStd
                                prefs.edit().putBoolean("use_standard_sheets", useStd).apply()
                            },
                            onContinuousScrollDefaultChanged = { enabled ->
                                continuousScrollDefault = enabled
                                prefs.edit().putBoolean("continuous_scroll_default", enabled).apply()
                            },
                            onWorkModeChanged = { mode ->
                                workMode = mode
                                prefs.edit().putString("work_mode", mode.name).apply()
                                CrashReporter.updateContext(workMode = mode.name)
                                CpuSpikeMonitor.updateContext(workMode = mode.name)
                            },
                            onFlexibleModeChanged = { enabled ->
                                flexibleModeEnabled = enabled
                                prefs.edit().putBoolean("flexible_mode_enabled", enabled).apply()
                            },
                            onReinstallLatest = { updateManager.reinstallLatest() },
                            onCheckForUpdates = { updateManager.checkForUpdates(checkSelf = true) },
                            hasPendingUpdates = hasPendingUpdateNotification(updateManager.pendingUpdateApk != null, updateManager.pendingExternalUpdates),
                            pendingSelfUpdate = updateManager.pendingUpdateApk,
                            pendingSelfUpdateVersionCode = updateManager.pendingSelfUpdateVersionCode,
                            pendingExternalUpdates = updateManager.pendingExternalUpdates,
                            onInstallSelfUpdate = { updateManager.installPendingUpdate() },
                            onInstallExternalUpdate = { update -> updateManager.installExternalUpdate(update) },
                            // One app at a time, each confirmed installed before the next; Sheet Tracker last.
                            onInstallAll = { updateManager.installAll() },
                            onBasePathChanged = { newPath ->
                                prefs.edit().putString("base_path", newPath).apply()
                                recreate()
                            },
                            onTabletIdChanged = { newId ->
                                prefs.edit().putString("tablet_id", newId).apply()
                                recreate()
                            },
                            syncthingApiKey = syncthingApiKey,
                            syncthingStatus = syncthingStatus,
                            onSyncthingApiKeySave = { apiKey ->
                                composeScope.launch {
                                    syncthingSupervisor.saveApiKey(apiKey)
                                }
                            },
                            onSyncthingCheckNow = {
                                syncthingSupervisor.checkNow()
                            },
                            onSyncthingStartNow = {
                                syncthingSupervisor.startNow()
                            },
                            themeCatalog = themeCatalog,
                            onThemeFollowSyncedDefaultChanged = { follow ->
                                themeRepository.setFollowSyncedDefault(follow)
                                reloadThemeCatalog()
                            },
                            onThemeOverrideChanged = { themeId ->
                                if (themeId !in themeCatalog.lockedThemeIds) {
                                    themeRepository.setOverrideThemeId(themeId)
                                    reloadThemeCatalog()
                                }
                            },
                            onThemeCatalogReload = {
                                purchaseReload++
                                reloadThemeCatalog()
                            }
                        )
                            } // SnowballHost
                            } // LocalSnowballIcon
                        } // ThemeEffectsHost
                        } // CalculatorRoot
                }

                    // Outcomes of CNC moves and mix changes, on whatever screen is open.
                    com.kkc.sheettracker.ui.components.CncOperationNoticeHost((application as KKCApplication).cncOperations)
                    // Blue SCM's controller keeps cutting cached copies until the mix is reloaded.
                    com.kkc.sheettracker.ui.components.MixReloadReminderHost((application as KKCApplication).mixReloadReminders)

                    if (showSyncthingSetupPrompt && syncthingApiKey.isBlank()) {
                        val dismissSyncthingPrompt = {
                            prefs.edit().putLong("last_syncthing_prompt_at_ms", System.currentTimeMillis()).apply()
                            showSyncthingSetupPrompt = false
                        }
                        AlertDialog(
                            onDismissRequest = dismissSyncthingPrompt,
                            title = { Text("Syncthing API Key Required") },
                            text = {
                                OutlinedTextField(
                                    value = setupApiKeyInput,
                                    onValueChange = { setupApiKeyInput = it },
                                    label = { Text("Syncthing API Key") },
                                    singleLine = true
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        composeScope.launch {
                                            syncthingSupervisor.saveApiKey(setupApiKeyInput.trim())
                                        }
                                        showSyncthingSetupPrompt = false
                                    },
                                    enabled = setupApiKeyInput.trim().isNotBlank()
                                ) {
                                    Text("Save")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = dismissSyncthingPrompt) {
                                    Text("Later")
                                }
                            }
                        )
                    }

                    if (showViewOnlyNotice) {
                        AlertDialog(
                            onDismissRequest = { showViewOnlyNotice = false },
                            title = { Text("View-Only Mode") },
                            text = {
                                Text(
                                    "Dataset migration is not complete. You can browse jobs and cut lists, but progress changes are disabled on this tablet."
                                )
                            },
                            confirmButton = {
                                Button(onClick = { showViewOnlyNotice = false }) {
                                    Text("OK")
                                }
                            }
                        )
                    }

                    val latestStartAttemptAtMs = syncthingStatus.lastStartAttemptAtMs
                    val showSyncNotRunningModal =
                        syncthingStatus.status == SyncthingServiceStatus.START_FAILED &&
                            latestStartAttemptAtMs != null &&
                            latestStartAttemptAtMs != acknowledgedSyncFailureAttemptAtMs

                    if (showSyncNotRunningModal) {
                        AlertDialog(
                            onDismissRequest = {
                                acknowledgedSyncFailureAttemptAtMs = latestStartAttemptAtMs
                            },
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            title = {
                                Text(
                                    text = "Sync NOT Running",
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            },
                            text = {
                                Text(
                                    text = "KKC could not start Syncthing automatically. Open Syncthing manually or tap Retry Start.",
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        syncthingSupervisor.startNow()
                                        acknowledgedSyncFailureAttemptAtMs = latestStartAttemptAtMs
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text("Retry Start")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        acknowledgedSyncFailureAttemptAtMs = latestStartAttemptAtMs
                                    }
                                ) {
                                    Text(
                                        text = "Dismiss",
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        )
                    }

                    // The "Appear on top" prompt waits while one of these root dialogs is open, then re-checks.
                    val rootComposeDialogShowing =
                        (showSyncthingSetupPrompt && syncthingApiKey.isBlank()) ||
                            showViewOnlyNotice ||
                            showSyncNotRunningModal ||
                            updateManager.emergencyInstalling
                    LaunchedEffect(rootComposeDialogShowing) {
                        overlayPermissionPrompt.composeDialogShowing = rootComposeDialogShowing
                        if (!rootComposeDialogShowing) overlayPermissionPrompt.maybeShow(blocked = pendingOnboardingStep != null)
                    }

                    // Keep last: its own dialog window, above every screen and already-open dialog; swallows touches.
                    // Leaves composition (and closes) as soon as emergencyInstalling turns false.
                    if (updateManager.emergencyInstalling) EmergencyUpdateOverlay()
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Re-assert immersive mode every time the window regains focus. The system
        // re-shows the status/nav bars after resume, dialogs, the soft keyboard, and
        // app switches; without this they stay visible. Keeps the app truly fullscreen.
        if (hasFocus) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (::idleActivityTracker.isInitialized) {
            idleActivityTracker.reset()
        }
    }

    // onUserInteraction only fires on touch-down; the perf monitor needs every touch/key event so a
    // long scroll or 3D orbit is not mistaken for "the user is idle and the screen keeps redrawing".
    // Touch moves and keys also keep the idle tracker (General auto-update gate, dimming) active,
    // throttled to once a second. Input inside dialog windows never reaches these overrides.
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        CpuSpikeMonitor.noteUserInput()
        if (ev.actionMasked == android.view.MotionEvent.ACTION_MOVE) noteThrottledInteraction()
        return super.dispatchTouchEvent(ev)
    }

    // Public Activity callback. Lint attributes it to the restricted androidx.core base
    // inherited through androidx.activity.ComponentActivity. Keep AndroidX's key dispatch.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        CpuSpikeMonitor.noteUserInput()
        noteThrottledInteraction()
        return super.dispatchKeyEvent(event)
    }

    private fun noteThrottledInteraction() {
        if (::idleActivityTracker.isInitialized && idleInputThrottle.shouldReset(SystemClock.elapsedRealtime())) {
            idleActivityTracker.reset()
        }
    }

    override fun onStart() {
        super.onStart()
        // The background update worker leaves the window to this activity's own auto-install tick.
        com.kkc.sheettracker.update.AppForeground.activityStarted = true
        supplyLiveClient?.start()
        CpuSpikeMonitor.setForeground(true)
        CpuSpikeMonitor.attachWindow(window)
        refreshOnboardingStep()
        if (::syncthingSupervisor.isInitialized) {
            syncthingSupervisor.setAppForeground(true)
            syncthingSupervisor.checkNow()
        }
        if (::scanCoordinator.isInitialized) {
            scanCoordinator.refresh(RefreshReason.APP_FOREGROUND, force = false)
        }
        if (::updateManager.isInitialized) {
            updateManager.checkForUpdates(checkSelf = true)
        }
        overlayPermissionPrompt.maybeShow(blocked = pendingOnboardingStep != null)
    }

    override fun onStop() {
        com.kkc.sheettracker.update.AppForeground.activityStarted = false
        CpuSpikeMonitor.setForeground(false)
        CpuSpikeMonitor.detachWindow()
        if (::syncthingSupervisor.isInitialized) {
            syncthingSupervisor.setAppForeground(false)
        }
        supplyLiveClient?.stop()
        SupplyLiveStateStore.shared.setDisconnected()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
        handleKkcNavIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // The system installer just closed if Update All is running: confirm and prompt the next app.
        if (::updateManager.isInitialized) updateManager.onActivityResumed()
        if (::supplySubscriptionManager.isInitialized) {
            lifecycleScope.launch {
                supplySubscriptionManager.scanForUpdates()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Update All: the system installer coming to the front pauses us.
        if (::updateManager.isInitialized) updateManager.onActivityPaused()
    }

    override fun onDestroy() {
        overlayPermissionPrompt.dismiss()
        if (::updateManager.isInitialized) updateManager.cancelUpdateAll()
        if (::syncthingSupervisor.isInitialized) {
            syncthingSupervisor.close()
        }
        if (::supplySubscriptionManager.isInitialized) {
            supplySubscriptionManager.close()
        }
        if (::idleActivityTracker.isInitialized) {
            idleActivityTracker.stop()
        }
        supplyLiveClient?.stop()
        super.onDestroy()
    }

    private fun refreshOnboardingStep() {
        val next = PermissionFlowController.nextStep(currentPermissionSnapshot())
        val wasPending = pendingOnboardingStep != null
        pendingOnboardingStep = next
        if (wasPending && next == null) {
            recreate()
        }
    }

    private fun currentPermissionSnapshot(): PermissionSnapshot {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        val storageGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
        return PermissionSnapshot(
            sdkInt = Build.VERSION.SDK_INT,
            notificationsGranted = notificationsGranted,
            storageGranted = storageGranted,
            installUnknownAppsGranted = packageManager.canRequestPackageInstalls()
        )
    }

    private fun launchOnboardingSettingsIntent(action: String) {
        try {
            onboardingSettingsLauncher.launch(
                Intent(action).apply { data = Uri.parse("package:$packageName") }
            )
        } catch (_: ActivityNotFoundException) {
            if (action == Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) {
                onboardingSettingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    private fun shouldPromptForSyncthingKey(prefs: android.content.SharedPreferences): Boolean {
        val lastPromptAtMs = prefs.getLong("last_syncthing_prompt_at_ms", 0L)
        return System.currentTimeMillis() - lastPromptAtMs >= SYNCTHING_PROMPT_INTERVAL_MS
    }

    private fun notificationsPermanentlyBlocked(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return false
        val hasAskedBefore = getSharedPreferences("kkc_tracker", MODE_PRIVATE)
            .getBoolean("notif_permission_requested", false)
        return hasAskedBefore && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun launchNotificationSettingsIntent() {
        onboardingSettingsLauncher.launch(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        )
    }

    private fun findDefaultBasePath(): String {
        val externalRoot = Environment.getExternalStorageDirectory().absolutePath
        val candidates = listOf(
            "$externalRoot/Ready Jobs",
            "$externalRoot/SyncJobs/Ready Jobs"
        )
        for (path in candidates) {
            if (File(path).isDirectory) return path
        }
        return candidates.first()
    }

    /** Hours Tracker's mirrored navbar sends the tapped destination here (see KkcNavBarContract). */
    private fun handleKkcNavIntent(intent: Intent?) {
        val route = intent?.getStringExtra(KkcNavBarContract.EXTRA_NAV_DESTINATION) ?: return
        intent.removeExtra(KkcNavBarContract.EXTRA_NAV_DESTINATION)
        if (ExternalNavRequests.postFromRoute(route)) {
            // A navbar tap in Hours Tracker is user activity: without this, KKC returns DIMMED /
            // SYNC_PAUSED (forced dark) after >idle timeout because only KKC touches reset the tracker.
            // Null before onCreate builds it; a fresh tracker starts ACTIVE.
            if (::idleActivityTracker.isInitialized) idleActivityTracker.reset()
        } else {
            AppLog.d("KKC_NAV", "external_nav_rejected route=$route")
        }
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (!::clockInState.isInitialized) return
        if (ClockInNotificationContract.shouldOpenClockOutPrompt(intent)) {
            clockInState.refreshFromDisk()
            if (clockInState.snapshot.isActive) {
                clockInState.triggerPrompt()
                ClockInNotificationContract.startOrUpdateService(this)
            }
            intent?.removeExtra(ClockInNotificationContract.EXTRA_OPEN_CLOCK_OUT_PROMPT)
        }
    }
}
