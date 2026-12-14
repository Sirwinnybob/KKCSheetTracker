package com.kkc.sheettracker.perf

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HotStackAggregatorTest {

    private fun worker(n: Int, state: Boolean, vararg frames: String) =
        ThreadStackSnapshot("DefaultDispatcher-worker-$n", state, frames.toList())

    @Test
    fun countsEachStackOncePerSnapshotAndMergesPoolWorkers() {
        val agg = HotStackAggregator()
        // Two pool workers on the same stack in one snapshot still count once.
        agg.add(listOf(worker(1, true, "a.Decode.run", "b.Pool"), worker(2, true, "a.Decode.run", "b.Pool")))
        agg.add(listOf(worker(3, true, "a.Decode.run", "b.Pool"), worker(4, true, "c.Read.run")))

        val summary = agg.summary()
        assertEquals(2, summary.size)
        assertEquals("DefaultDispatcher-worker-#", summary[0].threadName)
        assertEquals(listOf("a.Decode.run", "b.Pool"), summary[0].frames)
        assertEquals(2, summary[0].seen)
        assertEquals(2, summary[0].snapshots)
        assertEquals(1, summary[1].seen)
    }

    @Test
    fun ignoresParkedThreadsAndEmptyStacks() {
        val agg = HotStackAggregator()
        agg.add(listOf(worker(1, false, "x.Parked"), worker(2, true)))
        assertTrue(agg.summary().isEmpty())
        assertEquals(1, agg.snapshotCount)
    }

    @Test
    fun capsFramesStacksAndSnapshots() {
        val agg = HotStackAggregator(maxSnapshots = 2, framesPerStack = 3, maxStacks = 1)
        agg.add(listOf(worker(1, true, "f1", "f2", "f3", "f4", "f5"), worker(2, true, "other")))
        agg.add(listOf(worker(1, true, "f1", "f2", "f3", "f9")))
        agg.add(listOf(worker(1, true, "f1", "f2", "f3")))

        assertEquals(2, agg.snapshotCount)
        val summary = agg.summary()
        assertEquals(1, summary.size)
        assertEquals(listOf("f1", "f2", "f3"), summary[0].frames)
        // Truncation merges f4/f5 and f9 variants into one stack; the third snapshot was dropped.
        assertEquals(2, summary[0].seen)
    }

    /**
     * Field logs 2026-11-16/17: threads blocked in native calls report RUNNABLE, so message loops,
     * socket reads and FileObserver filled every slot and the busy pool workers were dropped.
     */
    @Test
    fun skipsThreadsBlockedInNativeWaits() {
        val agg = HotStackAggregator()
        agg.add(
            listOf(
                ThreadStackSnapshot("queued-work-looper", true, listOf("android.os.MessageQueue.nativePollOnce(Native Method)", "android.os.MessageQueue.next(MessageQueue.java:335)")),
                ThreadStackSnapshot("OkHttp http://10.0.0.5:8080/...", true, listOf("java.net.SocketInputStream.socketRead0(Native Method)")),
                ThreadStackSnapshot("FileObserver", true, listOf("android.os.FileObserver\$ObserverThread.observe(Native Method)")),
                ThreadStackSnapshot("NanoHttpd Main Listener", true, listOf("libcore.io.Linux.accept(Native Method)")),
                ThreadStackSnapshot("poller", true, listOf("libcore.io.Linux.poll(Native Method)")),
                worker(1, true, "com.google.gson.stream.JsonReader.peekNumber(JsonReader.java:700)")
            )
        )
        val summary = agg.summary()
        assertEquals(1, summary.size)
        assertEquals("DefaultDispatcher-worker-#", summary[0].threadName)
    }

    @Test
    fun threadsInHotPoolsRankFirst() {
        val agg = HotStackAggregator()
        repeat(3) { agg.add(listOf(ThreadStackSnapshot("pdf-tiles", true, listOf("x.Render.run")))) }
        agg.add(
            listOf(worker(1, true, "y.Scan.run")),
            hotThreadNames = setOf("DefaultDispatch")
        )
        val summary = agg.summary()
        assertEquals("DefaultDispatcher-worker-#", summary[0].threadName)
        assertTrue(summary[0].inHotPool)
        assertEquals(false, summary[1].inHotPool)
    }

    @Test
    fun aggregatesAppFramesAcrossVaryingLibraryStacks() {
        val agg = HotStackAggregator(framesPerStack = 2)
        val app = arrayOf(
            "com.kkc.sheettracker.data.TrackerChangeMonitor.discoverTrackerDirs(TrackerChangeMonitor.kt:249)",
            "com.kkc.sheettracker.data.TrackerChangeMonitor.pollOnce(TrackerChangeMonitor.kt:169)"
        )
        // Different library tops each time, deeper than framesPerStack, same app caller.
        agg.add(listOf(worker(1, true, "java.io.UnixFileSystem.list0(Native Method)", "java.io.File.list(File.java:1)", *app)))
        agg.add(listOf(worker(2, true, "java.io.UnixFileSystem.getBooleanAttributes0(Native Method)", "java.io.File.exists(File.java:2)", *app)))
        agg.add(listOf(worker(3, true, "libcore.io.Linux.open(Native Method)", "java.io.FileInputStream.<init>(FileInputStream.java:3)", *app)))

        val appFrames = agg.appFrameSummary()
        assertEquals(1, appFrames.size)
        assertEquals(3, appFrames[0].seen)
        assertEquals(3, appFrames[0].snapshots)
        assertEquals(app.toList(), appFrames[0].frames)
        // Each per-stack entry also carries its app frames, which sit below the truncated top.
        assertEquals(app.toList(), agg.summary()[0].appFrames)
    }

    @Test
    fun resetClearsEverything() {
        val agg = HotStackAggregator()
        agg.add(listOf(worker(1, true, "a")))
        agg.reset()
        assertEquals(0, agg.snapshotCount)
        assertTrue(agg.summary().isEmpty())
        assertTrue(agg.appFrameSummary().isEmpty())
    }

    @Test
    fun liveCaptureSkipsCallerAndMainAndSeesARunnableThread() {
        val stop = AtomicBoolean(false)
        val started = CountDownLatch(1)
        val busy = Thread({
            started.countDown()
            while (!stop.get()) {
                Math.sqrt(System.nanoTime().toDouble())
            }
        }, "hot-test-busy")
        busy.start()
        try {
            assertTrue("Busy worker did not start", started.await(2, TimeUnit.SECONDS))
            val caller = Thread.currentThread()
            val snapshots = HotStackSource.capture(exclude = caller, mainThread = null)
            assertTrue(snapshots.none { it.name == caller.name })
            assertTrue(snapshots.any { it.name == busy.name && it.runnable && it.frames.isNotEmpty() })
        } finally {
            stop.set(true)
            busy.join(1000)
        }
    }
}
