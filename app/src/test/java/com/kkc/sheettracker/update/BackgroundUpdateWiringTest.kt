package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Source/manifest checks for the background update-window path (AlarmManager/WorkManager can't run on the JVM). */
class BackgroundUpdateWiringTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun src(path: String) = SourceFiles.mainSource(path).readText()

    private fun appFile(relative: String): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            File(dir, "app/$relative").takeIf { it.exists() }?.let { return it }
            File(dir, relative).takeIf { it.exists() }?.let { return it }
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not find $relative")
    }

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test
    fun manifestDeclaresBootPermissionAndWindowReceiver() {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(appFile("src/main/AndroidManifest.xml"))
        val perms = doc.documentElement.children("uses-permission").map { it.getAttributeNS(androidNs, "name") }
        assertTrue("android.permission.RECEIVE_BOOT_COMPLETED" in perms)
        val receivers = doc.documentElement.children("receiver").filter {
            it.getAttributeNS(androidNs, "name").endsWith(".update.UpdateWindowReceiver")
        }
        assertEquals(1, receivers.size)
        assertEquals("false", receivers[0].getAttributeNS(androidNs, "exported"))
        val actions = receivers[0].children("action").map { it.getAttributeNS(androidNs, "name") }
        assertTrue("android.intent.action.BOOT_COMPLETED" in actions)
        assertTrue("android.intent.action.TIME_SET" in actions)
        assertTrue("android.intent.action.TIMEZONE_CHANGED" in actions)
    }

    @Test
    fun alarmReschedulesTheNextWindowThenEnqueues() {
        val receiver = src("com/kkc/sheettracker/update/UpdateWindowReceiver.kt")
        val reschedule = receiver.indexOf("scheduleNext(context, includeCurrent = false)")
        val enqueue = receiver.indexOf("BackgroundSelfUpdateWorker.enqueue(")
        assertTrue("alarm reschedules the next window (never the current one)", reschedule >= 0)
        assertTrue("then starts the worker", enqueue > reschedule)
        assertTrue("clock/zone/boot changes reschedule from now", receiver.contains("UpdateWindowScheduler.scheduleOnProcessStart(context)"))
        val scheduler = src("com/kkc/sheettracker/update/UpdateWindowScheduler.kt")
        assertTrue("inexact windowed alarm, no exact-alarm permission", scheduler.contains("setWindow(") && !scheduler.contains("setExact"))
    }

    @Test
    fun workerNeverRelaunchesAndMarksItsSessionsBackground() {
        val worker = src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt")
        assertTrue(worker.contains("backgroundPreCheck("))
        assertTrue(worker.contains("reopen = false"))
        assertTrue(worker.contains("background = true"))
        assertTrue(worker.contains("interactive = false"))
        assertTrue("flushes before installing", worker.contains("PreInstallFlush.runAll()"))
        assertTrue("re-checks the window right before committing", worker.indexOf("currentUpdateWindowEnd(") in 0 until worker.indexOf("commitSilentInstall("))
        assertTrue("never starts an activity", !worker.contains("startActivity("))
    }

    @Test
    fun backgroundSessionNeverOpensTheConfirmDialog() {
        val receiver = src("com/kkc/sheettracker/update/PackageInstallReceiver.kt")
        val check = receiver.indexOf("EXTRA_BACKGROUND, false")
        val start = receiver.indexOf("context.startActivity(confirmationIntent)")
        assertTrue(check in 0 until start)
        assertTrue("abandons the session instead", receiver.contains("abandonSession("))
    }

    @Test
    fun backgroundResultsNeverReachTheActivityCallback() {
        val receiver = src("com/kkc/sheettracker/update/PackageInstallReceiver.kt")
        val branch = receiver.indexOf("if (background)")
        assertTrue("background results handled before any callback", branch in 0 until receiver.indexOf("callback?."))
        val note = receiver.indexOf("InstallSessions.noteAbandoned(sessionId)")
        assertTrue("abandon is recorded first so its late ABORTED result is ignored", note in 0 until receiver.indexOf("abandonSession("))
        assertTrue("late result of an abandoned background session is not logged again", receiver.contains("InstallSessions.wasAbandoned(sessionId)"))
    }

    @Test
    fun workerSkipsWhereSilentInstallIsImpossible() {
        val worker = src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt")
        val sdk = worker.indexOf("Build.VERSION.SDK_INT < Build.VERSION_CODES.S")
        assertTrue("below Android 12 there is no USER_ACTION_NOT_REQUIRED", sdk in 0 until worker.indexOf("feed.newestCandidate("))
    }

    @Test
    fun clockInNotificationRestartsAfterAnUpdateWithoutRelaunch() {
        val receiver = src("com/kkc/sheettracker/update/AppUpdatedReceiver.kt")
        assertTrue(receiver.contains("shouldRestartClockInAfterUpdate("))
        assertTrue(receiver.contains("ClockInNotificationContract.startOrUpdateService(context)"))
    }

    @Test
    fun workerAndInAppRunsShareOneInstallGuard() {
        val worker = src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt")
        val manager = src("com/kkc/sheettracker/update/UpdateManager.kt")
        assertTrue(manager.contains("private val installGuard = processInstallGuard"))
        assertTrue("worker holds the shared guard", worker.contains("processInstallGuard.tryStart()"))
        assertTrue("and always releases it", worker.contains("finally") && worker.contains("processInstallGuard.finish()"))
        val lastForeground = worker.lastIndexOf("AppForeground.activityStarted")
        val lastInFlight = worker.lastIndexOf("SelfInstallInFlight.active")
        assertTrue("in-flight re-checked next to the last foreground check", lastInFlight > worker.indexOf("currentUpdateWindowEnd(") && lastForeground > worker.indexOf("currentUpdateWindowEnd("))
        val refuse = manager.substring(manager.indexOf("private fun refuseWhileAutoRun()"))
        assertTrue("manual installs refuse while the worker holds the guard", refuse.substring(0, refuse.indexOf("\n    }")).contains("installGuard.held"))
    }

    @Test
    fun processStartArmsTheCurrentWindowOnlyOnce() {
        val app = src("com/kkc/sheettracker/KKCApplication.kt")
        assertTrue(app.contains("UpdateWindowScheduler.scheduleOnProcessStart(this)"))
        assertTrue(src("com/kkc/sheettracker/update/UpdateWindowScheduler.kt").contains("includeCurrentWindowOnStart("))
        assertFalse(
            "the alarm alone does not handle a window (the worker may skip it)",
            src("com/kkc/sheettracker/update/UpdateWindowReceiver.kt").contains("markCurrentWindowHandled(")
        )
        val worker = src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt")
        assertTrue("worker skips a window it already handled", worker.contains("windowHandled = UpdateWindowScheduler.isCurrentWindowHandled(context)"))
        val firstMark = worker.indexOf("markCurrentWindowHandled(")
        assertTrue("marked only once the feed was read", firstMark > worker.indexOf("feed.newestCandidate("))
        assertTrue("and before the commit that replaces the process", worker.lastIndexOf("markCurrentWindowHandled(") < worker.indexOf("commitSilentInstall("))
    }

    @Test
    fun backgroundFailureLogIsKeptAliveAndComplete() {
        val receiver = src("com/kkc/sheettracker/update/PackageInstallReceiver.kt")
        assertTrue("log write survives onReceive returning", receiver.contains("goAsync()") && receiver.contains("pending.finish()"))
        assertTrue(receiver.contains("backgroundResultAction("))
        assertTrue(receiver.contains("versionCodeFromExtra(") && receiver.contains("urgencyFromExtra("))
        val core = src("com/kkc/sheettracker/update/SilentInstall.kt")
        assertTrue(core.contains("PackageInstallReceiver.EXTRA_VERSION_CODE") && core.contains("PackageInstallReceiver.EXTRA_URGENCY"))
        assertTrue(src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt").contains("urgency = urgency"))
    }

    @Test
    fun navbarTapSkipsTheResumeReplay() {
        val activity = src("com/kkc/sheettracker/MainActivity.kt")
        assertTrue(activity.contains("resumeToReplay("))
        assertTrue(activity.contains("KkcNavBarContract.EXTRA_NAV_DESTINATION) == true"))
    }

    @Test
    fun workerLabelsItsCpuAsBackground() {
        val worker = src("com/kkc/sheettracker/update/BackgroundSelfUpdateWorker.kt")
        assertTrue(worker.indexOf("CpuSpikeMonitor.noteBackgroundWork(") in 0 until worker.indexOf("feed.newestCandidate("))
        assertTrue(SourceFiles.mainSource("com/kkc/sheettracker/perf/CpuSpikeMonitor.kt").readText().contains("fun noteBackgroundWork("))
        val doWork = worker.substring(worker.indexOf("override suspend fun doWork()"), worker.indexOf("private fun run("))
        assertTrue("label is undone when the run ends", doWork.contains("CpuSpikeMonitor.endBackgroundWork()"))
    }

    @Test
    fun activityReportsStartedAndStopped() {
        val activity = src("com/kkc/sheettracker/MainActivity.kt")
        assertTrue(activity.contains("AppForeground.activityStarted = true"))
        assertTrue(activity.contains("AppForeground.activityStarted = false"))
    }

    @Test
    fun debugTriggerOnlyInDebugSourceSet() {
        assertTrue(appFile("src/debug/AndroidManifest.xml").readText().contains("DebugUpdateWindowReceiver"))
        assertFalse(appFile("src/main/AndroidManifest.xml").readText().contains("DebugUpdateWindowReceiver"))
    }
}
