package com.kkc.sheettracker.ui.viewer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import com.kkc.sheettracker.data.mixservice.XilogSheetEditClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
import com.kkc.sheettracker.ui.theme.KKCTheme
import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** One held part can be rotated and code edited in the sheet's own program; nothing is saved before the review. */
class XilogSheetEditUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val program = "R010101N.pgm"
    private val dimensions = listOf(48.0, 96.0)
    private val parts = listOf("Left End" to 3.0, "Right End" to 34.0).mapIndexed { index, (name, x) ->
        Part(number = index + 1, width = 28.0, length = 28.0, name = name, cabNumber = 4, room = "KITCHEN",
            sheetPlacement = SheetPlacement(x, 10.0))
    }
    private val picks = XilogPartPicks()
    private lateinit var edit: XilogSheetEditPanelState
    private var fullscreen by mutableStateOf(false)
    private val previews = LinkedBlockingQueue<JsonObject>()
    private val saves = LinkedBlockingQueue<JsonObject>()
    private var refusal: String? = null
    private var warnings = "[]"
    private val server = MockWebServer()
    private val config = AdminSyncConfig.create(InstrumentationRegistry.getInstrumentation().targetContext)
    private var savedIp: String? = null

    @Before fun start() = runBlocking {
        // The app's default address is the shop server; every request here must stay on the device.
        savedIp = config.getManualIp()
        config.setManualIp("127.0.0.1")
        val view = """{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0,"partOverlaps":[]}"""
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                fun body() = JsonParser.parseString(request.body.readUtf8()).asJsonObject
                return when {
                    "/sheet-edit/preview" in path -> {
                        val asked = body().also { previews += it }
                        refusal?.let {
                            return MockResponse().setResponseCode(422).setBody("""{"ok":false,"code":"unsupported_edit","error":"$it"}""")
                        }
                        val action = asked["action"].asJsonObject
                        val opened = action["kind"].asString == "open"
                        val turned = action["kind"].asString == "tool"
                        val change = if (opened) "" else if (turned) "\"Turned part 1.\"" else "\"Edited line 2.\""
                        MockResponse().setBody("""{"ok":true,"machineId":"test","program":"$program",
                            "draft":"${(if (opened) "c" else "b").repeat(64)}","message":"Done.","steps":[],"changes":[$change],
                            "turned":$turned,"warnings":${if (opened) "[]" else warnings},"dropped":[],"moved":[],"parts":[],
                            "faces":[{"program":"$program","changed":${!opened},"source":"H DX=96\nF=1\nE","proposed":$view}],
                            "canApply":${!opened}}""")
                    }
                    "/sheet-edit/apply" in path -> {
                        saves += body()
                        MockResponse().setResponseCode(202).setBody("""{"ok":true,"operation":{"id":"${"f".repeat(32)}"}}""")
                    }
                    "/operations/" in path -> MockResponse().setBody("""{"ok":true,"operation":{"id":"${"f".repeat(32)}",
                        "kind":"pgm_sheet_edit","state":"completed","job":"1 - Test","material":"Plywood","result":{"ok":true,
                        "requestId":${saves.first()["requestId"]},"files":[{"name":"$program","status":"succeeded"}]}}}""")
                    "/top-preview" in path -> MockResponse().setBody("""{"ok":true,"machineId":"test","program":"$program",
                        "sourceSha256":"${"a".repeat(64)}","preview":$view}""")
                    else -> MockResponse().setResponseCode(404).setBody("{}")
                }
            }
        }
        server.start(47822)
    }

    @After fun stop() = runBlocking {
        config.setManualIp(savedIp)
        server.shutdown()
    }

    private fun show() {
        val machine = CncMachine("test", "Test CNC", server.url("/").toString(), emptySet())
        val target = XilogPreviewTarget(machine, "1 - Test", "Plywood", listOf(program))
        val renest = XilogRenestPanelState()
        edit = XilogSheetEditPanelState(XilogSheetEditReview(XilogSheetEditClient(machine, "1 - Test", "Plywood", program),
            CoroutineScope(Dispatchers.Main)))
        compose.setContent {
            KKCTheme {
                Column {
                    XilogPreviewPane(target, Modifier.fillMaxWidth().height(400.dp),
                        sheet = XilogSheetSelection(dimensions, parts, null, trackingFile = "1 - Plywood.pdf", page = 1,
                            hasCncPlacement = true, picks = picks) {},
                        selectedProgram = program, renestPanel = renest, editPanel = edit,
                        fullscreen = fullscreen, onFullscreen = {
                            fullscreen = it
                            if (it) edit.showCodeForFullscreen() else edit.leaveFullscreen()
                        })
                    if (edit.expanded) XilogSheetEditPane(edit, Modifier.fillMaxWidth())
                }
            }
        }
        compose.waitUntil(10_000) { picks.pickable.isNotEmpty() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Top view of CNC toolpaths").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private val canvas get() = compose.onNodeWithContentDescription("Top view of CNC toolpaths")

    private fun hold(number: Int, tap: Boolean = false) {
        val size = canvas.fetchSemanticsNode().size
        val frame = XilogViewport(96f, 48f, IntSize(size.width, size.height), 1f, Offset.Zero,
            with(compose.density) { 16.dp.toPx() })
        val corners = xilogPartAreas(XilogTopView(96f, 48f, "in", emptyList(), 0), dimensions, parts)
            .single { it.number == number }.corners
        val at = frame.panelOnScreen.topLeft +
            Offset(corners.map { it.x }.average().toFloat(), corners.map { it.y }.average().toFloat()) * frame.scale
        canvas.performTouchInput { if (tap) click(at) else longClick(at) }
    }

    private fun waitFor(text: String) = try {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    } catch (timeout: ComposeTimeoutException) {
        val shown = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        throw AssertionError("\"$text\" never showed. On screen: $shown", timeout)
    }

    private fun rotate(label: String) {
        compose.onNodeWithText("Rotate").performClick()
        compose.onNodeWithText(label).performClick()
    }

    @Test fun oneHeldPartIsTurnedInPlaceThenSaved() {
        show()
        compose.onNodeWithText("Rotate").assertDoesNotExist()
        hold(1)
        compose.onNodeWithText("Rotate").assertExists()
        hold(2)
        compose.onNodeWithText("Re-Nest 2 Parts").assertExists()
        compose.onNodeWithText("Rotate").assertDoesNotExist()
        hold(2, tap = true)

        rotate("180°")
        waitFor("Turned part 1.")
        val asked = previews.single()
        assertEquals("""{"part_numbers":[1],"angle":180}""", asked["action"].asJsonObject["input"].toString())
        assertEquals("[[3.0,10.0],[31.0,38.0]]", asked["parts"].asJsonArray[0].asJsonObject["bounds"].toString())
        // Nothing moved, so there is no note about old places.
        compose.onAllNodesWithText("old place", substring = true).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        // One turn at a time.
        compose.onNodeWithText("Rotate").assertDoesNotExist()
        assertTrue(saves.isEmpty())

        compose.onNodeWithText("Save to program").performClick()
        waitFor("Saved to $program")
        assertEquals("b".repeat(64), saves.single()["draft"].asString)
        compose.waitUntil(10_000) { picks.pickable.isNotEmpty() }
        compose.runOnIdle { assertEquals(emptySet<Int>(), picks.parts) }
    }

    @Test fun refusalsKeepThePickAndWarningsAreConfirmed() {
        show()
        hold(1)
        refusal = "A quarter turn does not fit."
        rotate("90° left")
        waitFor("does not fit")
        compose.runOnIdle { assertEquals(setOf(1), picks.parts) }
        refusal = null
        warnings = "[\"Part 2 is close.\"]"
        rotate("90° right")
        waitFor("Part 2 is close.")
        assertEquals(listOf(90, 270), previews.map { it["action"].asJsonObject["input"].asJsonObject["angle"].asInt })
        compose.onNodeWithText("Save to program").performClick()
        waitFor("Save with these warnings?")
        assertTrue(saves.isEmpty())
        compose.onNodeWithText("Save anyway").performClick()
        waitFor("Saved to $program")
        assertTrue(saves.single()["acceptWarnings"].asBoolean)
    }

    @Test fun fullscreenOpensTheCodeAndARefusedLineKeepsItsText() {
        show()
        compose.onNodeWithText("Fullscreen").performClick()
        compose.onNodeWithText("Exit fullscreen").assertExists()
        waitFor("F=1")
        compose.onNodeWithText("F=1").performClick()
        compose.onNodeWithText("Edit").performClick()
        refusal = "Line 2 does not compile."
        compose.onNode(hasSetTextAction() and hasText("F=1")).performTextReplacement("nonsense")
        compose.onNodeWithText("Check and use").performClick()
        waitFor("Line 2 does not compile.")
        compose.onNode(hasSetTextAction() and hasText("nonsense")).assertExists()
        refusal = null
        compose.onNodeWithText("Check and use").performClick()
        waitFor("Edited line 2.")
        assertEquals("nonsense", previews.last()["action"].asJsonObject["replacement"].asString)

        // An unsaved edit outlives fullscreen.
        compose.onNodeWithText("Exit fullscreen").performClick()
        compose.onNodeWithText("Save to program").assertExists()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Save to program").assertDoesNotExist()
        assertTrue(saves.isEmpty())
    }
}
