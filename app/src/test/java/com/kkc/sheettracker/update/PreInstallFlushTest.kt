package com.kkc.sheettracker.update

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
