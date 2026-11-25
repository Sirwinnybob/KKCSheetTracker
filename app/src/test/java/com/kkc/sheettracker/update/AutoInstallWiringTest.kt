package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-text checks for the General/Emergency auto-install wiring (Activity/PackageInstaller can't run on the JVM). */
class AutoInstallWiringTest {

    private val manager by lazy { SourceFiles.mainSource("com/kkc/sheettracker/update/UpdateManager.kt").readText() }
    private val activity by lazy { SourceFiles.mainSource("com/kkc/sheettracker/MainActivity.kt").readText() }
    private val feed by lazy { SourceFiles.mainSource("com/kkc/sheettracker/update/SelfUpdateFeed.kt").readText() }
    private val silentInstall by lazy { SourceFiles.mainSource("com/kkc/sheettracker/update/SilentInstall.kt").readText() }

    private fun body(source: String, signature: String): String {
        val start = source.indexOf(signature)
        assertTrue("missing `$signature`", start >= 0)
        // Skip the parameter list by paren depth (defaults like `() -> Unit = {}` contain parens and braces).
        var parens = 0
        var close = -1
        for (i in source.indexOf('(', start) until source.length) {
            if (source[i] == '(') parens++
            if (source[i] == ')' && --parens == 0) { close = i; break }
        }
        return block(source, close)
    }

    /** The `{ ... }` block opening at the first brace at or after [from], through its matching brace. */
    private fun block(source: String, from: Int): String {
        assertTrue("anchor not found", from >= 0)
        val open = source.indexOf('{', from)
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return source.substring(open, i + 1)
            }
        }
        error("unbalanced braces after index $from")
    }

    @Test
    fun scanReadsTheFeedManifestVerifiesAndClassifies() {
        assertTrue("reads manifest.json next to the package folders", feed.contains("\"manifest.json\""))
        assertTrue("only an `apps` parent holds the manifest", feed.contains("\"apps\""))
        assertTrue(feed.contains("parseFeedManifest("))
        assertTrue(feed.contains("verifyApk("))
        assertTrue(feed.contains("classifyUpdate("))
        assertTrue("hashes with SHA-256", feed.contains("MessageDigest.getInstance(\"SHA-256\")"))
        assertTrue("corrupt APKs are dropped", feed.contains("ApkVerdict.CORRUPT") && manager.contains("ApkVerdict.CORRUPT"))
        assertTrue("the manager scans through the shared feed", manager.contains("feed.newestCandidate("))
    }

    @Test
    fun unattendedInstallNeverOpensThePermissionScreen() {
        assertTrue(manager.contains("interactive: Boolean = true"))
        val install = body(manager, "private fun installApk(")
        val permissionCheck = install.indexOf("canRequestPackageInstalls()")
        val prompt = install.indexOf("onRequestInstallPermission")
        val skip = install.indexOf("if (!interactive)")
        assertTrue(permissionCheck >= 0 && prompt > permissionCheck)
        assertTrue("non-interactive branch must come before the settings prompt", skip in permissionCheck until prompt)
        assertTrue("non-interactive branch must return", install.substring(skip, prompt).contains("return"))

        val tick = body(manager, "fun autoInstallTick(idle: IdleSnapshot, inWindow: Boolean)")
        assertTrue("tick never calls the settings prompt", !tick.contains("onRequestInstallPermission"))
        assertTrue("tick checks the permission itself", tick.contains("canRequestPackageInstalls()"))
    }

    @Test
    fun tickIsGuardedAndReleasesTheGuard() {
        val tick = body(manager, "fun autoInstallTick(idle: IdleSnapshot, inWindow: Boolean)")
        assertTrue(tick.contains("installGuard.tryStart()"))
        assertTrue("guard released in a finally when no run starts", tick.contains("finally"))
        assertTrue(tick.contains("installGuard.finish()"))
        assertTrue("never alongside a manual Update All run", tick.contains("updateAllQueue != null"))
        assertTrue(tick.contains("batchUrgency("))
        assertTrue("each step gated by its own rule", tick.contains("mayAutoInstallStep("))
        assertTrue("manual Update All refuses while an auto run is active", body(manager, "fun installAll()").contains("refuseWhileAutoRun()"))
        assertTrue(body(manager, "private fun refuseWhileAutoRun()").contains("autoRun == null"))
        assertTrue("manual Update All also takes the guard", body(manager, "fun installAll()").contains("installGuard.tryStart()"))
        assertTrue("the run end releases the guard", body(manager, "private fun endAutoRun(").contains("installGuard.finish()"))
        assertTrue("the run end hides the overlay", body(manager, "private fun endAutoRun(").contains("emergencyInstalling = false"))
    }

    @Test
    fun runFlushesOffMainThenInstallsSilently() {
        assertTrue(manager.contains("PreInstallFlush.runAll()"))
        assertTrue(manager.contains("emergencyInstalling = true"))
        val step = body(manager, "private fun installAutoStep(")
        val write = step.indexOf("writeSelfResumeFile()")
        val install = step.indexOf("installApk(")
        assertTrue("resume file written before the self install", write in 0 until install)
        assertTrue("auto steps install non-interactively", step.contains("interactive = false"))
        val helper = body(manager, "private fun writeSelfResumeFile(")
        assertTrue(helper.contains(".write(ResumeContext.snapshot(BuildConfig.VERSION_CODE.toLong()))"))
        assertTrue("write failure is caught and logged", helper.contains("catch (e: Exception)"))
        assertTrue("process flag raised with the file", helper.contains("SelfInstallInFlight.markStarted()"))
    }

    @Test
    fun manualSelfUpdatesAlsoWriteTheResumeFile() {
        assertTrue(body(manager, "fun installPendingUpdate()").contains("writeSelfResumeFile"))
        val launch = body(manager, "private fun launchCurrentStep()")
        assertTrue("Update All self step writes the resume file", launch.contains("writeSelfResumeFile()") && launch.contains("activity.packageName"))
        val clear = body(manager, "private fun clearSelfResumeFile(")
        assertTrue(clear.contains("ResumeStore.forContext(activity).clear()"))
        assertTrue(clear.contains("SelfInstallInFlight.clear()"))
        val failed = body(manager, "override fun onInstallFailed(")
        assertTrue("a failed manual self install clears the file", failed.contains("clearSelfResumeFile()"))
    }

    @Test
    fun resumeConsumeIsSkippedWhileASelfInstallIsInFlight() {
        val consume = activity.indexOf("ResumeStore.forContext(this).consume(")
        val guard = activity.lastIndexOf("if (!SelfInstallInFlight.active) {", consume)
        assertTrue("consume guarded by the in-flight flag", guard >= 0)
        assertTrue("consume sits inside the guard's block", !activity.substring(guard, consume).contains("\n        }"))
    }

    @Test
    fun installResultsAreMatchedToTheStepsSession() {
        val receiver = SourceFiles.mainSource("com/kkc/sheettracker/update/PackageInstallReceiver.kt").readText()
        assertTrue(receiver.contains("getIntExtra(PackageInstaller.EXTRA_SESSION_ID, NO_SESSION_ID)"))
        assertTrue(receiver.contains("onInstallSuccess(targetPackage, sessionId)"))
        assertTrue(receiver.contains("onInstallFailed(targetPackage, reason, sessionId)"))
        assertTrue(body(manager, "override fun onInstallSuccess(").contains("isResultForCurrentAutoStep("))
        assertTrue(body(manager, "override fun onInstallFailed(").contains("isResultForCurrentAutoStep("))
        assertTrue("the step records its session", body(manager, "private fun installAutoStep(").contains("onSessionCreated = {"))
    }

    @Test
    fun installChecksForAnUnfinishedSessionAndVerifiesTheCachedCopy() {
        assertTrue("the manager installs through the shared core", body(manager, "private fun installApk(").contains("commitSilentInstall("))
        val install = body(silentInstall, "internal fun commitSilentInstall(")
        val sessions = install.indexOf("packageInstaller.mySessions")
        val conflict = install.indexOf("sessionConflictFor(")
        val copy = install.indexOf("apkFile.copyTo(updateApk")
        val verify = install.indexOf("verifyApk(", copy)
        val create = install.indexOf("packageInstaller.createSession(")
        assertTrue("existing sessions checked before a new one", sessions in 0 until create && conflict in 0 until create)
        assertTrue("the cached copy is hashed after the copy and before the session", copy in 0 until verify && verify < create)
        assertTrue(install.contains("computeSha256(updateApk)"))
        assertTrue(
            "only non-interactive installs may adopt, and only sessions this process committed",
            install.contains("interactive = interactive") && install.contains("InstallSessions.committedIds()"),
        )
        val commit = install.indexOf("session.commit(")
        assertTrue("committed ids are recorded", install.indexOf("InstallSessions.noteCommitted(sessionId)", commit) > commit)
    }

    @Test
    fun timedOutAutoStepAbandonsItsSessionAndItsLateResultIsIgnored() {
        val step = body(manager, "private fun installAutoStep(")
        val timeout = step.substring(step.indexOf("val timeout = Runnable"))
        assertTrue("timeout abandons the step's own session", timeout.contains("abandonAutoSession("))
        assertTrue(body(manager, "private fun abandonAutoSession(").contains("InstallSessions.noteAbandoned("))
        assertTrue(body(manager, "private fun abandonAutoSession(").contains("abandonSession("))
        val failed = body(manager, "override fun onInstallFailed(")
        assertTrue("late result of an abandoned session dropped first", failed.indexOf("InstallSessions.wasAbandoned(sessionId)") in 0 until failed.indexOf("val run = autoRun"))
    }

    @Test
    fun preparationIsBoundedAndPostponementsAreLogged() {
        val start = body(manager, "private fun startAutoRun(")
        assertTrue("prepare timeout armed", start.contains("mainHandler.postDelayed(prepareTimeout, AUTO_STEP_TIMEOUT_MS)"))
        assertTrue("prepare timeout ends the run", start.substring(start.indexOf("val prepareTimeout")).contains("endAutoRun(run)"))
        assertTrue(start.contains("prepareOutcome("))
        assertTrue("postponed run logged", start.contains("logPostponed("))
        assertTrue(body(manager, "private fun launchAutoStep(").contains("logPostponed("))
        assertTrue(body(manager, "private fun logPostponed(").contains("\"postponed\""))
    }

    @Test
    fun staleManualUpdateAllIsDroppedByTheTick() {
        val tick = body(manager, "fun autoInstallTick(idle: IdleSnapshot, inWindow: Boolean)")
        val stale = tick.indexOf("isStaleManualRun(")
        val drop = tick.indexOf("finishUpdateAll(null)")
        val gate = tick.indexOf("mayStartAutoRun(")
        assertTrue(stale >= 0 && drop > stale && gate > drop)
        assertTrue("a run waiting to launch its next step on resume is not stale", tick.substring(stale, drop).contains("launchOnResume"))
    }

    @Test
    fun selfStepFlushesAgainAndRechecksWindowRightBeforeInstalling() {
        val launch = body(manager, "private fun launchAutoStep(")
        val flush = launch.indexOf("PreInstallFlush.runAll()")
        val gate = launch.indexOf("mayInstallSelfStep(")
        val install = launch.lastIndexOf("installAutoStep(")
        assertTrue("fresh flush on a worker thread", flush >= 0 && launch.substring(0, flush).contains("Thread {"))
        assertTrue("gate after the flush, install after the gate", flush < gate && gate < install)
        assertTrue("fresh window check", launch.contains("inWindowProvider()"))
        assertTrue("postponed run retries after the next scan", launch.contains("autoRetryAfterScan = true"))
    }

    @Test
    fun activityTickPassesTheWindowAndRescansOnEntry() {
        val tickCall = activity.indexOf("updateManager.autoInstallTick(")
        assertTrue(tickCall >= 0)
        val loop = activity.substring(activity.lastIndexOf("repeatOnLifecycle", tickCall), tickCall)
        assertTrue("window from the schedule", loop.contains("isInUpdateWindow("))
        assertTrue("rescan when a window opens", loop.contains(".entered(") && loop.contains("checkForUpdates(checkSelf = true)"))
    }

    @Test
    fun failedStepAdvancesThroughThePureDecision() {
        val failed = body(manager, "private fun autoStepFailed(")
        assertTrue(failed.contains("autoRetryAfterScan = true"))
        assertTrue("a failed companion app does not end the run by itself", failed.contains("advanceAutoRun(run, AutoStepResult.FAILED"))
        val advance = body(manager, "private fun advanceAutoRun(")
        assertTrue(advance.contains("nextAutoStepAfter("))
        assertTrue("no immediate rescan after a failure", advance.contains("if (!run.anyFailed) checkForUpdates("))
    }

    @Test
    fun failedVersionIsRetriedAtMostOncePerScanIntervalAndToastedOnce() {
        val tick = body(manager, "fun autoInstallTick(idle: IdleSnapshot, inWindow: Boolean)")
        assertTrue("tick skips recently failed versions", tick.contains("shouldRetryAfterFailure(") && tick.contains("UPDATE_RESCAN_INTERVAL_MS"))
        val failed = body(manager, "private fun autoStepFailed(")
        val first = failed.indexOf("isFirstAutoFailure(")
        val record = failed.indexOf("failedAuto[packageName] = FailedAutoInstall(")
        val toast = failed.indexOf("Toast.makeText(")
        assertTrue("first-failure check precedes the record update", first >= 0 && record > first)
        assertTrue("toast guarded by the first-failure check", toast > first && failed.substring(first, toast).contains("if ("))
        assertTrue("success clears the record", body(manager, "override fun onInstallSuccess(").contains("failedAuto.remove(packageName)"))
    }

    @Test
    fun emergencyOverlayEndsAtTheFirstCommittedInstallAndIsCappedAtOneMinute() {
        assertTrue(manager.contains("EMERGENCY_OVERLAY_MAX_MS = 60_000L"))
        val start = body(manager, "private fun startAutoRun(")
        assertTrue("cap scheduled when the overlay goes up", start.contains("mainHandler.postDelayed(cap, EMERGENCY_OVERLAY_MAX_MS)"))
        val step = body(manager, "private fun installAutoStep(")
        val launched = step.indexOf("onLaunched = {")
        assertTrue("first committed install hides the overlay", block(step, launched).contains("hideEmergencyOverlay(run)"))
        assertTrue(body(manager, "private fun hideEmergencyOverlay(").contains("emergencyInstalling = false"))
        assertTrue("run end drops the cap", body(manager, "private fun endAutoRun(").contains("overlayCap"))
    }

    @Test
    fun resumeFileIsConsumedBeforeTheMigrationScreenEarlyReturn() {
        val consume = activity.indexOf("ResumeStore.forContext(this).consume(")
        val migrationReturn = activity.indexOf("if (!migrationReady && !forceViewOnlyMode)")
        assertTrue(consume >= 0 && migrationReturn >= 0)
        assertTrue("a leftover resume.json must not replay on a later launch", consume < migrationReturn)
        assertTrue("consumed exactly once", activity.indexOf("ResumeStore.forContext(this).consume(", consume + 1) < 0)
    }

    @Test
    fun selfInstallFailureClearsTheResumeFileAndLogs() {
        val failed = body(manager, "private fun autoStepFailed(")
        assertTrue(failed.contains("clearSelfResumeFile()"))
        assertTrue(manager.contains("appendInstallLog("))
        assertTrue(manager.contains("formatInstallLogLine("))
    }

    @Test
    fun mainActivityTicksAndDrawsTheOverlayLast() {
        val tick = activity.indexOf("updateManager.autoInstallTick(")
        assertTrue(tick >= 0)
        val loop = block(activity, activity.lastIndexOf("repeatOnLifecycle(Lifecycle.State.STARTED)", tick))
        assertTrue("tick runs in a STARTED loop", loop.contains("while (true)") && loop.contains("updateManager.autoInstallTick("))
        assertTrue(activity.contains("IdleSnapshot("))
        assertTrue(activity.contains("idleActivityTracker.msSinceInteraction()"))
        val overlay = activity.indexOf("if (updateManager.emergencyInstalling) EmergencyUpdateOverlay()")
        assertTrue("overlay rendered when emergencyInstalling", overlay >= 0)
        assertTrue("overlay drawn after every other root element", overlay > activity.indexOf("if (showSyncNotRunningModal)"))
    }

    @Test
    fun emergencyOverlayIsItsOwnNonDismissableFullScreenWindow() {
        val overlay = SourceFiles.mainSource("com/kkc/sheettracker/ui/components/EmergencyUpdateOverlay.kt").readText()
        val propsStart = overlay.indexOf("val emergencyOverlayDialogProperties = DialogProperties(")
        assertTrue(propsStart >= 0)
        val props = overlay.substring(propsStart, overlay.indexOf("\n)", propsStart))
        assertTrue("Back does not dismiss", props.contains("dismissOnBackPress = false"))
        assertTrue("a tap does not dismiss", props.contains("dismissOnClickOutside = false"))
        assertTrue("full screen", props.contains("usePlatformDefaultWidth = false"))
        val body = body(overlay, "fun EmergencyUpdateOverlay()")
        assertTrue("rendered as a dialog window, above already-open dialogs",
            body.contains("Dialog(onDismissRequest = { }, properties = emergencyOverlayDialogProperties)"))
        assertTrue("immersive like the app's other dialogs", body.contains("ImmersiveDialogDecor()"))
        assertTrue("scrim swallows every touch", body.contains("PointerEventPass.Initial") && body.contains("it.consume()"))
    }
}
