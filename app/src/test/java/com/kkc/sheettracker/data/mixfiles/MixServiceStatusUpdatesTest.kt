package com.kkc.sheettracker.data.mixfiles

import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.cnc.MACHINE_POLL_INTERVAL_MS
import com.kkc.sheettracker.data.cnc.MixServiceStatus
import com.kkc.sheettracker.data.cnc.machineAccess
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MixServiceStatusUpdatesTest {
    @Test
    fun blueRecoversEditingAfterSleepAndMaestroStartupWhileScreenStaysOpen() = runTest {
        val blue = CncMachines.scmNew
        val ready = MixServiceStatus(machineId = blue.id, capabilities = setOf("MIX_FILES", "SECOND_PASS"))
        var response: MixServiceStatus? = ready
        val accessUpdates = mutableListOf<Boolean>()
        backgroundScope.launch {
            observeMixServiceStatus(blue) { response }.collect {
                val access = machineAccess(blue, it)
                accessUpdates += access.mixFiles
                assertEquals(access.mixFiles, access.secondPass)
            }
        }
        runCurrent()
        assertTrue(accessUpdates.last())

        response = null
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS)
        runCurrent()
        assertFalse(accessUpdates.last())

        response = ready.copy(readOnly = true)
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS * 11)
        runCurrent()
        assertFalse(accessUpdates.last())

        response = ready.copy(machineId = CncMachines.scm.id)
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS)
        runCurrent()
        assertFalse(accessUpdates.last())

        response = ready
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS)
        runCurrent()
        assertTrue(accessUpdates.last())
    }

    @Test
    fun blueRetriesAStalledRequestAndStopsWhenCollectionEnds() = runTest {
        val blue = CncMachines.scmNew
        val ready = MixServiceStatus(machineId = blue.id)
        val responses = mutableListOf<MixServiceStatus?>()
        var requests = 0
        val observer = backgroundScope.launch {
            observeMixServiceStatus(blue) {
                if (++requests == 1) awaitCancellation() else ready
            }.collect { responses += it }
        }
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS)
        runCurrent()
        assertEquals(listOf<MixServiceStatus?>(null), responses)
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS)
        runCurrent()
        assertEquals(listOf(null, ready), responses)

        observer.cancelAndJoin()
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS * 3)
        assertEquals(2, requests)
    }

    @Test
    fun redStatusIsReadOncePerCollection() = runTest {
        var reads = 0
        backgroundScope.launch {
            observeMixServiceStatus(CncMachines.scm) {
                reads++
                MixServiceStatus()
            }.collect {}
        }
        advanceTimeBy(MACHINE_POLL_INTERVAL_MS * 3)
        assertEquals(1, reads)
    }
}
