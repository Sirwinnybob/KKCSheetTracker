package com.kkc.sheettracker.perf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cold-start main-thread stalls the app cannot fix (Android's accessibility service answering
 * late, an accessibility service crawling the first Compose tree, first composition on a slow
 * tablet) are not reported. Stalls where the main thread does I/O stay reported, because those
 * have been real app bugs (TrackerChangeMonitor.start file walk, theme file read in onCreate).
 */
class ColdStartStallFilterTest {
    private val processStart = 10_000L

    private val accessibilityBinder = listOf(
        "android.os.BinderProxy.transactNative(BinderProxy.java:-2)",
        "android.view.accessibility.IAccessibilityManager\$Stub\$Proxy.addClient(IAccessibilityManager.java:1454)",
        "android.view.accessibility.AccessibilityManager.getInstance(AccessibilityManager.java:732)",
        "com.kkc.sheettracker.MainActivity.onCreate(MainActivity.kt:140)"
    )
    private val composition = listOf(
        "androidx.compose.ui.platform.AndroidComposeViewAccessibilityDelegateCompat.createNodeInfo(AndroidComposeViewAccessibilityDelegateCompat.android.kt:561)",
        "com.kkc.sheettracker.navigation.NavGraphKt.AppNavigation(NavGraph.kt:631)"
    )
    private val fileWalk = listOf(
        "java.io.UnixFileSystem.list(Native Method)",
        "java.io.File.listFiles(File.java:1200)",
        "com.kkc.sheettracker.data.TrackerChangeMonitor.discoverTrackerDirs(TrackerChangeMonitor.kt:230)",
        "com.kkc.sheettracker.MainActivity.onStart(MainActivity.kt:600)"
    )
    private val themeRead = listOf(
        "libcore.io.IoBridge.read(IoBridge.java:-2)",
        "java.io.FileInputStream.read(FileInputStream.java:313)",
        "com.kkc.sheettracker.ui.theme.KKCThemeRepository.parseThemeFile(KKCThemeRepository.kt:88)"
    )

    private fun startup(startedAt: Long, elapsedMs: Long, completed: Boolean, launchIndex: Int = 1) = StartupSnapshot(
        startedAtUptimeMs = startedAt,
        elapsedMs = elapsedMs,
        latestStage = if (completed) "first_pre_draw" else "edge_to_edge_setup",
        completed = completed,
        stages = emptyList(),
        launchIndex = launchIndex
    )

    private fun sample(uptimeMs: Long, blockedMs: Long, stack: List<String>, startup: StartupSnapshot?) =
        MainThreadStallSample(uptimeMs, blockedMs, "RUNNABLE", classifyStallWait(stack, "RUNNABLE"), stack, startup)

    private fun ignorable(vararg samples: MainThreadStallSample) = isIgnorableColdStartStall(samples.toList())

    @Test
    fun accessibilityBinderWaitBeforeFirstFrameIsIgnored() {
        // SM-T738U-4019 11-16: 16 s in AccessibilityManager.addClient at MainActivity.onCreate.
        val launch = startup(startedAt = processStart + 400, elapsedMs = 2_000, completed = false)
        assertTrue(ignorable(sample(processStart + 2_400, 2_000, accessibilityBinder, launch)))
    }

    @Test
    fun firstCompositionShortlyAfterFirstFrameIsIgnored() {
        // SM-T738U-4019 11-16: a11y crawl of the first dashboard 2.7 s after first_pre_draw.
        val launched = startup(startedAt = processStart + 400, elapsedMs = 14_000, completed = true)
        val stallStart = processStart + 400 + 14_000 + 2_700
        assertTrue(ignorable(sample(stallStart + 2_000, 2_000, composition, launched)))
    }

    @Test
    fun stallWellAfterStartupIsReported() {
        val launched = startup(startedAt = processStart + 400, elapsedMs = 3_000, completed = true)
        val stallStart = processStart + 400 + 3_000 + COLD_START_GRACE_MS + 1
        assertFalse(ignorable(sample(stallStart + 2_000, 2_000, composition, launched)))
    }

    @Test
    fun activityRecreatedInTheSameProcessIsReported() {
        // A rotation or theme change rebuilds the Activity in a warm process: not a cold start.
        val recreate = startup(startedAt = processStart + 60_000, elapsedMs = 2_000, completed = false, launchIndex = 2)
        assertFalse(ignorable(sample(recreate.startedAtUptimeMs + 2_000, 2_000, composition, recreate)))
    }

    @Test
    fun firstLaunchLongAfterAReceiverStartedTheProcessIsStillIgnored() {
        // Boot receiver or clock-in service started the process an hour before the app was opened.
        val firstLaunch = startup(startedAt = processStart + 3_600_000, elapsedMs = 2_000, completed = false)
        assertTrue(ignorable(sample(firstLaunch.startedAtUptimeMs + 2_000, 2_000, accessibilityBinder, firstLaunch)))
    }

    @Test
    fun startupTraceNumbersEachActivityLaunch() {
        val trace = StartupTrace()
        trace.begin(100)
        assertEquals(1, trace.snapshot(200)!!.launchIndex)
        trace.begin(5_000)
        assertEquals(2, trace.snapshot(5_100)!!.launchIndex)
    }

    @Test
    fun coldStartStallDoingFileIoIsReported() {
        val launch = startup(startedAt = processStart + 400, elapsedMs = 2_000, completed = false)
        assertFalse(ignorable(sample(processStart + 2_400, 2_000, fileWalk, launch)))
        assertFalse(ignorable(sample(processStart + 2_400, 2_000, themeRead, launch)))
    }

    @Test
    fun ioSeenInAnyLaterSampleKeepsTheStall() {
        val launch = startup(startedAt = processStart + 400, elapsedMs = 2_000, completed = false)
        assertFalse(
            ignorable(
                sample(processStart + 2_400, 2_000, accessibilityBinder, launch),
                sample(processStart + 3_400, 3_000, themeRead, launch)
            )
        )
    }

    @Test
    fun stallWithoutStartupInformationIsReported() {
        assertFalse(ignorable(sample(processStart + 2_400, 2_000, accessibilityBinder, startup = null)))
        assertFalse(isIgnorableColdStartStall(emptyList()))
    }
}
