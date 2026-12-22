package com.kkc.sheettracker.ui.viewer

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.AdminSyncConfig
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.SheetPlacement
import com.kkc.sheettracker.ui.components.SortColumn
import com.kkc.sheettracker.ui.components.SortDirection
import com.kkc.sheettracker.ui.theme.KKCTheme
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The code preview and the part list show and change the same picks, and the re-nest sends exactly those parts. */
class XilogPartPickMirrorUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val program = "R010101N.pgm"
    private val dimensions = listOf(48.0, 96.0)
    private val parts = listOf("Left End" to 3.0, "Right End" to 34.0, "Deck" to 65.0).mapIndexed { index, (name, x) ->
        Part(number = index + 1, width = 28.0, length = 28.0, name = name, cabNumber = 4, room = "KITCHEN",
            sheetPlacement = SheetPlacement(x, 10.0))
    } + Part(number = 4, width = 5.0, length = 5.0, name = "Unplaced", cabNumber = 5, room = "KITCHEN")
    private val picks = XilogPartPicks()
    private val sent = LinkedBlockingQueue<JsonObject>()
    private var selected by mutableStateOf<Int?>(null)
    private var reference by mutableStateOf<Int?>(null)
    private val server = MockWebServer()
    private val config = AdminSyncConfig.create(InstrumentationRegistry.getInstrumentation().targetContext)
    private var savedIp: String? = null

    @Before fun start() = runBlocking {
        // The app's default address is the shop server; every request here must stay on the device.
        savedIp = config.getManualIp()
        config.setManualIp("127.0.0.1")
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    "/renest/preview" in path -> {
                        sent += JsonParser.parseString(request.body.readUtf8()).asJsonObject
                        MockResponse().setResponseCode(409).setBody("""{"ok":false,"error":"Test refusal."}""")
                    }
                    "/top-preview" in path -> MockResponse().setBody("""{"ok":true,"machineId":"test","program":"$program",
                        "sourceSha256":"${"a".repeat(64)}","preview":{"panel":{"width":96,"height":48,"unit":"in"},
                        "geometry":[],"warningCount":0}}""")
                    else -> MockResponse().setResponseCode(404).setBody("{}")
                }
            }
        }
        server.start(47821)
    }

    @After fun stop() = runBlocking {
        config.setManualIp(savedIp)
        server.shutdown()
    }

    private fun show() {
        val target = XilogPreviewTarget(CncMachine("test", "Test CNC", server.url("/").toString(), emptySet()),
            "1 - Test", "Plywood", listOf(program))
        val panel = XilogRenestPanelState()
        compose.setContent {
            KKCTheme {
                Column {
                    XilogPreviewPane(target, Modifier.fillMaxWidth().height(330.dp),
                        sheet = XilogSheetSelection(dimensions, parts, selected, trackingFile = "1 - Plywood.pdf", page = 1,
                            hasCncPlacement = true, picks = picks) { selected = it },
                        selectedProgram = program,
                        onDismissPartDetails = { selected = null },
                        onOpenPartReference = { reference = it },
                        renestPanel = panel)
                    PartsTable(parts, emptySet(), emptySet(), emptyList(), false, null, {}, selected, picks,
                        SortColumn.NUMBER, SortDirection.ASC, {}, 30f, 60f, 60f, .4f, 40f, 100f,
                        {}, {}, {}, {}, {}, {}, Modifier.weight(1f),
                        onPartClick = { if (picks.tapPicks(it.number)) picks.toggle(it.number) else selected = it.number },
                        onPartLongPress = { if (it.number in picks.pickable) picks.toggle(it.number) else reference = it.number },
                        onToggleBadPart = {})
                }
            }
        }
        compose.waitUntil(10_000) { picks.pickable.isNotEmpty() }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Shop Assistant").fetchSemanticsNodes().isNotEmpty() }
    }

    private val canvas get() = compose.onNodeWithContentDescription("Top view of CNC toolpaths")
    private fun row(name: String) = compose.onNode(hasText(name) and isSelectable())

    private fun onSheet(number: Int): Offset {
        val size = canvas.fetchSemanticsNode().size
        val frame = XilogViewport(96f, 48f, IntSize(size.width, size.height), 1f, Offset.Zero,
            with(compose.density) { 16.dp.toPx() })
        val corners = xilogPartAreas(XilogTopView(96f, 48f, "in", emptyList(), 0), dimensions, parts)
            .single { it.number == number }.corners
        val center = Offset(corners.map { it.x }.average().toFloat(), corners.map { it.y }.average().toFloat())
        return frame.panelOnScreen.topLeft + center * frame.scale
    }

    private fun screenshot(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val folder = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
        File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun picksFromEitherSideShowInBothAndAreSent() {
        show()
        assertEquals(setOf(1, 2, 3), picks.pickable)
        val first = onSheet(1)
        canvas.performTouchInput { longClick(first) }
        row("Left End").assertIsSelected()
        compose.onNodeWithText("Re-Nest 1 Part").assertExists()

        row("Deck").performClick()
        row("Deck").assertIsSelected()
        row("Right End").assertIsNotSelected()
        compose.onNodeWithText("Re-Nest 2 Parts").assertExists()
        compose.onNodeWithText("Reference").assertDoesNotExist()
        screenshot("part-picks.png")

        compose.onNodeWithText("Re-Nest 2 Parts").performClick()
        val body = sent.poll(10, TimeUnit.SECONDS)!!
        assertEquals(listOf(1, 3), body["partNumbers"].asJsonArray.map { it.asInt })
        assertEquals("Re-nest the marked parts.", body["instruction"].asString)

        // A refused request keeps the picks, so they can be changed and sent again.
        compose.waitUntil(10_000) { picks.pickable.isNotEmpty() }
        assertEquals(setOf(1, 3), picks.parts)
        canvas.performTouchInput { click(first) }
        row("Left End").assertIsNotSelected()
        row("Deck").assertIsSelected()
    }

    @Test fun pickingCanStartInTheListAndUnplacedPartsKeepTheirReferenceHold() {
        show()
        row("Unplaced").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(4, reference); assertEquals(emptySet<Int>(), picks.parts) }

        row("Right End").performTouchInput { longClick() }
        row("Right End").assertIsSelected()
        compose.onNodeWithText("Reference").performClick()
        compose.runOnIdle { assertEquals(2, reference) }

        val third = onSheet(3)
        canvas.performTouchInput { click(third) }
        row("Deck").assertIsSelected()
        compose.runOnIdle { assertNull(selected) }

        compose.onNodeWithText("Clear").performClick()
        row("Deck").assertIsNotSelected()
        row("Right End").assertIsNotSelected()
        canvas.performTouchInput { click(third) }
        compose.runOnIdle { assertEquals(3, selected); assertEquals(emptySet<Int>(), picks.parts) }
    }
}
