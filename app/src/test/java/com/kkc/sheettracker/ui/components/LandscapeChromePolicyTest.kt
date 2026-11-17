package com.kkc.sheettracker.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeChromePolicyTest {
    @Test
    fun wideWindowsUseRightNavigationAndTallOrSquareWindowsKeepBottomNavigation() {
        assertTrue(useLandscapeChrome(1_318f, 824f))
        assertTrue(useLandscapeChrome(800f, 600f))
        assertFalse(useLandscapeChrome(824f, 1_318f))
        assertFalse(useLandscapeChrome(600f, 800f))
        assertFalse(useLandscapeChrome(600f, 600f))
    }

    @Test
    fun unmeasuredOrInvalidWindowsDoNotEnterTheLandscapeLayout() {
        listOf(
            0f to 0f,
            800f to 0f,
            0f to 600f,
            800f to -1f,
            -1f to 600f,
            Float.NaN to 600f,
            800f to Float.NaN,
            Float.POSITIVE_INFINITY to 600f,
            800f to Float.POSITIVE_INFINITY
        ).forEach { (width, height) ->
            assertFalse("Invalid window $width x $height must keep default chrome", useLandscapeChrome(width, height))
        }
    }

    @Test
    fun railKeepsThePortraitSlotOrderWithCalcRightBeforeHours() {
        val slots = railSlots(listOf(NavDestination.DASHBOARD, NavDestination.JOBS, NavDestination.HOURS, NavDestination.SUPPLY))
        assertEquals(
            listOf(
                RailSlot.Destination(NavDestination.DASHBOARD),
                RailSlot.Destination(NavDestination.JOBS),
                RailSlot.Calculator,
                RailSlot.Destination(NavDestination.HOURS),
                RailSlot.Destination(NavDestination.SUPPLY)
            ),
            slots
        )
        assertFalse(railSlots(listOf(NavDestination.DASHBOARD, NavDestination.JOBS)).contains(RailSlot.Calculator))
    }

    @Test
    fun railToolCardFollowsThePortraitDecorationPriority() {
        assertEquals("none", railToolCardKind(false, false, false, false, false))
        assertEquals("extended", railToolCardKind(true, true, true, true, true))
        assertEquals("pen", railToolCardKind(false, true, true, true, true))
        assertEquals("search", railToolCardKind(false, false, true, true, true))
        assertEquals("cnc", railToolCardKind(false, false, false, true, true))
        assertEquals("specialty", railToolCardKind(false, false, false, false, true))
    }

    @Test
    fun sideToolsOpenToTheLeftOfTheRightRailInBothLayoutDirections() {
        val provider = SideNavPopupPositionProvider(gapPx = 8)
        listOf(LayoutDirection.Ltr, LayoutDirection.Rtl).forEach { direction ->
            assertEquals(
                IntOffset(352, 250),
                provider.calculatePosition(
                    anchorBounds = IntRect(880, 100, 968, 600),
                    windowSize = IntSize(1_000, 800),
                    layoutDirection = direction,
                    popupContentSize = IntSize(520, 200)
                )
            )
        }
    }

    @Test
    fun sideToolsClampAtWindowEdgesAndRemainAnchoredWhenThePanelIsOversized() {
        val provider = SideNavPopupPositionProvider(gapPx = 8)
        data class Case(val anchor: IntRect, val window: IntSize, val popup: IntSize, val expected: IntOffset)
        listOf(
            Case(IntRect(880, 4, 968, 52), IntSize(1_000, 800), IntSize(520, 200), IntOffset(352, 0)),
            Case(IntRect(880, 748, 968, 796), IntSize(1_000, 800), IntSize(520, 200), IntOffset(352, 600)),
            Case(IntRect(1_280, 100, 1_368, 600), IntSize(1_000, 800), IntSize(520, 200), IntOffset(480, 250)),
            Case(IntRect(260, 180, 348, 580), IntSize(360, 640), IntSize(520, 800), IntOffset.Zero)
        ).forEach { case ->
            assertEquals(
                case.expected,
                provider.calculatePosition(case.anchor, case.window, LayoutDirection.Ltr, case.popup)
            )
        }
    }
}
