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
        assertTrue("clock/zone/boot changes reschedule from now", receiver.contains("scheduleNext(context, includeCurrent = true)"))
        val scheduler = src("com/kkc/sheettracker/update/UpdateWindowScheduler.kt")
        assertTrue("inexact windowed alarm, no exact-alarm permission", scheduler.contains("setWindow(") && !scheduler.contains("setExact"))
        assertTrue(src("com/kkc/sheettracker/KKCApplication.kt").contains("UpdateWindowScheduler.scheduleNext("))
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
