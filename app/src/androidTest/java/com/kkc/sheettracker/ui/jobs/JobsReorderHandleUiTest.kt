package com.kkc.sheettracker.ui.jobs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

class JobsReorderHandleUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun swipeFromHandleScrollsWithoutStartingAReorder() {
        showList()
        handle().performTouchInput {
            swipe(center, center - Offset(0f, 95f), durationMillis = 180)
        }
        compose.runOnIdle {
            assertEquals(0, stopped)
            assertTrue(scrolled())
        }
    }

    @Test
    fun dragStartsAfter300MillisecondHold() {
        showList()
        val handle = handle()
        handle.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(330)
        handle.performTouchInput {
            advanceEventTime(330)
            moveBy(Offset(0f, 24f))
            up()
        }
        compose.runOnIdle {
            assertEquals(1, stopped)
        }
    }

    private var stopped = 0
    private lateinit var scrolled: () -> Boolean

    private fun showList() {
        compose.setContent {
            MaterialTheme {
                val lazyList = rememberLazyListState()
                scrolled = { lazyList.firstVisibleItemIndex > 0 || lazyList.firstVisibleItemScrollOffset > 0 }
                val reorder = rememberReorderableLazyListState(lazyList) { _, _ -> }
                LazyColumn(Modifier.height(280.dp), state = lazyList) {
                    items((0..15).toList(), key = { it }) { item ->
                        ReorderableItem(reorder, key = item) {
                            Box(Modifier.height(68.dp)) {
                                JobsReorderHandle(jobsDragModifier { stopped++ })
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handle() = compose.onAllNodesWithContentDescription("Reorder")[2]
}
