package com.kkc.sheettracker.perf

import android.content.Context
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.util.Log
import android.view.Window
import com.kkc.sheettracker.BuildConfig
import com.kkc.sheettracker.data.ViewerInteractionSignal
import com.kkc.sheettracker.ui.components.WebViewBlurGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Field performance watchdog. Every 5 s it samples the process and hands the sample to
 * [PerfEventDetector], which decides what is worth a log file:
 *
 *  - `sustained_start` / `episode_end`: whole-process CPU held high for a minute. Whole process
 *    (every thread, so it can exceed 100%) is what saturates the tablet and it catches work off
 *    the main thread such as the WebView GPU/compositor threads. The log names the hottest
 *    threads (`topThreads`), the main thread's own share (`mainThreadCpuPercent`) and its stack.
 *  - `idle_redraw_start` / `idle_redraw_end`: the app keeps drawing frames (`frames.fps`, plus
 *    `avgGpuMs` on API 31+) while the user does nothing — a compositor or animation loop, caught
 *    even where CPU stays low.
 *  - `main_thread_stall` / `main_thread_stall_detail` / `main_thread_stall_end`: the UI thread
 *    blocked for 2 s+, with a shared stallId and up to four startup/stack/system-pressure samples.
 *  - `memory_growth`: resident memory climbing steadily.
 *
 * Android exposes no GPU utilisation to apps, so GPU cost is inferred from GPU/compositor thread
 * CPU, frame rate and per-frame GPU time rather than a percentage.
 *
 * Runs permanently: sampling costs a few small /proc reads every 5 s, entries are rate limited,
 * and the log store keeps at most [CpuSpikeLogStore.DEFAULT_RETENTION_LIMIT] files per tablet.
 * A 3D pane being touched is legitimately heavy: an open episode is closed with
 * `endReason = viewer_interaction` and detection pauses briefly afterwards.
 */
object CpuSpikeMonitor {
    private const val TAG = "KKC_CPU_SPIKE_MONITOR"
    private const val PREFS_NAME = "kkc_tracker"
    private const val SAMPLE_INTERVAL_MS = 5_000L
    /** Slack so a snow frame right at a sample boundary still counts for that sample. */
    private const val THEME_EFFECTS_GRACE_MS = 500L
    private const val MAIN_STACK_MIN_PERCENT = 25.0
    /** A `topThreads` pool at or above this share marks its threads' stacks `inHotPool`. */
    private const val HOT_POOL_MIN_PERCENT = 10.0
    private const val HOT_STACK_BURST = 3
    private const val HOT_STACK_BURST_GAP_MS = 300L
    private const val MAX_STARTS_PER_HOUR = 12
    private const val BYTES_PER_MB = 1024L * 1024L

    @Volatile
    private var contextSnapshot = CpuSpikeContext()

    @Volatile
    private var installed = false

    @Volatile
    private var foreground = true

    @Volatile
    private var lastInputMs = System.currentTimeMillis()

    @Volatile
    private var lastCpuPercent = 0.0

