package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.models.SheetStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LandscapeChromeUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun portraitNavigationRemainsHorizontalAtTheBottomAndKeepsItsCallbacks() {
        val visits = mutableListOf<NavDestination>()
        var calculatorTaps = 0
        compose.setContent {
            RailFixture(landscape = false, onNavigate = { visits += it }, onCalculator = { calculatorTaps++ })
        }

        val descriptions = listOf("Dashboard", "Jobs", "Calculator", "Hours", "Timeclock", "Supply", "Library")
        val bounds = descriptions.map { description ->
            compose.onNodeWithContentDescription(description, useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        val viewport = compose.onNodeWithTag("rail-viewport").fetchSemanticsNode().boundsInRoot
        bounds.forEach { icon ->
            assertEquals("Portrait destination icons must remain on one horizontal row", bounds.first().top, icon.top, 1f)
            assertTrue("Portrait destination icons must remain in the bottom half", icon.top > viewport.center.y)
        }
        bounds.zipWithNext().forEach { (before, after) ->
            assertTrue("Portrait destinations must retain their horizontal order", before.right <= after.left)
        }
        listOf("Dashboard", "Jobs", "Calc", "Hours", "Timeclock", "Supply", "Library").forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        descriptions.forEach { description -> compose.onNodeWithContentDescription(description).performClick() }
        compose.runOnIdle {
            assertEquals(railDestinations, visits)
            assertEquals(1, calculatorTaps)
        }
    }

    @Test
    fun rightRailKeepsDestinationOrderBadgesAndCallbacks() {
        val visits = mutableListOf<NavDestination>()
        var calculatorTaps = 0
        compose.setContent {
            RailFixture(onNavigate = { visits += it }, onCalculator = { calculatorTaps++ })
        }

        val expectedOrder = listOf("Dashboard", "Jobs", "Calc", "Hours", "Timeclock", "Supply", "Library")
        val bounds = expectedOrder.map { label ->
            compose.onNodeWithText(label)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .fetchSemanticsNode().boundsInRoot
        }
        bounds.zipWithNext().forEach { (above, below) ->
            assertTrue("Rail destinations must retain their current order", above.bottom <= below.top)
        }
        val viewport = compose.onNodeWithTag("rail-viewport").fetchSemanticsNode().boundsInRoot
        assertTrue("Landscape rail must sit on the right of the content", bounds.first().left > viewport.center.x)
        compose.onNode(hasText("Supply") and hasText("7")).assertIsDisplayed()
        compose.onNode(hasText("Library") and hasText("3")).assertIsDisplayed()

        expectedOrder.forEach { label -> compose.onNodeWithText(label).performClick() }

        compose.runOnIdle {
            assertEquals(railDestinations, visits)
            assertEquals(1, calculatorTaps)
        }
    }

    @Test
    fun landscapeNavIconsStayFixedWhenToolsOrMinimizedStateChange() {
        val toolMode = mutableStateOf("none")
        val minimized = mutableStateOf(false)
        val visits = mutableListOf<NavDestination>()
        var calculatorTaps = 0
        compose.setContent {
            RailFixture(
                onNavigate = { visits += it },
                onCalculator = { calculatorTaps++ },
                minimized = minimized.value,
                searchDecoration = if (toolMode.value == "search") NavBarSearchDecoration(
                    searchTextValue = TextFieldValue("644"),
                    onSearchTextChange = {},
                    onGo = {},
                    isPartsEnabled = false,
                    onParts = {},
                    contextLine = "Search jobs",
                    showParts = false
                ) else null,
                penDecoration = if (toolMode.value == "pen") NavBarPenDecoration {
                    Button(onClick = {}) { Text("Clear ink") }
                } else null,
                extendedControls = if (toolMode.value == "extended") {
                    { Button(onClick = {}) { Text("Markup options") } }
                } else null
            )
        }

        val descriptions = listOf("Dashboard", "Jobs", "Calculator", "Hours", "Timeclock", "Supply", "Library")
        fun iconBounds() = descriptions.associateWith { description ->
            compose.onNodeWithContentDescription(description, useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        val original = iconBounds()
        val variants = listOf(
            "search" to false, "pen" to false, "extended" to false, "none" to false,
            "none" to true, "search" to true, "pen" to true, "extended" to true,
            "none" to false
        )
        variants.forEach { (tools, isMinimized) ->
            compose.runOnIdle {
                toolMode.value = tools
                minimized.value = isMinimized
            }
            val current = iconBounds()
            descriptions.forEach { description ->
                val expected = original.getValue(description)
                val actual = current.getValue(description)
                val context = "$description with tools=$tools minimized=$isMinimized"
                assertEquals("$context must keep its horizontal position", expected.left, actual.left, 1f)
                assertEquals("$context must keep its vertical position", expected.top, actual.top, 1f)
            }
            descriptions.forEach { description ->
                compose.onNodeWithContentDescription(description).performClick()
            }
        }
        compose.runOnIdle {
            assertEquals(List(variants.size) { railDestinations }.flatten(), visits)
            assertEquals(variants.size, calculatorTaps)
        }

        // Settled bounds can hide a temporary recentering while decoration/label animations run.
        compose.mainClock.autoAdvance = false
        try {
            listOf("search", "pen").forEach { tools ->
                compose.runOnIdle { toolMode.value = tools }
                var elapsed = 0L
                listOf(16L, 80L, 240L, 480L).forEach { sampleTime ->
                    compose.mainClock.advanceTimeBy(sampleTime - elapsed)
                    elapsed = sampleTime
                    val current = iconBounds()
                    descriptions.forEach { description ->
                        val expected = original.getValue(description)
                        val actual = current.getValue(description)
                        val context = "$description during $tools transition at ${sampleTime}ms"
                        assertEquals("$context must keep its horizontal position", expected.left, actual.left, 1f)
                        assertEquals("$context must keep its vertical position", expected.top, actual.top, 1f)
                    }
                }
            }
        } finally {
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
    }

    @Test
    fun railSearchPanelEditsTheLiveQueryAndInvokesGo() {
        val query = mutableStateOf(TextFieldValue(""))
        var submitted = ""
        var goTaps = 0
        compose.setContent {
            RailFixture(
                searchDecoration = NavBarSearchDecoration(
                    searchTextValue = query.value,
                    onSearchTextChange = { query.value = it },
                    onGo = { submitted = query.value.text; goTaps++ },
                    isPartsEnabled = false,
                    onParts = {},
                    contextLine = "Find a job by number",
                    placeholder = "Find job",
                    showParts = false
                )
            )
        }

        // The tool card is always open beside the rail; no toggle to find it behind.
        compose.onNodeWithText("Find a job by number").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("644")
        compose.onNodeWithText("Go").performClick()

        compose.runOnIdle {
            assertEquals("644", query.value.text)
            assertEquals("644", submitted)
            assertEquals(1, goTaps)
        }
    }

    @Test
    fun penToolsPanelUsesTheViewersOriginalToolbarCallback() {
        var clearTaps = 0
        compose.setContent {
            RailFixture(penDecoration = NavBarPenDecoration {
                Button(onClick = { clearTaps++ }) { Text("Clear ink") }
            })
        }

        compose.onNodeWithText("Clear ink").assertIsDisplayed().performClick()

        compose.runOnIdle { assertEquals(1, clearTaps) }
    }

    @Test
    fun renestedSheetKeepsUndoAvailableInPortrait() {
        verifyRenestedSheetControls(landscape = false)
    }

    @Test
    fun renestedSheetKeepsUndoAvailableInLandscape() {
        verifyRenestedSheetControls(landscape = true)
    }

    private fun verifyRenestedSheetControls(landscape: Boolean) {
        val status = mutableStateOf(SheetStatus.RE_NESTED)
        var undoTaps = 0
        compose.setContent {
            RailFixture(
                landscape = landscape,
                cncDecoration = NavBarCncDecoration(
                    currentPage = 2,
                    totalPages = 3,
                    sheetStatus = status.value,
                    onPrevPage = {},
                    onNextPage = {},
                    onOpenToc = {},
                    onToggleSkip = {},
                    onToggleComplete = {},
                    onOpenSearch = {},
                    onToggleRenested = {
                        undoTaps++
                        status.value = SheetStatus.COMPLETE
                    },
                    cncSwitch = NavBarCncSwitch(
                        machineNames = listOf("Red SCM", "Blue SCM"),
                        currentMachineName = "Red SCM",
                        targetMachineName = "Blue SCM",
                        targetRunning = false,
                        onSwitch = {}
                    ),
                    pendingBadPartCount = 1
                )
            )
        }

        val skip = compose.onNodeWithText("Skip")
        val done = compose.onNodeWithText("Done")
        val undo = compose.onNodeWithText(if (landscape) "ReNest" else "Re-Nested")
        val search = if (landscape) compose.onNodeWithText("Parts")
            else compose.onNodeWithContentDescription("Search parts")
        val switch = compose.onNodeWithContentDescription("Go to Blue SCM's loaded sheet")
        val previous = compose.onNodeWithContentDescription("Previous sheet")

        skip.assertIsNotEnabled()
        done.assertIsNotEnabled()
        search.assertIsNotEnabled()
        switch.assertIsNotEnabled()
        if (landscape) compose.onNodeWithText("Report").assertIsNotEnabled()
        previous.assertIsEnabled()
        undo.assertIsEnabled().performClick()

        skip.assertIsEnabled()
        done.assertIsEnabled()
        search.assertIsEnabled()
        switch.assertIsEnabled()
        compose.runOnIdle { assertEquals(1, undoTaps) }
    }

    @Test
    fun jobDetailProgressDrawsRenestedSheetInGrayDistinctFromUnstarted() {
        compose.setContent {
            MaterialTheme(colorScheme = lightColorScheme(onSurface = Color.Black, surface = Color.White)) {
                val statuses = listOf(SheetStatus.RE_NESTED, SheetStatus.NOT_STARTED)
                PageStatusBar(
                    pageCount = statuses.size,
                    getStatus = { statuses[it - 1] },
                    modifier = Modifier.size(width = 120.dp, height = 8.dp).testTag("material-status")
                )
            }
        }

        val image = compose.onNodeWithTag("material-status").captureToImage()
        val pixels = image.toPixelMap()
        val renested = pixels[image.width / 4, image.height / 2]
        val unstarted = pixels[3 * image.width / 4, image.height / 2]
        assertEquals(renested.red, renested.green, 0.01f)
        assertEquals(renested.red, renested.blue, 0.01f)
        assertTrue(renested.red < unstarted.red)
    }

    private val railDestinations = listOf(
        NavDestination.DASHBOARD, NavDestination.JOBS, NavDestination.HOURS,
        NavDestination.TIMECARD, NavDestination.SUPPLY, NavDestination.STANDARDS
    )

    @Composable
    private fun RailFixture(
        landscape: Boolean = true,
        onNavigate: (NavDestination) -> Unit = {},
        onCalculator: () -> Unit = {},
        minimized: Boolean = false,
        searchDecoration: NavBarSearchDecoration? = null,
        cncDecoration: NavBarCncDecoration? = null,
        penDecoration: NavBarPenDecoration? = null,
        extendedControls: (@Composable RowScope.() -> Unit)? = null
    ) {
        MaterialTheme {
            CompositionLocalProvider(LocalLandscapeChrome provides landscape) {
                Box(
                    Modifier.requiredSize(if (landscape) 800.dp else 720.dp, if (landscape) 600.dp else 800.dp).testTag("rail-viewport"),
                    contentAlignment = if (landscape) Alignment.CenterEnd else Alignment.BottomCenter
                ) {
                    AppBottomNavBar(
                        currentDestination = NavDestination.JOBS,
                        onNavigate = onNavigate,
                        onCalculatorClick = onCalculator,
                        isCalculatorOpen = false,
                        minimized = minimized,
                        destinations = railDestinations,
                        supplyNotificationCount = 7,
                        safetyNotificationCount = 3,
                        searchDecoration = searchDecoration,
                        cncDecoration = cncDecoration,
                        penDecoration = penDecoration,
                        extendedControls = extendedControls
                    )
                    if (landscape && cncDecoration != null) {
                        SideStripSheetPager(cncDecoration, Modifier.align(Alignment.CenterStart))
                    }
                }
            }
        }
    }

}
