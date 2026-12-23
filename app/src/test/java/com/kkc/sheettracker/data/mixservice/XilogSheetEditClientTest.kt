package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.SheetPlacement
import com.kkc.sheettracker.ui.viewer.RenestChatEntry
import com.kkc.sheettracker.ui.viewer.XilogPartArea
import com.kkc.sheettracker.ui.viewer.XilogSheetEditReview
import com.kkc.sheettracker.ui.viewer.movedTo
import com.kkc.sheettracker.ui.viewer.sheetEditSummary
import com.kkc.sheettracker.ui.viewer.xilogFinishingProgram
import com.kkc.sheettracker.ui.viewer.xilogSheetParts
import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class XilogSheetEditClientTest {
    private val operation = "f".repeat(32)
    private val asked = LinkedBlockingQueue<Pair<String, JsonObject>>()
    private val answers = LinkedBlockingQueue<MockResponse>()
    private val server = MockWebServer()
    private var savedNames = listOf("R1Z.pgm", "R1A.pgm")
    private var sources = 0
    private lateinit var review: XilogSheetEditReview

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val action = request.requestUrl!!.pathSegments.last()
                if (action == "progress") return MockResponse().setBody("""{"ok":true,"steps":["Turning part 4"]}""")
                if ("operations" in request.requestUrl!!.pathSegments) {
                    val id = asked.last { it.first == "apply" }.second["requestId"].asString
                    val files = savedNames.joinToString(",") { """{"name":"$it","status":"succeeded"}""" }
                    return MockResponse().setBody("""{"ok":true,"operation":{"id":"$operation","kind":"pgm_sheet_edit",
                        "state":"completed","job":"Job","material":"19mm",
                        "result":{"ok":true,"requestId":"$id","files":[$files]}}}""")
                }
                asked += action to JsonParser.parseString(request.body.readUtf8()).asJsonObject
                assertEquals(listOf("jobs", "Job", "materials", "19mm", "pgms", "R1Z.pgm", "sheet-edit", action),
                    request.requestUrl!!.pathSegments)
                return answers.poll() ?: if (action == "apply") {
                    MockResponse().setResponseCode(202).setBody("""{"ok":true,"operation":{"id":"$operation"}}""")
                } else MockResponse().setResponseCode(500).setBody("{}")
            }
        }
        server.start()
        review = XilogSheetEditReview(XilogSheetEditClient(CncMachines.scm.copy(baseUrl = server.url("/").toString()),
            "Job", "19mm", "R1Z.pgm"), CoroutineScope(Dispatchers.IO))
        review.source = {
            sources++
            XilogSheetStart("a".repeat(64), listOf(XilogSheetPart(4, "Left End", listOf(listOf(1.0, 2.0), listOf(11.0, 6.0)))))
        }
    }

    @After fun stop() = server.shutdown()

    private fun draft(id: Char, changes: List<String> = listOf("Turned part 4."), turned: Boolean = true,
                      warnings: String = "[]", changed: Boolean = changes.isNotEmpty(), message: String = "Done.") {
        fun face(name: String, source: String) = """{"program":"$name","changed":$changed,"source":"$source",
            "proposed":{"panel":{"width":96,"height":48,"unit":"in"},"geometry":[],"warningCount":0}}"""
        answers += MockResponse().setBody("""{"ok":true,"machineId":"scm","program":"R1Z.pgm","draft":"${id.toString().repeat(64)}",
            "message":"$message","steps":[],"changes":[${changes.joinToString(",") { "\"$it\"" }}],"turned":$turned,
            "warnings":$warnings,"dropped":[],"moved":[4],
            "parts":[{"number":4,"bounds":[[21,2],[31,6]],"outline":[[21,2],[31,2],[31,6],[21,6]],"lost":false},
                     {"number":5,"bounds":[[40,2],[50,6]],"outline":null,"lost":false}],
            "faces":[${face("R1Z.pgm", "H\\nfront $id")},${face("R1A.pgm", "H\\nback")}],"canApply":$changed}""")
    }

    private fun refusal(code: Int, error: String, name: String = "unsupported_edit") {
        answers += MockResponse().setResponseCode(code).setBody("""{"ok":false,"code":"$name","error":"$error"}""")
    }

    private fun settle() {
        val end = System.nanoTime() + 8_000_000_000
        while (review.busy && System.nanoTime() < end) Thread.sleep(5)
        assertFalse(review.busy)
    }

    private fun turn(number: Int, degrees: Int = 180) {
        review.turn(number, degrees)
        settle()
    }

    @Test fun oneTurnIsDraftedContinuedUndoneAndSavedOnBothFaces() {
        draft('b')
        turn(4)
        val first = asked.poll()!!.second
        assertEquals(setOf("machineId", "expectedSha256", "parts", "action"), first.keySet())
        assertEquals("""{"kind":"tool","tool":"propose_turn_parts","input":{"part_numbers":[4],"angle":180}}""",
            first["action"].toString())
        assertEquals("""[{"number":4,"name":"Left End","bounds":[[1.0,2.0],[11.0,6.0]]}]""", first["parts"].toString())
        assertNotNull(review.view("r1a.pgm"))

        // A second turn has to wait for the save.
        assertFalse(review.canTurn)
        turn(5)
        assertTrue(asked.isEmpty())

        draft('c', listOf("Turned part 4.", "Edited lines 2-2."), warnings = "[\"Look here.\"]")
        var done = false
        review.code(XilogSheetAction.Code(back = true, start = 2, end = 2, expected = "back", replacement = "new")) { done = true }
        settle()
        assertTrue(done)
        val code = asked.poll()!!.second
        assertEquals("b".repeat(64), code["draft"].asString)
        assertEquals("""{"kind":"code","first":true,"start":2,"end":2,"expected":"back","replacement":"new"}""",
            code["action"].toString())
        assertTrue(sheetEditSummary(review.draft!!).let { "2 changes" in it && "old place of part 4" in it })
        review.undo()
        assertEquals("b".repeat(64), review.draft!!.id)

        review.proposed = false
        assertNull(review.view("R1Z.pgm"))
        review.save(acceptWarnings = false)
        assertFalse(review.busy)
        review.proposed = true
        var saved = 0
        review.onSaved = { saved++ }
        review.save(acceptWarnings = false)
        settle()
        val apply = asked.poll()!!.second
        assertEquals(setOf("machineId", "requestId", "draft"), apply.keySet())
        assertEquals("b".repeat(64), apply["draft"].asString)
        assertEquals(1, saved)
        assertNull(review.current)
        assertTrue(review.status!!.startsWith("Saved to R1Z.pgm and R1A.pgm"))
        // Reading the saved program again leaves the answer on screen.
        draft('d', changes = emptyList(), turned = false)
        review.open()
        settle()
        assertNotNull(review.current)
        assertTrue(review.status!!.startsWith("Saved to R1Z.pgm and R1A.pgm"))
    }

    @Test fun aRefusedCodeEditKeepsTheDraftAndTheTypedText() {
        draft('b')
        turn(4)
        refusal(422, "Line 2 does not compile.")
        review.code(XilogSheetAction.Code(false, 2, 2, "front b", "nonsense")) { error("the dialog must stay open") }
        settle()
        assertEquals("Line 2 does not compile.", review.status)
        assertEquals("b".repeat(64), review.draft!!.id)
    }

    @Test fun anUnconfirmedSaveIsRetriedAsTheSameRequestAndARefusedOneIsNot() {
        draft('b', warnings = "[\"Look here.\"]")
        turn(4)
        asked.clear()
        answers += MockResponse().setResponseCode(503).setBody("""{"ok":false,"error":"busy"}""")
        refusal(409, "The program changed.", "pgm_changed")
        repeat(3) {
            review.save(acceptWarnings = true)
            settle()
            if (it == 0) assertTrue(review.status!!.contains("could not be confirmed"))
            if (it == 1) assertEquals("The program changed.", review.status)
        }
        val ids = asked.map { it.second["requestId"].asString }
        assertEquals(ids[0], ids[1])
        assertNotEquals(ids[1], ids[2])
        assertTrue(asked.all { it.second["acceptWarnings"].asBoolean })
        assertNull(review.draft)
    }

    @Test fun aSaveThatDoesNotNameBothFacesIsNotBelieved() {
        savedNames = listOf("R1Z.pgm")
        draft('b')
        turn(4)
        review.save(acceptWarnings = false)
        settle()
        assertNotNull(review.draft)
        assertTrue(review.status!!.contains("could not be confirmed"))
    }

    @Test fun theAssistantRemembersTheConversationAndAQuestionIsNotADraft() {
        review.marked = { listOf(4) }
        draft('d', changes = emptyList(), turned = false, message = "Which way?")
        review.input = "Turn it"
        review.ask(review.input)
        settle()
        assertNull(review.draft)
        assertEquals(listOf(RenestChatEntry.User("Turn it"), RenestChatEntry.Assistant("Which way?")), review.log)
        asked.clear()
        draft('b', message = "Turned it.")
        review.ask("180")
        settle()
        val action = asked.poll()!!.second["action"].asJsonObject
        assertEquals("""[["Turn it","Which way?"]]""", action["earlier"].toString())
        assertEquals("[4]", action["marked"].toString())
        assertNotNull(review.draft)
        refusal(422, "The assistant is unavailable.")
        review.ask("Move it left")
        settle()
        assertEquals("Move it left", review.input)
        assertTrue(review.log.last() is RenestChatEntry.Failure)
    }

    @Test fun anOpenedProgramThatTheCncForgotIsReadAgainButADraftIsNotReplaced() {
        draft('d', changes = emptyList(), turned = false)
        review.open()
        settle()
        assertEquals("H\nfront d", review.current!!.faces.first().source)
        refusal(409, "The CNC no longer has this draft.", "draft_expired")
        draft('b')
        turn(4)
        assertEquals("b".repeat(64), review.draft!!.id)
        assertEquals(2, sources)
        refusal(409, "The CNC no longer has this draft.", "draft_expired")
        review.ask("More")
        settle()
        assertEquals("b".repeat(64), review.draft!!.id)
        assertEquals(2, sources)
    }

    @Test fun partsFollowAnEditOnBothFaces() {
        val view = XilogTopView(96f, 48f, "in", emptyList(), 0)
        val parts = listOf(Part(number = 4, width = 10.0, length = 4.0, name = "Left End", sheetPlacement = SheetPlacement(1.0, 42.0)))
        assertEquals(listOf(listOf(1.0, 2.0), listOf(11.0, 6.0)), xilogSheetParts(view, listOf(48.0, 96.0), parts).single().bounds)
        val ring = listOf(XilogPoint(21f, 2f), XilogPoint(31f, 2f), XilogPoint(31f, 6f), XilogPoint(21f, 6f))
        val areas = listOf(4, 5, 6).map { XilogPartArea(it, ring) }
        val moved = areas.movedTo(listOf(XilogPartPlace(4, ring), XilogPartPlace(5, null, gone = true)),
            view.copy(backFace = XilogBackFace(1f, 48f)))
        assertEquals(listOf(4, 6), moved.map { it.number })
        assertEquals(XilogPoint(22f, 46f), moved.first().outline!!.first())
        assertEquals("R1Z.pgm", xilogFinishingProgram(listOf("R1A.pgm", "R1Z.pgm")))
        assertEquals("R1N.pgm", xilogFinishingProgram(listOf("R1N.pgm")))
    }

    @Test fun summaryNamesMovedPartsOnlyWhenSomeMoved() {
        fun summary(moved: List<Int>) = sheetEditSummary(XilogSheetDraft("a".repeat(64), "Ready.", listOf("Turned part 5."),
            true, emptyList(), emptyList(), moved, emptyList(), emptyList(), true))
        assertEquals("Turned part 5.", summary(emptyList()))
        assertEquals("Turned part 5. Labels and the printed sheet still show the old place of part 4.", summary(listOf(4)))
        assertEquals("Turned part 5. Labels and the printed sheet still show the old place of parts 4 and 6.", summary(listOf(6, 4)))
    }
}
