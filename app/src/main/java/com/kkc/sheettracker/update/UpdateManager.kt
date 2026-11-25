package com.kkc.sheettracker.update

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.kkc.sheettracker.BuildConfig
import com.kkc.sheettracker.logging.AppLog
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

data class ExternalApp(
    val packageName: String,
    val appName: String
)

data class ExternalAppUpdate(
    val packageName: String,
    val appName: String,
    val apkFile: File,
    val versionCode: Long,
    val versionName: String,
    val isInstalled: Boolean = true,
    /** Version name currently on the tablet; null when not installed or it could not be read. */
    val installedVersionName: String? = null,
    /** From the feed manifest; GENERAL when there is no manifest entry. */
    val urgency: UpdateUrgency = UpdateUrgency.GENERAL,
)

data class ApkInfo(
    val file: File,
    val packageName: String,
    val versionCode: Long,
    val versionName: String
)

class UpdateManager(
    private val activity: Activity,
    private val onRequestInstallPermission: (onGranted: () -> Unit) -> Unit
) : PackageInstallCallback {

    init {
        PackageInstallReceiver.callback = this
    }

    companion object {
        private const val TAG = "UpdateManager"
        private val JOB_FOLDER_NAMES = arrayOf("Ready Jobs", "Jobs", "JOBS")
        private const val PREFS_NAME = "UpdateManagerPrefs"
        private const val PREF_CUSTOM_UPDATE_PATH = "custom_update_path"
        // Generous: the user can back out of the installer while a large APK is still committing.
        private const val STEP_CONFIRM_GRACE_MS = 20_000L
        private const val STEP_CONFIRM_POLL_MS = 250L
        private const val FEED_MANIFEST_FILE = "manifest.json"
        private const val FEED_APPS_DIR = "apps"
        private const val EMERGENCY_NOTICE_MS = 3_000L
        // The overlay goes away once the first install is committed; this caps it whatever happens.
        private const val EMERGENCY_OVERLAY_MAX_MS = 60_000L
        // An unattended step that never reports back (e.g. a system confirm dialog left open) must not hold the guard forever.
        private const val AUTO_STEP_TIMEOUT_MS = 10 * 60_000L
        // After a manual single-app install, give its installer time before an auto run may start.
        private const val MANUAL_INSTALL_HOLD_MS = 2 * 60_000L
    }

    private val externalApps = listOf(
        ExternalApp("com.anandmuralidhar.assimpandroid", "Assimp"),
        ExternalApp("com.example.timecard", "Hours Tracker"),
        ExternalApp("com.kkc.vnccast", "VNC Cast")
    )

    private val updateScanGate = UpdateScanGate()
    private val apkInfoCache = ConcurrentHashMap<ApkArchiveFingerprint, ApkInfo>()
    private val sha256Cache = ConcurrentHashMap<ApkArchiveFingerprint, String>()

    @Volatile
    var resolvedUpdatePath: String? = null
        private set

    var basePath: String? = null
    var tabletId: String? = null

    var pendingUpdateApk by mutableStateOf<File?>(null)
        private set

    var pendingSelfUpdateVersionCode by mutableStateOf<Long?>(null)
        private set

    var pendingExternalUpdates by mutableStateOf<List<ExternalAppUpdate>>(emptyList())
        private set

    val pendingExternalUpdate: ExternalAppUpdate?
        get() = pendingExternalUpdates.firstOrNull()

    /** Urgency of [pendingUpdateApk] from the feed manifest; null when there is no self update. */
    var pendingSelfUrgency by mutableStateOf<UpdateUrgency?>(null)
        private set

    /** True while an Emergency auto-install runs; MainActivity draws the blocking overlay. */
    var emergencyInstalling by mutableStateOf(false)
        private set

    fun installPendingUpdate() {
        if (refuseWhileAutoRun()) return
        noteManualInstall()
        // A manual self-update relaunches too: the resume file is written once the install really starts.
        pendingUpdateApk?.let { installApk(it, targetPackage = activity.packageName, onStarted = ::writeSelfResumeFile) }
    }

    /**
     * Right before a Sheet Tracker install replaces the process: remembers where the user is so the
     * relaunch can put them back, and raises [SelfInstallInFlight] so a recreated activity keeps the file.
     */
    private fun writeSelfResumeFile() {
        SelfInstallInFlight.markStarted()
        try {
            ResumeStore.forContext(activity).write(ResumeContext.snapshot(BuildConfig.VERSION_CODE.toLong()))
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not write resume file; installing anyway: ${e.message}")
        }
    }

    /** The self install failed and the process survived: no relaunch will consume the file, so drop it now. */
    private fun clearSelfResumeFile() {
        SelfInstallInFlight.clear()
        try {
            ResumeStore.forContext(activity).clear()
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not clear resume file: ${e.message}")
        }
    }

    fun installExternalUpdate(update: ExternalAppUpdate) {
        if (refuseWhileAutoRun()) return
        noteManualInstall()
        installApk(update.apkFile, targetPackage = update.packageName)
        pendingExternalUpdates = pendingExternalUpdates.filter { it.packageName != update.packageName }
    }

    private fun refuseWhileAutoRun(): Boolean {
        if (autoRun == null) return false
        Toast.makeText(activity, "An update is already installing", Toast.LENGTH_SHORT).show()
        return true
    }

    private fun noteManualInstall() {
        manualInstallHoldUntilMs = SystemClock.elapsedRealtime() + MANUAL_INSTALL_HOLD_MS
    }

    // ── Update All: one app at a time, this app last ───────────────────────────────

    private val mainHandler = Handler(Looper.getMainLooper())
    private var updateAllQueue: UpdateAllQueue? = null
    private var stepCheckRunning = false
    private var activityResumed = false

    /** Next step is due but the app wasn't in front; launch it on the next resume (no background starts). */
    private var launchOnResume = false

    /**
     * Installs every pending update in sequence. Each app's installer is opened only after the
     * previous app is confirmed installed at its new version (checked when this activity resumes,
     * i.e. once the system installer has closed). Sheet Tracker goes last. A cancelled or failed
     * install stops the run.
     */
    fun installAll() {
        if (refuseWhileAutoRun()) return
        // A run whose installer never opened (install-permission screen dismissed) is stale; replace it.
        val running = updateAllQueue
        if (running != null && (running.launched || running.installStarting || stepCheckRunning)) return
        // A stale manual run already holds the guard; otherwise the guard keeps a manual and an auto run apart.
        if (running == null && !installGuard.tryStart()) {
            Toast.makeText(activity, "An update is already installing", Toast.LENGTH_SHORT).show()
            return
        }
        val selfStep = pendingUpdateApk?.let { apk ->
            getSelfApkInfo(apk)?.let { UpdateStep(activity.packageName, "KKC Sheet Tracker", apk, it.versionCode) }
        }
        val steps = updateAllSteps(selfStep, pendingExternalUpdates)
        if (steps.isEmpty()) {
            updateAllQueue = null
            installGuard.finish()
            Toast.makeText(activity, "Nothing to update", Toast.LENGTH_SHORT).show()
            return
        }
        updateAllQueue = UpdateAllQueue(steps)
        launchOnResume = false
        launchCurrentStep()
    }

    /** Call from the activity's onPause: if a step's installer just opened, it's now in front. */
    fun onActivityPaused() {
        activityResumed = false
        updateAllQueue?.onPaused()
    }

    /** Call from the activity's onDestroy: stop polling and drop the run with the activity. */
    fun cancelUpdateAll() {
        mainHandler.removeCallbacksAndMessages(null)
        val hadRun = updateAllQueue != null || autoRun != null
        updateAllQueue = null
        stepCheckRunning = false
        launchOnResume = false
        autoRun = null
        emergencyInstalling = false
        if (hadRun) installGuard.finish()
        if (PackageInstallReceiver.callback === this) {
            PackageInstallReceiver.callback = null
        }
    }

    /** Call from the activity's onResume: confirms the current step and prompts the next one. */
    fun onActivityResumed() {
        PackageInstallReceiver.callback = this
        activityResumed = true
        val queue = updateAllQueue ?: return
        if (launchOnResume) {
            launchOnResume = false
            launchCurrentStep()
            return
        }
        if (!queue.readyToConfirm || stepCheckRunning) return
        val step = queue.current ?: return finishUpdateAll(null)
        stepCheckRunning = true
        val startedAt = SystemClock.elapsedRealtime()
        val check = object : Runnable {
            override fun run() {
                if (!stepCheckRunning) return
                val elapsed = SystemClock.elapsedRealtime() - startedAt
                when (checkStep(getInstalledVersionCode(step.packageName), step.targetVersionCode, elapsed, STEP_CONFIRM_GRACE_MS)) {
                    StepCheck.WAIT -> mainHandler.postDelayed(this, STEP_CONFIRM_POLL_MS)
                    StepCheck.ADVANCE -> {
                        stepCheckRunning = false
                        pendingExternalUpdates = pendingExternalUpdates.filter { it.packageName != step.packageName }
                        when {
                            queue.advance() == null -> finishUpdateAll("All updates installed")
                            activityResumed -> launchCurrentStep()
                            else -> launchOnResume = true
                        }
                    }
                    StepCheck.ABORT -> {
                        stepCheckRunning = false
                        finishUpdateAll("Update All stopped: ${step.label} wasn't updated")
                    }
                }
            }
        }
        mainHandler.post(check)
    }

    override fun onUserActionRequired(packageName: String, intent: Intent, sessionId: Int) {
        AppLog.d(TAG, "User action required for package: $packageName (session $sessionId)")
        updateAllQueue?.let { queue ->
            if (queue.current?.packageName == packageName) {
                queue.launched = true
            }
        }
        // An unattended step may still need the system confirm dialog once (app first installed another
        // way); the receiver already opened it, and the run waits for the result or the step timeout.
    }

    override fun onInstallSuccess(packageName: String, sessionId: Int) {
        mainHandler.post {
            failedAuto.remove(packageName)
            val run = autoRun
            if (run != null && run.current?.packageName == packageName) {
                if (isResultForCurrentAutoStep(run.current?.packageName, run.currentSessionId(), packageName, sessionId)) {
                    autoStepSucceeded(run, packageName)
                } else {
                    AppLog.w(TAG, "Ignoring success of earlier session $sessionId for $packageName")
                }
                return@post
            }
            val queue = updateAllQueue
            if (queue != null && queue.current?.packageName == packageName) {
                AppLog.d(TAG, "Install succeeded for queued package: $packageName")
                logInstallResult(packageName, "success", queue.current?.targetVersionCode, null, null)
                stepCheckRunning = false
                pendingExternalUpdates = pendingExternalUpdates.filter { it.packageName != packageName }
                when {
                    queue.advance() == null -> finishUpdateAll("All updates installed")
                    activityResumed -> launchCurrentStep()
                    else -> launchOnResume = true
                }
            } else {
                AppLog.d(TAG, "Install succeeded for package: $packageName")
                logInstallResult(packageName, "success", null, null, null)
                pendingExternalUpdates = pendingExternalUpdates.filter { it.packageName != packageName }
                Toast.makeText(activity, "Updated $packageName successfully", Toast.LENGTH_SHORT).show()
                checkForUpdates(checkSelf = true)
            }
        }
    }

    override fun onInstallFailed(packageName: String, message: String, sessionId: Int) {
        mainHandler.post {
            // The ABORTED result of a session abandoned after a step timeout: already counted as that step's failure.
            if (InstallSessions.wasAbandoned(sessionId)) {
                AppLog.d(TAG, "Ignoring result of abandoned session $sessionId for $packageName: $message")
                return@post
            }
            val run = autoRun
            if (run != null && run.current?.packageName == packageName) {
                if (isResultForCurrentAutoStep(run.current?.packageName, run.currentSessionId(), packageName, sessionId)) {
                    autoStepFailed(run, packageName, message)
                } else {
                    AppLog.w(TAG, "Ignoring failure of earlier session $sessionId for $packageName: $message")
                }
                return@post
            }
            // A manual self install that failed (or was cancelled) leaves the process running.
            if (packageName == activity.packageName) clearSelfResumeFile()
            val queue = updateAllQueue
            if (queue != null && queue.current?.packageName == packageName) {
                AppLog.w(TAG, "Install failed for queued package $packageName: $message")
                logInstallResult(packageName, "failed", queue.current?.targetVersionCode, null, message)
                stepCheckRunning = false
                finishUpdateAll("Update All stopped: ${queue.current?.label} failed ($message)")
            } else {
                AppLog.w(TAG, "Install failed for package $packageName: $message")
                logInstallResult(packageName, "failed", null, null, message)
                Toast.makeText(activity, "Update failed: $message", Toast.LENGTH_LONG).show()
                checkForUpdates(checkSelf = true)
            }
        }
    }

    private fun launchCurrentStep() {
        val queue = updateAllQueue ?: return
        val step = queue.current ?: return finishUpdateAll(null)
        Toast.makeText(activity, "Updating ${step.label} (${queue.position} of ${queue.total})", Toast.LENGTH_SHORT).show()
        AppLog.d(TAG, "Update All step ${queue.position}/${queue.total}: ${step.packageName} -> ${step.targetVersionCode}")
        installApk(
            step.apkFile,
            targetPackage = step.packageName,
            onStarted = {
                queue.installStarting = true
                if (step.packageName == activity.packageName) writeSelfResumeFile()
            },
            onLaunched = { queue.launched = true },
        )
    }

    private fun finishUpdateAll(message: String?) {
        if (updateAllQueue != null) installGuard.finish()
        updateAllQueue = null
        stepCheckRunning = false
        launchOnResume = false
        if (message != null) Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    // ── Auto-install: General waits for idle, Emergency goes now; silent, same order as Update All ──

    /** One unattended run. [queue] is null while the pre-install flush (and Emergency notice) runs. */
    private class AutoRun(val urgency: UpdateUrgency, val urgencyByPackage: Map<String, UpdateUrgency>) {
        var queue: UpdateAllQueue? = null
        var timeout: Runnable? = null
        /** Hides the Emergency overlay after [EMERGENCY_OVERLAY_MAX_MS] even if no install has been committed. */
        var overlayCap: Runnable? = null
        /** A step failed; the run skips it, and the end of the run triggers no immediate rescan (no tight retry loop). */
        var anyFailed = false
        /** The PackageInstaller session of a step; set on the install worker thread right after the session exists. */
        @Volatile var session: Pair<UpdateStep, Int>? = null
        val current: UpdateStep? get() = queue?.current

        /** The current step's session id, or null while its session has not been created. */
        fun currentSessionId(): Int? = session?.takeIf { it.first == current }?.second
    }

    /** Whether an update window is open now; read right before the Sheet Tracker step of a run. */
    @Volatile
    internal var inWindowProvider: () -> Boolean = { isInUpdateWindow(ZonedDateTime.now()) }

    /** Shared by manual Update All and auto runs: at most one install run at a time. */
    private val installGuard = InstallInFlightGuard()
    private var autoRun: AutoRun? = null

    /** A failed auto run waits for the next completed scan before trying again (never faster than the scan interval). */
    private var autoRetryAfterScan = false
    /** Per package: the last failed auto install. Retried only after [UPDATE_RESCAN_INTERVAL_MS] or for a newer version. */
    private val failedAuto = HashMap<String, FailedAutoInstall>()
    private var manualInstallHoldUntilMs = 0L
    private var permissionBlockLogged = false

    /**
     * Called on the main thread every few seconds while the activity is started. Starts an unattended
     * run with the pending updates [mayAutoInstallStep] allows now ([inWindow]: an update window is open);
     * otherwise does nothing.
     */
    internal fun autoInstallTick(idle: IdleSnapshot, inWindow: Boolean) {
        val manual = updateAllQueue
        if (manual != null &&
            isStaleManualRun(manual.launched, manual.installStarting, stepCheckRunning, launchOnResume, activity.packageManager.canRequestPackageInstalls())
        ) {
            // Update All left at the install-permission screen; installs are allowed now, so it holds the guard for nothing.
            AppLog.w(TAG, "Dropping a manual Update All whose installer never opened")
            finishUpdateAll(null)
        }
        if (!mayStartAutoRun(updateAllQueue != null, autoRun != null, autoRetryAfterScan, SystemClock.elapsedRealtime(), manualInstallHoldUntilMs)) return
        if (!installGuard.tryStart()) return
        var started = false
        try {
            val selfApk = pendingUpdateApk
            val selfVersion = pendingSelfUpdateVersionCode
            val selfStep = if (selfApk != null && selfVersion != null && selfVersion > BuildConfig.VERSION_CODE.toLong()) {
                UpdateStep(activity.packageName, "KKC Sheet Tracker", selfApk, selfVersion)
            } else {
                null
            }
            val externals = pendingExternalUpdates
            // A persistently failing install (signature mismatch, low storage, cancelled dialog) must not
            // retry on every return to the app: skip it until the scan interval passes or a newer version appears.
            val now = SystemClock.elapsedRealtime()
            val urgencyByPackage = HashMap<String, UpdateUrgency>()
            externals.forEach { urgencyByPackage[it.packageName] = it.urgency }
            if (selfStep != null) urgencyByPackage[selfStep.packageName] = pendingSelfUrgency ?: UpdateUrgency.GENERAL
            fun urgencyOf(step: UpdateStep) = urgencyByPackage[step.packageName] ?: UpdateUrgency.GENERAL
            val steps = updateAllSteps(selfStep, externals).filter {
                shouldRetryAfterFailure(failedAuto[it.packageName], it.targetVersionCode, now, UPDATE_RESCAN_INTERVAL_MS) &&
                    mayAutoInstallStep(urgencyOf(it), isSelf = it.packageName == activity.packageName, idle, inWindow)
            }
            val batch = batchUrgency(steps.map(::urgencyOf)) ?: return
            // Unattended: never open the "install unknown apps" settings screen.
            if (!activity.packageManager.canRequestPackageInstalls()) {
                if (!permissionBlockLogged) {
                    AppLog.w(TAG, "Auto-install skipped: install-unknown-apps permission not granted")
                    permissionBlockLogged = true
                }
                return
            }
            permissionBlockLogged = false
            startAutoRun(AutoRun(batch, urgencyByPackage), steps)
            started = true
        } finally {
            if (!started) installGuard.finish()
        }
    }

    private fun startAutoRun(run: AutoRun, steps: List<UpdateStep>) {
        autoRun = run
        val emergency = run.urgency == UpdateUrgency.EMERGENCY
        if (emergency) {
            emergencyInstalling = true
            val cap = Runnable { hideEmergencyOverlay(run) }
            run.overlayCap = cap
            mainHandler.postDelayed(cap, EMERGENCY_OVERLAY_MAX_MS)
        }
        AppLog.d(TAG, "Auto-install ${run.urgency}: ${steps.joinToString { "${it.packageName}->${it.targetVersionCode}" }}")
        // A preparation stuck on slow storage must not hold the guard forever (steps arm their own timeout).
        val prepareTimeout = Runnable {
            if (autoRun === run && run.queue == null) {
                AppLog.w(TAG, "Auto-install preparation not finished after ${AUTO_STEP_TIMEOUT_MS / 60_000} min; ending the run")
                autoRetryAfterScan = true
                endAutoRun(run)
            }
        }
        run.timeout = prepareTimeout
        mainHandler.postDelayed(prepareTimeout, AUTO_STEP_TIMEOUT_MS)
        Thread {
            var verified = emptyList<UpdateStep>()
            var dropped = emptyList<UpdateStep>()
            var flushFailed = emptyList<String>()
            try {
                // Re-check the files right before installing: a newer manifest may have synced since the scan.
                val partition = steps.partition { isStillInstallable(it) }
                verified = partition.first
                dropped = partition.second
                // Blocks up to ~800 ms per hook; this is why the run starts on a worker thread.
                flushFailed = PreInstallFlush.runAll()
                if (emergency) Thread.sleep(EMERGENCY_NOTICE_MS)
            } catch (t: Throwable) {
                AppLog.e(TAG, "Auto-install preparation failed", t)
                verified = emptyList()
            }
            activity.runOnUiThread {
                if (autoRun !== run) return@runOnUiThread
                run.timeout?.let(mainHandler::removeCallbacks)
                run.timeout = null
                dropAutoCandidates(dropped)
                when (prepareOutcome(run.urgency, flushFailed, verified.size)) {
                    PrepareOutcome.POSTPONE -> {
                        // General can wait: never replace the process while a save may be unfinished.
                        AppLog.w(TAG, "Auto-install postponed: flush failed for $flushFailed")
                        logPostponed(run, verified.ifEmpty { steps }, flushFailed)
                        autoRetryAfterScan = true
                        endAutoRun(run)
                    }
                    PrepareOutcome.NOTHING_TO_INSTALL -> endAutoRun(run)
                    PrepareOutcome.INSTALL -> {
                        if (flushFailed.isNotEmpty()) AppLog.w(TAG, "Emergency install continues; flush failed for $flushFailed")
                        run.queue = UpdateAllQueue(verified)
                        launchAutoStep(run)
                    }
                }
            }
        }.apply { name = "AutoInstallPrepare"; isDaemon = true }.start()
    }

    /** Background: the APK is still there and its SHA-256 does not contradict the feed manifest. */
    private fun isStillInstallable(step: UpdateStep): Boolean {
        if (!step.apkFile.isFile) return false
        val entry = readFeedManifest(step.apkFile.parentFile)[step.packageName]
        val verdict = verifyApk({ sha256Of(step.apkFile) }, step.targetVersionCode, entry)
        if (verdict == ApkVerdict.CORRUPT) AppLog.w(TAG, "Dropping ${step.apkFile.name}: SHA-256 does not match manifest")
        return verdict != ApkVerdict.CORRUPT
    }

    /** Main thread: forget candidates that failed the pre-install check until the next scan finds them again. */
    private fun dropAutoCandidates(dropped: List<UpdateStep>) {
        for (step in dropped) {
            if (step.packageName == activity.packageName) {
                if (pendingUpdateApk == step.apkFile) clearPendingSelfUpdate()
            } else {
                pendingExternalUpdates = pendingExternalUpdates.filter { it.apkFile != step.apkFile }
            }
        }
    }

    private fun launchAutoStep(run: AutoRun) {
        val queue = run.queue ?: return endAutoRun(run)
        val step = queue.current ?: return endAutoRun(run)
        AppLog.d(TAG, "Auto-install step ${queue.position}/${queue.total}: ${step.packageName} -> ${step.targetVersionCode}")
        if (step.packageName != activity.packageName) {
            installAutoStep(run, queue, step)
            return
        }
        // Companion installs may have taken minutes: flush again now (off the main thread) and, for
        // General, make sure the update window is still open before the install replaces the process.
        Thread {
            val flushFailed = try {
                PreInstallFlush.runAll()
            } catch (t: Throwable) {
                AppLog.e(TAG, "Pre-install flush threw", t)
                listOf("flush")
            }
            activity.runOnUiThread {
                if (autoRun !== run || run.current != step) return@runOnUiThread
                val inWindow = inWindowProvider()
                val selfUrgency = run.urgencyByPackage[step.packageName] ?: UpdateUrgency.GENERAL
                if (!mayInstallSelfStep(selfUrgency, flushFailed, inWindow)) {
                    AppLog.w(TAG, "Sheet Tracker auto-install postponed (flush failed: $flushFailed, in window: $inWindow)")
                    if (flushFailed.isNotEmpty()) logPostponed(run, listOf(step), flushFailed)
                    autoRetryAfterScan = true
                    endAutoRun(run)
                    return@runOnUiThread
                }
                if (flushFailed.isNotEmpty()) AppLog.w(TAG, "Emergency install continues; flush failed for $flushFailed")
                installAutoStep(run, queue, step)
            }
        }.apply { name = "AutoInstallSelfFlush"; isDaemon = true }.start()
    }

    private fun installAutoStep(run: AutoRun, queue: UpdateAllQueue, step: UpdateStep) {
        // This install replaces the process; the relaunch reads this file to put the user back.
        if (step.packageName == activity.packageName) writeSelfResumeFile()
        val timeout = Runnable {
            if (autoRun === run && run.current == step) {
                // e.g. a confirm dialog left in the background: drop the session so the next run starts clean.
                run.currentSessionId()?.let { abandonAutoSession(it) }
                autoStepFailed(run, step.packageName, "No install result after ${AUTO_STEP_TIMEOUT_MS / 60_000} min")
            }
        }
        run.timeout?.let(mainHandler::removeCallbacks)
        run.timeout = timeout
        mainHandler.postDelayed(timeout, AUTO_STEP_TIMEOUT_MS)
        installApk(
            step.apkFile,
            targetPackage = step.packageName,
            interactive = false,
            onSessionCreated = { sessionId -> run.session = step to sessionId },
            onLaunched = {
                queue.launched = true
                // The ~3 s notice has been shown; the rest of the run continues without blocking the screen.
                hideEmergencyOverlay(run)
            },
            onFailed = { message ->
                if (autoRun === run && run.current == step) autoStepFailed(run, step.packageName, message)
            },
        )
    }

    private fun autoStepSucceeded(run: AutoRun, packageName: String) {
        val queue = run.queue ?: return
        val step = queue.current ?: return
        run.timeout?.let(mainHandler::removeCallbacks)
        logInstallResult(packageName, "success", step.targetVersionCode, run.urgencyByPackage[packageName], null)
        pendingExternalUpdates = pendingExternalUpdates.filter { it.packageName != packageName }
        advanceAutoRun(run, AutoStepResult.SUCCESS, packageName)
    }

    private fun advanceAutoRun(run: AutoRun, result: AutoStepResult, packageName: String) {
        val queue = run.queue ?: return endAutoRun(run)
        val hasNext = queue.position < queue.total
        when (nextAutoStepAfter(result, isSelf = packageName == activity.packageName, hasNext = hasNext)) {
            AutoRunNext.NEXT_STEP -> {
                queue.advance()
                launchAutoStep(run)
            }
            AutoRunNext.END -> {
                endAutoRun(run)
                // After a failure the next regular scan is the retry point; rescanning now would retry at once.
                if (!run.anyFailed) checkForUpdates(checkSelf = true)
            }
        }
    }

    private fun autoStepFailed(run: AutoRun, packageName: String, message: String) {
        val step = run.current
        run.anyFailed = true
        run.timeout?.let(mainHandler::removeCallbacks)
        AppLog.w(TAG, "Auto-install failed for $packageName: $message")
        logInstallResult(packageName, "failed", step?.targetVersionCode, run.urgencyByPackage[packageName], message)
        // The process survived, so no relaunch will consume it; a leftover file must not replay later.
        if (packageName == activity.packageName) clearSelfResumeFile()
        val versionCode = step?.targetVersionCode
        if (versionCode != null) {
            val firstFailure = isFirstAutoFailure(failedAuto[packageName], versionCode)
            failedAuto[packageName] = FailedAutoInstall(versionCode, SystemClock.elapsedRealtime())
            if (firstFailure) {
                Toast.makeText(activity, "Auto-update failed: ${step.label} ($message)", Toast.LENGTH_LONG).show()
            }
        }
        // That version waits UPDATE_RESCAN_INTERVAL_MS before another try; a failed companion app is skipped for this run.
        autoRetryAfterScan = true
        advanceAutoRun(run, AutoStepResult.FAILED, packageName)
    }

    /** Main thread: hides the Emergency overlay for [run] (no-op once another run owns the screen). */
    private fun hideEmergencyOverlay(run: AutoRun) {
        run.overlayCap?.let(mainHandler::removeCallbacks)
        run.overlayCap = null
        if (autoRun === run) emergencyInstalling = false
    }

    /** Ends [run] however it finished: hides the overlay and releases the guard it won. */
    private fun endAutoRun(run: AutoRun) {
        if (autoRun !== run) return
        run.timeout?.let(mainHandler::removeCallbacks)
        run.overlayCap?.let(mainHandler::removeCallbacks)
        run.overlayCap = null
        autoRun = null
        emergencyInstalling = false
        installGuard.finish()
    }

    private fun logInstallResult(packageName: String, result: String, versionCode: Long?, urgency: UpdateUrgency?, error: String?) {
        val line = formatInstallLogLine(Instant.now().toString(), packageName, result, versionCode, urgency, error)
        val appsDir = resolvedUpdatePath?.let { File(it).parentFile }?.takeIf { it.name == FEED_APPS_DIR }
        val tablet = tabletId
        // The feed folder may sit on slow synced storage; keep the write off the main thread.
        Thread { appendInstallLog(appsDir, tablet, line) }.apply { name = "InstallLog"; isDaemon = true }.start()
    }

    /** Abandons a timed-out auto step's session (off the main thread); its late ABORTED result is then ignored. */
    private fun abandonAutoSession(sessionId: Int) {
        InstallSessions.noteAbandoned(sessionId)
        Thread {
            try {
                activity.packageManager.packageInstaller.abandonSession(sessionId)
                AppLog.w(TAG, "Abandoned timed-out install session $sessionId")
            } catch (e: Exception) {
                AppLog.w(TAG, "Could not abandon timed-out session $sessionId: ${e.message}")
            }
        }.apply { name = "AbandonInstallSession"; isDaemon = true }.start()
    }

    /** Makes a General run postponed by a failed pre-install flush visible in the tablet's install log. */
    private fun logPostponed(run: AutoRun, steps: List<UpdateStep>, flushFailed: List<String>) {
        val reason = "pre-install flush failed: ${flushFailed.joinToString()}"
        for (step in steps) {
            logInstallResult(step.packageName, "postponed", step.targetVersionCode, run.urgencyByPackage[step.packageName], reason)
        }
    }

    private fun clearPendingSelfUpdate() {
        pendingUpdateApk = null
        pendingSelfUpdateVersionCode = null
        pendingSelfUrgency = null
    }

    /** Reads `manifest.json` from the `apps` folder holding [packageDir]; empty when absent or unreadable. */
    private fun readFeedManifest(packageDir: File?): Map<String, FeedEntry> {
        val appsDir = packageDir?.parentFile?.takeIf { it.name == FEED_APPS_DIR } ?: return emptyMap()
        return try {
            val file = File(appsDir, FEED_MANIFEST_FILE)
            if (file.isFile) parseFeedManifest(file.readText()) else emptyMap()
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not read feed manifest: ${e.message}")
            emptyMap()
        }
    }

    /** Lowercase hex SHA-256, cached per file fingerprint. An unreadable file yields "" (mismatch, so CORRUPT). */
    private fun sha256Of(file: File): String {
        val fingerprint = ApkArchiveFingerprint.from(file)
        sha256Cache[fingerprint]?.let { return it }
        val hex = computeSha256(file)
        if (hex.isNotEmpty()) sha256Cache[fingerprint] = hex
        return hex
    }

    /** Uncached lowercase hex SHA-256; "" when the file cannot be read (a mismatch, so CORRUPT). */
    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not hash ${file.name}: ${e.message}")
            return ""
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private data class UpdateScanResult(
        val selfUpdateDir: File?,
        val selfApk: File?,
        val externalUpdates: List<ExternalAppUpdate>,
        val selfUrgency: UpdateUrgency? = null,
        /** Self APKs whose SHA-256 contradicts the manifest this scan; a pending one is forgotten. */
        val corruptSelfApks: Set<File> = emptySet(),
    )

    private data class SelfUpdateCandidate(val apk: File?, val urgency: UpdateUrgency?, val corrupt: Set<File>)

    /**
     * Runs the storage walk + APK-archive parsing off the main thread (each foreground triggered a
     * synchronous sweep of getPackageArchiveInfo over every APK — tens of ms each, worse on
     * networked/SD storage), then applies Compose state + any dialog back on the main thread.
     * The boolean return is retained for source compatibility but is always false now (no caller
     * uses it); state changes land asynchronously via applyUpdateScan.
     */
    fun checkForUpdates(checkSelf: Boolean = true): Boolean {
        if (!updateScanGate.tryEnter()) return false
        Thread {
            try {
                val scan = scanForUpdates(checkSelf)
                activity.runOnUiThread { applyUpdateScan(scan, checkSelf) }
            } finally {
                updateScanGate.leave()
            }
        }.apply { name = "UpdateScan"; isDaemon = true }.start()
        return false
    }

    /** Background: directory walks + APK parsing only — no Compose state writes, no dialogs. */
    private fun scanForUpdates(checkSelf: Boolean): UpdateScanResult {
        val selfUpdateDir = findUpdateDirectory()
        val self = if (checkSelf && selfUpdateDir != null) {
            computeSelfUpdateApk(selfUpdateDir, readFeedManifest(selfUpdateDir))
        } else {
            SelfUpdateCandidate(null, null, emptySet())
        }
        val externalUpdates = computeExternalUpdates()
        return UpdateScanResult(selfUpdateDir, self.apk, externalUpdates, self.urgency, self.corrupt)
    }

    /** Main thread: apply the scan results (Compose state + manual-path dialog). */
    private fun applyUpdateScan(scan: UpdateScanResult, checkSelf: Boolean) {
        // Preserve prior behavior: pendingUpdateApk is only ever set by a scan, never cleared,
        // except when the manifest proves the pending file corrupt.
        if (pendingUpdateApk != null && pendingUpdateApk in scan.corruptSelfApks) clearPendingSelfUpdate()
        scan.selfApk?.let { apk ->
            pendingUpdateApk = apk
            pendingSelfUpdateVersionCode = getSelfApkInfo(apk)?.versionCode
            pendingSelfUrgency = scan.selfUrgency
        }
        pendingExternalUpdates = scan.externalUpdates
        // A completed scan is the retry point for a failed or postponed auto run.
        autoRetryAfterScan = false
        if (checkSelf && scan.selfUpdateDir == null) {
            showManualPathDialog()
        }
    }

    fun reinstallLatest() {
        val updateDir = resolvedUpdatePath?.let { File(it) } ?: findUpdateDirectory()
        if (updateDir == null || !updateDir.exists()) {
            Toast.makeText(activity, "Update folder not found", Toast.LENGTH_SHORT).show()
            return
        }

        val apkFiles = UpdateDirectories.apks(updateDir)
        if (apkFiles.isNullOrEmpty()) {
            Toast.makeText(activity, "No APK files found", Toast.LENGTH_SHORT).show()
            return
        }

        var newestApk: File? = null
        var newestVersionCode = -1L
        for (apk in apkFiles) {
            val apkVersion = getApkVersionCode(apk)
            if (apkVersion > newestVersionCode ||
                (apkVersion == newestVersionCode && apkVersion >= 0 &&
                    (newestApk == null || apk.lastModified() > newestApk.lastModified()))
            ) {
                newestVersionCode = apkVersion
                newestApk = apk
            }
        }

        if (newestApk != null) {
            if (refuseWhileAutoRun()) return
            noteManualInstall()
            AppLog.d(TAG, "Reinstalling ${newestApk.name} v$newestVersionCode")
            installApk(newestApk, targetPackage = activity.packageName)
        } else {
            Toast.makeText(activity, "No valid APK found", Toast.LENGTH_SHORT).show()
        }
    }

    /** Package-specific canonical feed, with a legacy fallback during tablet migration. */
    private fun resolveUpdateDir(debug: Boolean, packageName: String, recordResolved: Boolean): File? {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
        val customPath = prefs.getString(PREF_CUSTOM_UPDATE_PATH, null)
        val directory = UpdateDirectories.find(
            Environment.getExternalStorageDirectory(), packageName, debug, customPath
        )
        if (recordResolved) {
            resolvedUpdatePath = directory?.absolutePath
            if (customPath != null && !File(customPath).isDirectory) {
                prefs.edit().remove(PREF_CUSTOM_UPDATE_PATH).apply()
            }
        }
        return directory
    }

    private fun findUpdateDirectory(): File? {
        val isDebug = (activity.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return resolveUpdateDir(isDebug, activity.packageName, recordResolved = true)
    }

    private fun findReleaseUpdateDirectory(packageName: String): File? =
        resolveUpdateDir(debug = false, packageName = packageName, recordResolved = false)

    /**
     * Pure: the newest valid self-update APK in [updateDir] (or null) with its urgency. APKs whose
     * SHA-256 contradicts [manifest] are skipped and reported. No state writes.
     */
    private fun computeSelfUpdateApk(updateDir: File, manifest: Map<String, FeedEntry>): SelfUpdateCandidate {
        if (!updateDir.exists() || !updateDir.isDirectory) return SelfUpdateCandidate(null, null, emptySet())
        val apkFiles = UpdateDirectories.apks(updateDir)
        if (apkFiles.isNullOrEmpty()) return SelfUpdateCandidate(null, null, emptySet())

        val entry = manifest[activity.packageName]
        val currentVersionCode = getCurrentVersionCode()
        val corrupt = mutableSetOf<File>()
        var newestApk: File? = null
        var newestVersionCode = -1L
        for (apk in apkFiles) {
            val apkVersion = getSelfApkInfo(apk)?.versionCode ?: -1L
            if (apkVersion <= currentVersionCode) continue
            if (verifyApk({ sha256Of(apk) }, apkVersion, entry) == ApkVerdict.CORRUPT) {
                AppLog.w(TAG, "Skipping ${apk.name}: SHA-256 does not match manifest")
                corrupt += apk
                continue
            }
            if (apkVersion > newestVersionCode ||
                (apkVersion == newestVersionCode &&
                    (newestApk == null || apk.lastModified() > newestApk.lastModified()))
            ) {
                newestVersionCode = apkVersion
                newestApk = apk
            }
        }
        val urgency = newestApk?.let { classifyUpdate(currentVersionCode, newestVersionCode, entry) }
        return SelfUpdateCandidate(newestApk, urgency, corrupt)
    }

    /** Each external app is scanned only in its own package feed (or the legacy shared folder). */
    private fun computeExternalUpdates(): List<ExternalAppUpdate> {
        val directories = HashMap<String, File?>()
        fun directoryFor(packageName: String) = directories.getOrPut(packageName) { findReleaseUpdateDirectory(packageName) }
        val manifests = HashMap<String, Map<String, FeedEntry>>()
        return findExternalAppUpdates(
            externalApps,
            ::getInstalledVersionCode,
            apkInfosFor = { packageName ->
                val directory = directoryFor(packageName)
                if (directory == null) emptyList()
                else UpdateDirectories.apks(directory).mapNotNull { getApkInfo(it) }
            },
            installedVersionNameFor = ::getInstalledVersionName,
            feedEntryFor = { packageName ->
                val directory = directoryFor(packageName) ?: return@findExternalAppUpdates null
                manifests.getOrPut(directory.parentFile?.absolutePath ?: "") { readFeedManifest(directory) }[packageName]
            },
            sha256Of = ::sha256Of,
        )
    }

    private fun getApkInfo(apkFile: File): ApkInfo? {
        val fingerprint = ApkArchiveFingerprint.from(apkFile)
        apkInfoCache[fingerprint]?.let { return it }

        return try {
            val pInfo = activity.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            if (pInfo != null) {
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
                else {
                    @Suppress("DEPRECATION")
                    pInfo.versionCode.toLong()
                }
                ApkInfo(
                    file = apkFile,
                    packageName = pInfo.packageName,
                    versionCode = code,
                    versionName = pInfo.versionName ?: ""
                ).also { apkInfoCache[fingerprint] = it }
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Error reading APK info for ${apkFile.name}", e)
            null
        }
    }

    private fun getInstalledVersionName(packageName: String): String? = try {
        activity.packageManager.getPackageInfo(packageName, 0).versionName
    } catch (e: Exception) {
        null
    }

    private fun getInstalledVersionCode(packageName: String): Long? {
        return try {
            val pInfo = activity.packageManager.getPackageInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
            else {
                @Suppress("DEPRECATION")
                pInfo.versionCode.toLong()
            }
        } catch (e: PackageManager.NameNotFoundException) {
            -1L
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if package $packageName is installed", e)
            null
        }
    }

    private fun showManualPathDialog() {
        val basePath = "${Environment.getExternalStorageDirectory().absolutePath}/"
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText(basePath)
            setSelection(basePath.length)
            hint = "e.g., ${basePath}Ready Jobs/.appupdates/apps/com.kkc.sheettracker"
        }

        AlertDialog.Builder(activity)
            .setTitle("Update Folder Not Found")
            .setMessage(
                "Could not find the updates folder.\n\n" +
                    "Searched for (based on build type):\n" +
                    "• Ready Jobs/.appupdates/apps/com.kkc.sheettracker\n" +
                    "• Ready Jobs/.Testing_Updates\n" +
                    "• Jobs/.Updates\n\n" +
                    "Please enter the full path to your updates folder:"
            )
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                val enteredPath = input.text.toString().trim()
                if (enteredPath.isNotEmpty()) {
                    val customDir = File(enteredPath)
                    if (customDir.exists() && customDir.isDirectory) {
                        activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
                            .edit().putString(PREF_CUSTOM_UPDATE_PATH, enteredPath).apply()
                        resolvedUpdatePath = enteredPath
                        checkForUpdates(checkSelf = true)
                    } else {
                        Toast.makeText(activity, "Folder not found: $enteredPath", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun getCurrentVersionCode(): Long {
        return try {
            val pInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
            else {
                @Suppress("DEPRECATION")
                pInfo.versionCode.toLong()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting version code", e)
            -1L
        }
    }

    private fun getApkVersionCode(apkFile: File): Long {
        return getSelfApkInfo(apkFile)?.versionCode ?: -1L
    }

    private fun getSelfApkInfo(apkFile: File): ApkInfo? {
        return getApkInfo(apkFile)?.takeIf { it.packageName == activity.packageName }
    }

    /**
     * [onLaunched] runs once the PackageInstaller session is committed or confirmation is launched.
     * [interactive] false (auto-install) never opens the install-permission screen; [onFailed] runs on
     * the main thread when the install cannot start (permission missing, copy or commit error).
     * [onStarted] runs on the main thread once the permission check passed, right before the install
     * work begins. [onSessionCreated] runs on the install worker thread with the session id this
     * install reports under (a new session, or an earlier one of this app still committing the package).
     */
    private fun installApk(
        apkFile: File,
        targetPackage: String? = null,
        interactive: Boolean = true,
        onStarted: () -> Unit = {},
        onSessionCreated: (Int) -> Unit = {},
        onLaunched: () -> Unit = {},
        onFailed: (String) -> Unit = {},
    ) {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            if (!interactive) {
                AppLog.w(TAG, "Unattended install of ${apkFile.name} skipped: install-unknown-apps permission not granted")
                onFailed("Install permission not granted")
                return
            }
            onRequestInstallPermission { installApk(apkFile, targetPackage, interactive, onStarted, onSessionCreated, onLaunched, onFailed) }
            return
        }
        onStarted()
        Thread {
            val packageInstaller = activity.packageManager.packageInstaller
            // An activity recreated mid-install may try the same package again: never run two sessions for it.
            if (targetPackage != null) {
                val existing = try {
                    packageInstaller.mySessions.map { ExistingSession(it.sessionId, it.appPackageName, it.isActive) }
                } catch (e: Exception) {
                    AppLog.w(TAG, "Could not list install sessions: ${e.message}")
                    emptyList()
                }
                val conflict = sessionConflictFor(
                    targetPackage, existing,
                    interactive = interactive,
                    committedByThisProcess = InstallSessions.committedIds(),
                )
                when (conflict) {
                    is SessionConflict.InProgress -> {
                        // Unattended only: wait for the session this process committed instead of starting a second one.
                        AppLog.w(TAG, "Install of $targetPackage already pending in own session ${conflict.sessionId}; waiting for it")
                        onSessionCreated(conflict.sessionId)
                        activity.runOnUiThread { onLaunched() }
                        return@Thread
                    }
                    is SessionConflict.Stale -> conflict.sessionIds.forEach { id ->
                        try {
                            packageInstaller.abandonSession(id)
                            AppLog.w(TAG, "Abandoned leftover install session $id for $targetPackage")
                        } catch (e: Exception) {
                            AppLog.w(TAG, "Failed to abandon leftover session $id: ${e.message}")
                        }
                    }
                    SessionConflict.None -> Unit
                }
            }
            val cacheDir = activity.cacheDir
            // Named per source file (not a fixed "update.apk") so that installing two APKs back
            // to back — e.g. Update All installing Hours Tracker then Sheet Tracker — can't have
            // the second copy clobber the first's cached file before its async install intent
            // has read it.
            val updateApk = File(cacheDir, "update_${apkFile.name}")
            try {
                AppLog.d(TAG, "Preparing update APK: ${apkFile.absolutePath}")
                if (updateApk.exists()) {
                    updateApk.delete()
                }
                apkFile.copyTo(updateApk, overwrite = true)
                AppLog.d(TAG, "Copied update APK to cache: ${updateApk.absolutePath} (size: ${updateApk.length()})")

                val detectedPackage = targetPackage
                    ?: getApkInfo(updateApk)?.packageName
                    ?: activity.packageName

                // Verify the bytes that are actually installed (the cache copy), not only the feed file.
                val copyVersion = getApkInfo(updateApk)?.versionCode
                val entry = readFeedManifest(apkFile.parentFile)[detectedPackage]
                if (copyVersion != null &&
                    verifyApk({ computeSha256(updateApk) }, copyVersion, entry) == ApkVerdict.CORRUPT
                ) {
                    AppLog.w(TAG, "Refusing ${apkFile.name}: cached copy SHA-256 does not match the manifest")
                    updateApk.delete()
                    throw java.io.IOException("APK copy does not match the manifest SHA-256")
                }

                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }

                val sessionId = packageInstaller.createSession(params)
                onSessionCreated(sessionId)
                var committed = false
                val session = packageInstaller.openSession(sessionId)
                try {
                    updateApk.inputStream().use { input ->
                        session.openWrite("package", 0, updateApk.length()).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }

                    val broadcastIntent = Intent(activity, PackageInstallReceiver::class.java).apply {
                        action = PackageInstallReceiver.ACTION_INSTALL_STATUS
                        putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                        putExtra(PackageInstallReceiver.EXTRA_TARGET_PACKAGE_NAME, detectedPackage)
                    }
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val pendingIntent = PendingIntent.getBroadcast(activity, sessionId, broadcastIntent, flags)

                    session.commit(pendingIntent.intentSender)
                    committed = true
                    InstallSessions.noteCommitted(sessionId)
                    AppLog.d(TAG, "Committed PackageInstaller session $sessionId for $detectedPackage")
                } finally {
                    session.close()
                    if (!committed) {
                        try {
                            packageInstaller.abandonSession(sessionId)
                        } catch (e: Exception) {
                            AppLog.w(TAG, "Failed to abandon session $sessionId: ${e.message}")
                        }
                    }
                }

                activity.runOnUiThread { onLaunched() }
            } catch (e: Exception) {
                AppLog.e(TAG, "Install failed", e)
                activity.runOnUiThread {
                    // A self install that never committed keeps the process: drop its resume file.
                    if (targetPackage == activity.packageName) clearSelfResumeFile()
                    if (interactive) {
                        Toast.makeText(activity, "Update failed: ${e.message}", Toast.LENGTH_LONG).show()
                        // An Update All run can't confirm a step that never opened; stop instead of stalling.
                        if (updateAllQueue != null) finishUpdateAll(null)
                    }
                    onFailed(e.message ?: e.javaClass.simpleName)
                }
            }
        }.apply { name = "ApkInstallSession"; isDaemon = true }.start()
    }

}
