package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PreInstallFlushTest {

    @Before
    fun setUp() = PreInstallFlush.clearForTest()

    @After
    fun tearDown() = PreInstallFlush.clearForTest()

    @Test
    fun runAllRunsEveryFlusherEvenIfOneThrows() {
        val ran = mutableListOf<String>()
        PreInstallFlush.register("first") { ran += "first" }
        PreInstallFlush.register("boom") { throw IllegalStateException("disk gone") }
        PreInstallFlush.register("last") { ran += "last" }

        PreInstallFlush.runAll()

        assertEquals(listOf("first", "last"), ran)
    }

    @Test
    fun reRegisteringANameReplacesTheOldHook() {
        val ran = mutableListOf<String>()
        PreInstallFlush.register("store") { ran += "old" }
        PreInstallFlush.register("store") { ran += "new" }

        PreInstallFlush.runAll()

        assertEquals(listOf("new"), ran)
    }

    @Test
    fun unregisterRemovesTheSameRegistration() {
        val ran = mutableListOf<String>()
        val hook: () -> Unit = { ran += "store" }
        PreInstallFlush.register("store", hook)

        PreInstallFlush.unregister("store", hook)
        PreInstallFlush.runAll()

        assertEquals(emptyList<String>(), ran)
    }

    @Test
    fun unregisterOfAReplacedHookKeepsTheNewerRegistration() {
        val ran = mutableListOf<String>()
        val old: () -> Unit = { ran += "old" }
        val new: () -> Unit = { ran += "new" }
        PreInstallFlush.register("store", old)
        PreInstallFlush.register("store", new)

        // The old composition disposes after the new one registered: it must not remove the new hook.
        PreInstallFlush.unregister("store", old)
        PreInstallFlush.runAll()

        assertEquals(listOf("new"), ran)
    }

    @Test
    fun hardwoodsHookIsUnregisteredWhenItsCompositionGoesAway() {
        val nav = SourceFiles.mainSource("com/kkc/sheettracker/navigation/NavGraph.kt").readText()
        val effect = nav.indexOf("DisposableEffect(hardwoodsFlush)")
        assertTrue("hook registered in a DisposableEffect keyed on the hook", effect >= 0)
        val window = nav.substring(effect, nav.indexOf("onDispose", effect) + 120)
        assertTrue(window.contains("PreInstallFlush.register(\"hardwoods-progress\", hardwoodsFlush)"))
        assertTrue(window.contains("PreInstallFlush.unregister(\"hardwoods-progress\", hardwoodsFlush)"))
    }

    @Test
    fun awaitOrThrowThrowsOnTimeoutSoRunAllReportsTheHook() {
        val release = CountDownLatch(1)
        val stuck = Dispatchers.IO.limitedParallelism(1)
        try {
            PreInstallFlush.register("slow") {
                awaitOrThrow("slow work", 100L) {
                    withContext(stuck) { release.await() }
                }
            }
            assertEquals(listOf("slow"), PreInstallFlush.runAll())
        } finally {
            release.countDown()
        }
    }

    @Test
    fun awaitOrThrowReturnsWhenWorkFinishes() {
        PreInstallFlush.register("fast") {
            awaitOrThrow("fast work", 2_000L) { withContext(Dispatchers.IO) { } }
        }
        assertTrue(PreInstallFlush.runAll().isEmpty())
    }

    @Test
    fun runAllReturnsFailedNames() {
        PreInstallFlush.register("ok") { }
        PreInstallFlush.register("bad-one") { throw RuntimeException("x") }
        PreInstallFlush.register("bad-two") { throw RuntimeException("y") }

        assertEquals(listOf("bad-one", "bad-two"), PreInstallFlush.runAll())
        PreInstallFlush.clearForTest()
        PreInstallFlush.register("ok") { }
        assertTrue(PreInstallFlush.runAll().isEmpty())
    }
}
