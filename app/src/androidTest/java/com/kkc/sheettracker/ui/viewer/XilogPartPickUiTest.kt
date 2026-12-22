package com.kkc.sheettracker.ui.viewer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.ui.theme.KKCTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Touch and hold on the code view's canvas picks parts without breaking taps or drags. */
class XilogPartPickUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val view = XilogTopView(96f, 48f, "in", emptyList(), 0)
    private val areas = listOf(area(1, 4f), area(2, 52f))
    private var holdEnabled by mutableStateOf(true)
    private val picks = XilogPartPicks().apply { pickable = setOf(1, 2) }
    private val taps = mutableListOf<Int>()
    private val holds = mutableListOf<Int>()

    private fun area(number: Int, left: Float) = XilogPartArea(number, listOf(XilogPoint(left, 4f),
        XilogPoint(left + 40f, 4f), XilogPoint(left + 40f, 44f), XilogPoint(left, 44f)))

    private fun show() = compose.setContent {
        KKCTheme {
            Box(Modifier.size(400.dp, 240.dp)) {
                XilogTopViewCanvas(view, "R010101N.pgm", 0, null, null, true, areas, null,
                    onPartTap = { taps += it },
                    pickedParts = picks.parts,
                    onPartHold = if (holdEnabled) { { holds += it; picks.toggle(it) } } else null,
                ) {}
            }
        }
    }

    private val canvas get() = compose.onNodeWithContentDescription("Top view of CNC toolpaths")

    private fun at(x: Float, y: Float): Offset {
        val size = canvas.fetchSemanticsNode().size
        val margin = with(compose.density) { 16.dp.toPx() }
        val frame = XilogViewport(view.width, view.height, IntSize(size.width, size.height), 1f, Offset.Zero, margin)
        return frame.panelOnScreen.topLeft + Offset(x, y) * frame.scale
    }

    @Test fun holdPicksOnceAndIsNotAlsoATap() {
        show()
        val first = at(20f, 20f)
        val second = at(70f, 20f)
        canvas.performTouchInput { longClick(first) }
        canvas.performTouchInput { longClick(second) }
        compose.runOnIdle {
            assertEquals(listOf(1, 2), holds)
            assertEquals(setOf(1, 2), picks.parts)
            assertEquals(emptyList<Int>(), taps)
        }
        canvas.performTouchInput { click(first) }
        compose.runOnIdle { assertEquals(listOf(1), taps) }
    }

    @Test fun jitterDuringAHoldStillPicksButADragDoesNot() {
        show()
        val part = at(20f, 20f)
        canvas.performTouchInput {
            down(part)
            val nudge = viewConfiguration.touchSlop / 3f
            repeat(12) { moveTo(part + Offset(if (it % 2 == 0) nudge else -nudge, 0f), delayMillis = 60L) }
            up()
        }
        compose.runOnIdle { assertEquals(listOf(1), holds) }
        canvas.performTouchInput {
            down(part)
            moveTo(part + Offset(viewConfiguration.touchSlop * 3f, 0f), delayMillis = 60L)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
            up()
        }
        compose.runOnIdle {
            assertEquals(listOf(1), holds)
            assertEquals(emptyList<Int>(), taps)
        }
    }

    @Test fun holdOnEmptyBoardPicksNothingAndWithoutPickingAHoldIsATap() {
        show()
        val gap = at(48f, 46f)
        val part = at(20f, 20f)
        canvas.performTouchInput { longClick(gap) }
        compose.runOnIdle { holdEnabled = false }
        canvas.performTouchInput { longClick(part) }
        compose.runOnIdle {
            assertEquals(emptyList<Int>(), holds)
            assertEquals(listOf(1), taps)
        }
    }
}
