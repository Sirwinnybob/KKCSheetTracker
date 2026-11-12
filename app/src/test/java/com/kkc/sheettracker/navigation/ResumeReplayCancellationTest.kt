package com.kkc.sheettracker.navigation

import com.kkc.sheettracker.ui.components.NavDestination
import com.kkc.sheettracker.update.ResumeRequests
import com.kkc.sheettracker.update.ResumeSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Behavioral guard for the post-update replay: [ResumeRequests.take] nulls the pending flow, and a
 * replay that suspends (job-folder IO check, NavHost graph wait) must survive that.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ResumeReplayCancellationTest {
    private val visible = listOf(NavDestination.JOBS, NavDestination.TIMECARD, NavDestination.SUPPLY)

    @Before
    fun clear() { ResumeRequests.take() }

    @After
    fun clearAfter() { ResumeRequests.take() }

    @Test
    fun replayThatSuspendsCompletesEvenThoughTakeClearedPending() = runTest {
        var finished = false
        var replayedTab: TopLevelTab? = null
        ResumeRequests.post(ResumeSnapshot(1L, "jobs", "job/612"))

        backgroundScope.launch {
            collectResumeRequests({ visible }) { tab, _ ->
                replayedTab = tab
                delay(1_000)
                finished = true
            }
        }
        runCurrent()
        assertNull("take() claimed the snapshot", ResumeRequests.pending.value)
        assertFalse("replay is still suspended", finished)

        advanceTimeBy(1_001)
        runCurrent()
        assertTrue("replay must not be cancelled when pending goes back to null", finished)
        assertEquals(TopLevelTab.JOBS, replayedTab)
    }

    @Test
    fun requestPostedWhileNoHostIsCollectingIsConsumedWhenOneArrives() = runTest {
        var route: String? = null
        ResumeRequests.post(ResumeSnapshot(1L, "supply", "supply"))
        runCurrent()
        assertTrue("nothing consumed without a host", ResumeRequests.pending.value != null)

        backgroundScope.launch {
            collectResumeRequests({ visible }) { _, r -> route = r }
        }
        runCurrent()
        assertEquals("supply", route)
        assertNull(ResumeRequests.pending.value)
    }

    @Test
    fun requestPostedAfterAReplayFinishedIsReplayedToo() = runTest {
        val routes = mutableListOf<String>()
        backgroundScope.launch {
            collectResumeRequests({ visible }) { _, r -> delay(10); routes += r }
        }
        runCurrent()
        ResumeRequests.post(ResumeSnapshot(1L, "supply", "first"))
        runCurrent(); advanceTimeBy(11); runCurrent()
        ResumeRequests.post(ResumeSnapshot(1L, "jobs", "second"))
        runCurrent(); advanceTimeBy(11); runCurrent()
        assertEquals(listOf("first", "second"), routes)
    }

    @Test
    fun skippedTabIsNotReplayed() = runTest {
        var called = false
        ResumeRequests.post(ResumeSnapshot(1L, "dashboard", "dashboard")) // hidden in [visible]
        backgroundScope.launch {
            collectResumeRequests({ visible }) { _, _ -> called = true }
        }
        runCurrent()
        assertFalse(called)
        assertNull("snapshot is still consumed", ResumeRequests.pending.value)
    }

    /**
     * Characterization of the bug being guarded (test-only copy of the old key-on-pending shape):
     * keeps the harness honest, so the passing tests above are meaningful.
     */
    @Test
    fun oldKeyOnPendingShapeLosesTheReplay() = runTest {
        var finished = false
        ResumeRequests.post(ResumeSnapshot(1L, "jobs", "job/612"))
        backgroundScope.launch {
            ResumeRequests.pending.collectLatest { pending ->
                if (pending == null) return@collectLatest
                val snapshot = ResumeRequests.take() ?: return@collectLatest
                resolveResumeTab(snapshot, visible) ?: return@collectLatest
                delay(1_000)
                finished = true
            }
        }
        runCurrent(); advanceTimeBy(1_001); runCurrent()
        assertFalse("old shape: replay cancelled when pending became null", finished)
    }
}