    private lateinit var appContext: Context
    private lateinit var store: CpuSpikeLogStore
    private val frameStats = FrameWindowStats()
    private val frameCollector = FrameMetricsCollector(frameStats)
    private val limiter = RateLimiter(MAX_STARTS_PER_HOUR)
    private val startupTrace = StartupTrace()
    private var recordedStallId: String? = null
    private var suppressedColdStartStallId: String? = null
    private val processStartUptimeMs: Long? =
        runCatching { android.os.Process.getStartUptimeMillis() }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            appContext = context.applicationContext
            store = CpuSpikeLogStore(pendingDir = File(appContext.filesDir, "cpu_spike_logs/pending"))
            refreshFromPreferences(appContext)
            installed = true
            lastInputMs = System.currentTimeMillis()
            startSampling()
            MainThreadWatchdog(scope, ::recordStall, startupSnapshot = startupTrace::snapshot).start()
        }
    }

    fun beginActivityStartup() = startupTrace.begin(SystemClock.uptimeMillis())

    fun noteStartupStage(stage: String) = startupTrace.mark(stage, SystemClock.uptimeMillis())

    fun finishActivityStartup() = startupTrace.finish(SystemClock.uptimeMillis())

    /** Call from the Activity's start/stop. Idle-redraw detection only applies while foreground. */
    fun setForeground(isForeground: Boolean) {
        foreground = isForeground
    }

    /**
     * Call when work runs with no activity started (e.g. the background update worker in a process
     * the system started). [foreground] starts true for activity launches, so without this a spike
     * from that work would be reported as foreground UI work; the tab/route name the task instead.
     * The next [setForeground] and navigation update (when the activity opens) overwrite both.
     */
    fun noteBackgroundWork(task: String) {
        synchronized(this) {
            if (navBeforeBackgroundWork == null) navBeforeBackgroundWork = contextSnapshot
        }
        foreground = false
        updateNavigationContext(currentTab = "background", currentRoute = task, activeJobFolderName = null)
    }

    /**
     * Puts back the tab/route that [noteBackgroundWork] replaced. The nav host only reports a route when it
     * changes, so a stopped activity reopened on the same screen would otherwise keep the "background" label.
     * [foreground] is left alone: the activity's start/stop owns it. No-op without a matching start.
     */
    fun endBackgroundWork() {
        synchronized(this) {
            val before = navBeforeBackgroundWork ?: return
            navBeforeBackgroundWork = null
            if (contextSnapshot.currentTab == "background") {
                contextSnapshot = contextSnapshot.copy(
                    currentTab = before.currentTab,
                    currentRoute = before.currentRoute,
                    activeJobFolderName = before.activeJobFolderName,
                )
            }
        }
    }

    private var navBeforeBackgroundWork: CpuSpikeContext? = null

    /** Call for every touch/key event so "the user is idle" is known precisely. */
    fun noteUserInput() {
        lastInputMs = System.currentTimeMillis()
    }

    fun attachWindow(window: Window) {
        if (installed) frameCollector.attach(window)
    }

    fun detachWindow() {
        frameCollector.detach()
    }

    fun updateContext(
        tabletId: String? = null,
        workMode: String? = null,
        currentTab: String? = null,
        currentRoute: String? = null,
        activeJobFolderName: String? = null,
        basePath: String? = null,
        employeeName: String? = null
    ) {
        synchronized(this) {
            contextSnapshot = contextSnapshot.copy(
                tabletId = tabletId ?: contextSnapshot.tabletId,
                workMode = workMode ?: contextSnapshot.workMode,
                currentTab = currentTab ?: contextSnapshot.currentTab,
                currentRoute = currentRoute ?: contextSnapshot.currentRoute,
                activeJobFolderName = activeJobFolderName ?: contextSnapshot.activeJobFolderName,
                basePath = basePath ?: contextSnapshot.basePath,
                employeeName = employeeName ?: contextSnapshot.employeeName
            )
        }
    }

    /** Seed identity before the watchdog can report a stall during Activity startup. */
    fun refreshFromPreferences(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        updateContext(
            tabletId = prefs.getString("tablet_id", null),
            basePath = prefs.getString("base_path", null),
            workMode = prefs.getString("work_mode", null),
            employeeName = prefs.getString("employee_name", "") ?: ""
        )
    }

    fun updateNavigationContext(
        currentTab: String,
        currentRoute: String?,
        activeJobFolderName: String?
    ) {
        synchronized(this) {
            contextSnapshot = contextSnapshot.copy(
                currentTab = currentTab,
                currentRoute = currentRoute,
                activeJobFolderName = activeJobFolderName
            )
        }
    }

    fun flushPending(basePath: String) {
        if (!::store.isInitialized) return
        runCatching {
            store.flushPending(File(basePath))
        }.onFailure { error ->
            Log.w(TAG, "Unable to flush pending CPU spike logs", error)
        }
    }

    private fun startSampling() {
        val clkTck = runCatching { Os.sysconf(OsConstants._SC_CLK_TCK) }.getOrDefault(100L)
        val threadSampler = ThreadCpuSampler(clkTck, Os.getpid(), { ThreadCpuSampler.readSelfThreads() })
        val detectorConfig = PerfEventDetector.Config()
        val detector = PerfEventDetector(detectorConfig)
        scope.launch {
            val hotStacks = HotStackAggregator()
            var inCpuEpisode = false
            val mainThread = Looper.getMainLooper().thread
            var prevTicks = -1L
            var prevWallMs = 0L
            while (isActive) {
                delay(SAMPLE_INTERVAL_MS)
                val now = System.currentTimeMillis()
                val ticks = readProcessTicks()
                val threads = threadSampler.sample(now)
                if (ticks == null || threads == null || prevTicks < 0) {
                    prevTicks = ticks ?: prevTicks
                    prevWallMs = now
                    continue
                }
                val wallMs = now - prevWallMs
                val cpuPercent = (ticks - prevTicks) * 1000.0 / clkTck / wallMs * 100.0
                prevTicks = ticks
                prevWallMs = now
                lastCpuPercent = cpuPercent

                val sample = PerfSample(
                    nowMs = now,
                    cpuPercent = cpuPercent,
                    mainThreadCpuPercent = threads.mainThreadCpuPercent,
                    topThreads = threads.topThreads,
                    frames = frameStats.snapshotAndReset(wallMs),
                    rssBytes = readRssBytes(),
                    foreground = foreground,
                    viewerInteracting = ViewerInteractionSignal.isViewerInteracting.value,
                    msSinceUserInput = now - lastInputMs,
                    themeEffectsAnimating = ThemeEffectsSignal.animatedWithin(wallMs + THEME_EFFECTS_GRACE_MS)
                )
                // The detector only reports after a minute of high CPU, by which time most spikes
                // are nearly over, so collect worker stacks from the first high tick onward.
                if (cpuPercent >= detectorConfig.cpuThresholdPercent) {
                    // Pool work (18 DefaultDispatcher workers) moves fast; one snapshot per 5 s tick
                    // saw each stack once. A short burst per high tick gives the counts meaning.
                    val hotNames = threads.topThreads
                        .filter { it.cpuPercent >= HOT_POOL_MIN_PERCENT }
                        .mapTo(HashSet()) { it.name }
                    repeat(HOT_STACK_BURST) { i ->
                        if (i > 0) delay(HOT_STACK_BURST_GAP_MS)
                        runCatching { hotStacks.add(HotStackSource.capture(Thread.currentThread(), mainThread), hotNames) }
                    }
                } else if (!inCpuEpisode) {
                    hotStacks.reset()
                }
                for (event in detector.process(sample)) {
                    val isCpuStart = event.entryType == "sustained_start"
                    val isCpuEnd = event.entryType == "episode_end" && event.detector == "cpu"
                    if (isCpuStart) inCpuEpisode = true
                    val reportStacks = isCpuStart || isCpuEnd
                    record(
                        event,
                        hotStacks.summary().takeIf { reportStacks && it.isNotEmpty() },
                        hotStacks.appFrameSummary().takeIf { reportStacks && it.isNotEmpty() }
                    )
                    if (isCpuEnd) {
                        inCpuEpisode = false
                        hotStacks.reset()
                    }
                }
            }
        }
    }

    private fun record(
        event: PerfEvent,
        hotStacks: List<HotStack>? = null,
        hotAppFrames: List<HotAppFrames>? = null
    ) {
        val s = event.sample
        val isStart = event.entryType.endsWith("_start") || event.entryType == "memory_growth"
        if (isStart && !limiter.tryAcquire(event.entryType, s.nowMs)) return
        val isCpu = event.detector == "cpu"
        val isIdle = event.detector == "idle_redraw"
        val stack = if (event.entryType == "sustained_start" && s.mainThreadCpuPercent >= MAIN_STACK_MIN_PERCENT) {
            captureMainThreadStack()
        } else {
            null
        }
        logEntry(
            CpuSpikeEntry(
                entryType = event.entryType,
                triggerReason = if (isCpu) "sustained" else event.detector,
                cpuPercent = s.cpuPercent,
                peakCpuPercent = event.peakValue.takeIf { isCpu },
                avgCpuPercent = event.avgValue.takeIf { isCpu },
                durationMs = event.durationMs,
                mainThreadCpuPercent = s.mainThreadCpuPercent,
                webViewShowing = WebViewBlurGate.shared.isActive.value,
                endReason = event.endReason,
                foreground = s.foreground,
                viewerInteracting = s.viewerInteracting,
                topThreads = s.topThreads.takeIf { it.isNotEmpty() },
                frames = s.frames,
                peakFps = event.peakValue.takeIf { isIdle },
                avgFps = event.avgValue.takeIf { isIdle },
                rssMb = s.rssBytes?.let { it / BYTES_PER_MB },
                memoryGrowthMb = event.memoryGrowthBytes?.let { it / BYTES_PER_MB },
                thermalStatus = thermalStatus(),
                mainThreadStack = stack,
                hotThreadStacks = hotStacks,
                hotAppFrames = hotAppFrames,
                episodeSamples = event.samples,
                userInputSamples = event.userInputSamples,
                themeEffectsAnimating = s.themeEffectsAnimating,
                msSinceUserInput = s.msSinceUserInput.takeIf { isCpu || isIdle },
                processUptimeMs = processUptimeMs()
            )
        )
    }

    private fun processUptimeMs(): Long? =
        processStartUptimeMs?.let { (SystemClock.uptimeMillis() - it).coerceAtLeast(0) }

    private fun recordStall(stall: MainThreadStall) {
        // Cold-start platform stalls are not logged. Each event re-checks every sample so far:
        // a stall that later shows main-thread I/O is logged from that event on, as a new stall.
        if (isIgnorableColdStartStall(stall.samples)) {
            suppressedColdStartStallId = stall.stallId.takeUnless { stall.ended }
            if (stall.ended) Log.i(TAG, "Cold-start stall not logged: ${stall.blockedMs} ms")
            return
        }
        val promoted = stall.stallId != null && stall.stallId == suppressedColdStartStallId
        if (promoted) suppressedColdStartStallId = null
        val opening = promoted || (!stall.ended && !stall.followUp)
        val type = when {
            stall.ended -> "main_thread_stall_end"
            opening -> "main_thread_stall"
            else -> "main_thread_stall_detail"
        }
        if (opening) {
            if (!limiter.tryAcquire("main_thread_stall", System.currentTimeMillis())) {
                recordedStallId = null
                return
            }
            recordedStallId = stall.stallId
        } else if (stall.stallId != recordedStallId) {
            return
        }
        if (stall.ended) recordedStallId = null
        // Do not make a second system-service Binder call while investigating a Binder wait.
        val binderWait = stall.samples.any { it.waitKind == "binder" || it.waitKind == "accessibility_binder" }
        logEntry(
            CpuSpikeEntry(
                entryType = type,
                triggerReason = "main_thread_stall",
                cpuPercent = lastCpuPercent,
                webViewShowing = WebViewBlurGate.shared.isActive.value,
                foreground = foreground,
                thermalStatus = if (binderWait) null else thermalStatus(),
                blockedMs = stall.blockedMs,
                mainThreadStack = stall.stack.takeIf { it.isNotEmpty() },
                stallId = stall.stallId,
                stallSamples = stall.samples.takeIf { it.isNotEmpty() },
                longestWatchdogTickGapMs = stall.longestWatchdogTickGapMs,
                processUptimeMs = processUptimeMs()
            )
        )
    }

    private fun logEntry(entry: CpuSpikeEntry) {
        if (!::store.isInitialized) return
        val snapshot = contextSnapshot
        runCatching {
            store.recordEntry(
                baseDir = snapshot.basePath?.let(::File),
                context = snapshot,
                environment = CpuSpikeEnvironment(
                    appVersionName = BuildConfig.VERSION_NAME,
                    appVersionCode = BuildConfig.VERSION_CODE,
                    androidRelease = Build.VERSION.RELEASE,
                    androidSdk = Build.VERSION.SDK_INT,
                    manufacturer = Build.MANUFACTURER,
                    model = Build.MODEL
                ),
                entry = entry
            )
        }.onFailure { error ->
            Log.w(TAG, "Unable to write CPU spike log", error)
        }
    }

    /** Whole-process utime+stime in clock ticks, summed over every thread. */
    private fun readProcessTicks(): Long? =
        runCatching { ProcStat.parseCpuTicks(File("/proc/self/stat").readText()) }.getOrNull()

    private fun readRssBytes(): Long? =
        runCatching { ProcStat.parseRssBytes(File("/proc/self/status").readText()) }.getOrNull()

    private fun thermalStatus(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            (appContext.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
        }.getOrNull()
    }
}
