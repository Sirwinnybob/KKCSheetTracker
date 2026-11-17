package com.kkc.sheettracker.perf

/** One live thread's state and top frames at the moment of a snapshot. */
data class ThreadStackSnapshot(val name: String, val runnable: Boolean, val frames: List<String>)

/**
 * A stack that was seen on busy (RUNNABLE) worker threads, with how many snapshots saw it.
 * [threadName] is digit-normalised so pool workers aggregate ("DefaultDispatcher-worker-#").
 * [inHotPool] means the thread belongs to a pool that `topThreads` measured as hot, i.e. its
 * stack is a likely cause rather than a bystander. [appFrames] are the first app frames anywhere
 * in the full stack, which often sit below the truncated [frames] (deep Gson or file I/O calls).
 */
data class HotStack(
    val threadName: String,
    val seen: Int,
    val snapshots: Int,
    val frames: List<String>,
    val inHotPool: Boolean = false,
    val appFrames: List<String>? = null
)

/** The app call chain busy threads were running, counted across snapshots regardless of which
 * library code sat on top. This names the culprit when the library tops vary sample to sample. */
data class HotAppFrames(val seen: Int, val snapshots: Int, val frames: List<String>)

/**
 * Names the code behind a sustained-CPU episode. [PerfEventDetector] only fires after a minute of
 * high CPU, which is after most spikes have already ended, so snapshots are collected from the first
 * high-CPU tick and summarised when the episode is reported. Only RUNNABLE threads are kept, so parked
 * pool workers add nothing; threads that Java reports RUNNABLE while they are blocked in a native wait
 * (message loops, socket reads, FileObserver) are dropped too. The main thread has its own stack
 * capture and is excluded here.
 */
class HotStackAggregator(
    private val maxSnapshots: Int = 72,
    private val framesPerStack: Int = 14,
    private val maxStacks: Int = 6,
    private val appFramesPerChain: Int = 4,
    private val maxAppChains: Int = 5
) {
    private class Bucket(
        val threadName: String,
        val frames: List<String>,
        val appFrames: List<String>,
        var seen: Int = 0,
        var inHotPool: Boolean = false
    )

    private class AppBucket(val frames: List<String>, var seen: Int = 0)

    private val buckets = LinkedHashMap<String, Bucket>()
    private val appBuckets = LinkedHashMap<String, AppBucket>()
    private var snapshots = 0

    val snapshotCount: Int get() = snapshots

    /**
     * @param hotThreadNames `topThreads` names that are hot right now. Those come from
     * /proc comm, which the kernel truncates to 15 characters before digit normalisation.
     */
    fun add(threads: List<ThreadStackSnapshot>, hotThreadNames: Set<String> = emptySet()) {
        if (snapshots >= maxSnapshots) return
        snapshots++
        val seenThisSnapshot = HashSet<String>()
        val appSeenThisSnapshot = HashSet<String>()
        for (thread in threads) {
            if (!thread.runnable || thread.frames.isEmpty()) continue
            if (isIdleNativeWait(thread.frames.first())) continue
            val frames = thread.frames.take(framesPerStack)
            val appFrames = thread.frames.filter { it.startsWith(APP_FRAME_PREFIX) }.take(appFramesPerChain)
            val name = ThreadCpuSampler.normalise(thread.name)
            val hot = commName(thread.name) in hotThreadNames
            val key = name + "\n" + frames.joinToString("\n")
            // Several pool workers on the same stack still count once per snapshot.
            if (seenThisSnapshot.add(key)) {
                val bucket = buckets.getOrPut(key) { Bucket(name, frames, appFrames) }
                bucket.seen++
                if (hot) bucket.inHotPool = true
            }
            if (appFrames.isNotEmpty()) {
                val appKey = appFrames.joinToString("\n")
                if (appSeenThisSnapshot.add(appKey)) appBuckets.getOrPut(appKey) { AppBucket(appFrames) }.seen++
            }
        }
    }

    fun summary(): List<HotStack> = buckets.values
        .sortedWith(compareByDescending<Bucket> { it.inHotPool }.thenByDescending { it.seen })
        .take(maxStacks)
        .map { HotStack(it.threadName, it.seen, snapshots, it.frames, it.inHotPool, it.appFrames.takeIf { a -> a.isNotEmpty() }) }

    fun appFrameSummary(): List<HotAppFrames> = appBuckets.values
        .sortedByDescending { it.seen }
        .take(maxAppChains)
        .map { HotAppFrames(it.seen, snapshots, it.frames) }

    fun reset() {
        buckets.clear()
        appBuckets.clear()
        snapshots = 0
    }

    companion object {
        private const val APP_FRAME_PREFIX = "com.kkc."
        private const val COMM_MAX_CHARS = 15

        /** Top frames of threads that are parked in the kernel, not burning CPU. */
        private val IDLE_NATIVE_TOPS = listOf(
            "android.os.MessageQueue.nativePollOnce(",
            "java.net.SocketInputStream.socketRead0(",
            "java.net.PlainSocketImpl.socketAccept(",
            "android.os.FileObserver\$ObserverThread.observe(",
            "libcore.io.Linux.poll(",
            "libcore.io.Linux.accept(",
            "libcore.io.Linux.recvfrom(",
            "com.android.org.conscrypt.NativeCrypto.SSL_read(",
            "android.os.BinderProxy.transactNative(",
            "java.lang.Thread.sleep(",
            "java.lang.Object.wait(",
            "sun.misc.Unsafe.park(",
            "jdk.internal.misc.Unsafe.park("
        )

        fun isIdleNativeWait(topFrame: String): Boolean = IDLE_NATIVE_TOPS.any { topFrame.startsWith(it) }

        /** The name `topThreads` would use for this Java thread: truncated like /proc comm, then normalised. */
        fun commName(javaThreadName: String): String =
            ThreadCpuSampler.normalise(javaThreadName.take(COMM_MAX_CHARS))
    }
}

/** Live capture for [HotStackAggregator]; kept apart so the aggregation stays plain-JVM testable. */
object HotStackSource {
    /** Every live thread except [exclude] (the caller) and the main thread. */
    fun capture(exclude: Thread, mainThread: Thread?): List<ThreadStackSnapshot> =
        Thread.getAllStackTraces().mapNotNull { (thread, trace) ->
            if (thread === exclude || thread === mainThread) return@mapNotNull null
            ThreadStackSnapshot(
                name = thread.name,
                runnable = thread.state == Thread.State.RUNNABLE,
                frames = trace.map { it.toString() }
            )
        }
}
