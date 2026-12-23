package com.kkc.sheettracker.data.mixservice

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.kkc.sheettracker.data.cnc.CncMachine
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal const val MAX_EDIT_INSTRUCTION = 4000
internal const val MAX_EDIT_TURNS = 24

/** A part where Cabinet Vision placed it: lowest and highest corner on the finishing face, in program units. */
internal data class XilogSheetPart(val number: Int, val name: String, val bounds: List<List<Double>>)

/** The program an edit starts from. */
internal data class XilogSheetStart(val expectedSha256: String, val parts: List<XilogSheetPart>)

internal data class XilogSheetFace(val program: String, val changed: Boolean, val source: String, val view: XilogTopView)

/** A checked but unsaved version of a sheet. The CNC keeps it under [id]; undo is going back to an earlier one. */
internal data class XilogSheetDraft(
    val id: String,
    val message: String,
    val changes: List<String>,
    /** One part was turned. The next turn waits until this one is saved. */
    val turned: Boolean,
    val warnings: List<String>,
    /** Parts the sheet no longer cuts. */
    val dropped: List<Int>,
    /** Parts this edit put somewhere else. */
    val moved: List<Int>,
    val places: List<XilogPartPlace>,
    /** The finishing face, then the back face of a two-sided sheet. */
    val faces: List<XilogSheetFace>,
    val canApply: Boolean,
) {
    val changed get() = faces.any { it.changed }
    val risky get() = warnings.isNotEmpty() || dropped.isNotEmpty()

    fun face(program: String) = faces.firstOrNull { it.program.equals(program, ignoreCase = true) }
}

internal sealed interface XilogSheetAction {
    data object Open : XilogSheetAction

    /** [degrees] counterclockwise as seen on the CNC. One part, always. */
    data class Turn(val number: Int, val degrees: Int) : XilogSheetAction

    /** Replaces lines [start] to [end] (counted from 1) while they still read [expected]. Empty text removes them. */
    data class Code(val back: Boolean, val start: Int, val end: Int, val expected: String, val replacement: String) :
        XilogSheetAction

    data class Ask(val instruction: String, val earlier: List<List<String>>, val marked: List<Int>) : XilogSheetAction
}

/** Edits a sheet's own programs. [program] is the finishing face; the CNC edits its back face with it. */
internal class XilogSheetEditClient(
    private val machine: CncMachine,
    job: String,
    material: String,
    val program: String,
) {
    private val gson = Gson()
    private val actions = XilogProgramActionClient(machine, job, material, program)

    suspend fun start(action: XilogSheetAction, from: XilogSheetStart, onProgress: (List<String>) -> Unit = {}) =
        draft(action, onProgress) {
            addProperty("expectedSha256", from.expectedSha256)
            add("parts", gson.toJsonTree(from.parts))
        }

    suspend fun continueFrom(draft: String, action: XilogSheetAction, onProgress: (List<String>) -> Unit = {}) =
        draft(action, onProgress) { addProperty("draft", draft) }

    private suspend fun draft(action: XilogSheetAction, onProgress: (List<String>) -> Unit, base: JsonObject.() -> Unit) =
        coroutineScope {
            val session = UUID.randomUUID().toString().replace("-", "")
            val body = JsonObject().apply {
                base()
                add("action", action.json())
                if (action is XilogSheetAction.Ask) addProperty("sessionId", session)
            }
            val poll = if (action !is XilogSheetAction.Ask) null else launch {
                while (isActive) {
                    delay(750)
                    try {
                        val steps = actions.post(WORKFLOW, "progress", JsonObject().apply { addProperty("sessionId", session) })
                            .texts("steps").take(8)
                        if (steps.isNotEmpty()) onProgress(steps)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // A failed progress read does not change the answer.
                    }
                }
            }
            try {
                decode(actions.post(WORKFLOW, "preview", body))
            } finally {
                poll?.cancel()
            }
        }

    /** Saves [draft] over the sheet's programs, both faces or none. The CNC backs the originals up first. */
    suspend fun apply(draft: XilogSheetDraft, requestId: String, acceptWarnings: Boolean) {
        val accepted = actions.post(WORKFLOW, "apply", JsonObject().apply {
            addProperty("requestId", requestId)
            addProperty("draft", draft.id)
            if (acceptWarnings) addProperty("acceptWarnings", true)
        })
        val outcome = actions.await(accepted, "pgm_sheet_edit").result as? Map<*, *> ?: invalidAction()
        val files = (outcome["files"] as? List<*>)?.map { it as? Map<*, *> ?: invalidAction() } ?: invalidAction()
        val names = files.map { (it["name"] as? String)?.lowercase() ?: invalidAction() }
        if (outcome["requestId"] != requestId || names.sorted() != draft.faces.map { it.program.lowercase() }.sorted()) {
            invalidAction()
        }
        if (outcome["ok"] == true && files.all { it["status"] == "succeeded" }) return
        val broken = files.firstOrNull { it["status"] == "failed_restore_error" }
        throw XilogRepairException(
            if (broken != null) "The save failed. Check the CNC and recovery backup ${broken["backup"]}."
            else files.firstNotNullOfOrNull { (it["error"] as? Map<*, *>)?.get("message") as? String }
                ?: "The CNC did not save this edit.",
            true,
        )
    }

    private fun XilogSheetAction.json() = JsonObject().apply {
        when (val action = this@json) {
            XilogSheetAction.Open -> addProperty("kind", "open")
            is XilogSheetAction.Turn -> {
                addProperty("kind", "tool")
                addProperty("tool", "propose_turn_parts")
                add("input", JsonObject().apply {
                    add("part_numbers", JsonArray().apply { add(action.number) })
                    addProperty("angle", action.degrees)
                })
            }
            is XilogSheetAction.Code -> {
                addProperty("kind", "code")
                addProperty("first", action.back)
                addProperty("start", action.start)
                addProperty("end", action.end)
                addProperty("expected", action.expected)
                addProperty("replacement", action.replacement)
            }
            is XilogSheetAction.Ask -> {
                addProperty("kind", "ask")
                addProperty("instruction", action.instruction)
                add("earlier", gson.toJsonTree(action.earlier))
                add("marked", gson.toJsonTree(action.marked))
            }
        }
    }

    private fun decode(root: JsonObject): XilogSheetDraft {
        if (root.text("machineId") != machine.id || !program.equals(root.text("program"), true)) invalidAction()
        val faces = root.objects("faces").map { face ->
            XilogSheetFace(face.text("program") ?: invalidAction(), face["changed"].booleanValue() ?: invalidAction(),
                face.text("source") ?: invalidAction(), decodePreview(face.obj("proposed")))
        }
        if (faces.size !in 1..2 || !faces.first().program.equals(program, true)) invalidAction()
        return XilogSheetDraft(root.digest("draft"), root.text("message") ?: invalidAction(), root.texts("changes"),
            root["turned"].booleanValue() ?: invalidAction(), root.texts("warnings"), root.numbers("dropped"),
            root.numbers("moved"), decodePartPlaces(root["parts"]), faces,
            root["canApply"].booleanValue() ?: invalidAction())
    }

    private fun JsonObject.objects(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray
        ?.map { it.takeIf { item -> item.isJsonObject }?.asJsonObject ?: invalidAction() } ?: invalidAction()

    private fun JsonObject.texts(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.map { item ->
        item.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString ?: invalidAction()
    } ?: invalidAction()

    private fun JsonObject.numbers(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.map { item ->
        item.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt ?: invalidAction()
    } ?: invalidAction()

    private companion object {
        const val WORKFLOW = "sheet-edit"
    }
}
