package com.kkc.sheettracker.ui.viewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kkc.sheettracker.data.mixservice.MAX_EDIT_INSTRUCTION
import com.kkc.sheettracker.data.mixservice.MAX_EDIT_TURNS
import com.kkc.sheettracker.data.mixservice.XilogPartPlace
import com.kkc.sheettracker.data.mixservice.XilogPreviewException
import com.kkc.sheettracker.data.mixservice.XilogRepairException
import com.kkc.sheettracker.data.mixservice.XilogSheetAction
import com.kkc.sheettracker.data.mixservice.XilogSheetDraft
import com.kkc.sheettracker.data.mixservice.XilogSheetEditClient
import com.kkc.sheettracker.data.mixservice.XilogSheetStart
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The edit of one sheet's own programs. Every change becomes a checked draft on the CNC and is shown on
 * the sheet preview; the programs stay as they are until the operator saves.
 */
internal class XilogSheetEditReview(private val client: XilogSheetEditClient, private val scope: CoroutineScope) {
    val program get() = client.program

    /** Reads the program on the CNC now. Set by the sheet preview. */
    var source: (suspend () -> XilogSheetStart)? = null
    var marked: () -> List<Int> = { emptyList() }
    var onSaved: () -> Unit = {}

    private var opened by mutableStateOf<XilogSheetDraft?>(null)
    private var drafts by mutableStateOf<List<XilogSheetDraft>>(emptyList())
    /** The latest unsaved version, if anything was changed. */
    val draft get() = drafts.lastOrNull()
    /** What the code view shows. */
    val current get() = draft ?: opened
    var proposed by mutableStateOf(true)
    /** What the CNC is doing. Null when the next change can be made. */
    var working by mutableStateOf<String?>(null)
        private set
    var asking by mutableStateOf(false)
        private set
    var steps by mutableStateOf<List<String>>(emptyList())
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var log by mutableStateOf<List<RenestChatEntry>>(emptyList())
        private set
    var input by mutableStateOf("")
    /** Counts saves, so the code view reads the saved program again. */
    var saves by mutableIntStateOf(0)
        private set
    private var talk by mutableStateOf<List<List<String>>>(emptyList())
    private var requestId = ""

    val busy get() = working != null
    val canTurn get() = !busy && draft?.turned != true
    val atLimit get() = talk.size >= MAX_EDIT_TURNS

    fun view(program: String) = draft?.takeIf { proposed }?.face(program)?.view

    /** Where the shown version cuts the parts, given where the [saved] program does. */
    fun places(saved: List<XilogPartPlace>): List<XilogPartPlace> {
        val shown = draft?.takeIf { proposed } ?: return saved
        return saved + shown.places.filter { it.outline != null } +
            shown.dropped.map { XilogPartPlace(it, null, gone = true) }
    }

    fun open() {
        if (current == null) run("Reading the program…", keepStatus = true) { opened = drafted(XilogSheetAction.Open) }
    }

    /** Turns one part. [degrees] is counterclockwise as seen on the CNC. */
    fun turn(number: Int, degrees: Int) {
        if (canTurn) run("Turning part $number…") { accept(drafted(XilogSheetAction.Turn(number, degrees))) }
    }

    fun code(change: XilogSheetAction.Code, onDone: () -> Unit) = run("Checking the code…") {
        accept(drafted(change))
        onDone()
    }

    fun ask(text: String) {
        val message = text.trim().limitUtf8(MAX_EDIT_INSTRUCTION)
        if (message.isEmpty() || busy || atLimit) return
        log = log + RenestChatEntry.User(message)
        input = ""
        asking = true
        run("Working…", onFailure = { reason ->
            log = log + RenestChatEntry.Failure(reason)
            status = null
            if (input.isBlank()) input = message
        }) {
            val next = drafted(XilogSheetAction.Ask(message, talk, marked()))
            accept(next)
            val answer = next.message.ifBlank { "Done." }
            talk = talk + listOf(listOf(message, answer.limitUtf8(MAX_EDIT_ANSWER)))
            log = log + RenestChatEntry.Assistant(answer)
        }
    }

    fun undo() {
        if (busy || drafts.isEmpty()) return
        drafts = drafts.dropLast(1)
        requestId = UUID.randomUUID().toString()
        status = null
        if (talk.isNotEmpty()) talk = talk + listOf(listOf("I took back the last change.", "OK."))
    }

    fun discard() {
        if (busy) return
        drafts = emptyList()
        talk = emptyList()
        log = emptyList()
        status = null
    }

    fun dismissStatus() {
        if (!busy) status = null
    }

    fun refuse(reason: String) {
        if (!busy) status = reason
    }

    fun save(acceptWarnings: Boolean) {
        val current = draft ?: return
        if (!proposed || !current.canApply || busy) return
        run("Saving to the program…", saving = true) {
            client.apply(current, requestId, acceptWarnings)
            opened = null
            drafts = emptyList()
            talk = emptyList()
            saves++
            val names = current.faces.filter { it.changed }.joinToString(" and ") { it.program }
            status = "Saved to $names. The original is backed up."
            if (log.isNotEmpty()) log = log + RenestChatEntry.Saved("Saved to $names.")
            onSaved()
        }
    }

    private suspend fun drafted(action: XilogSheetAction): XilogSheetDraft {
        suspend fun fresh() = client.start(action, checkNotNull(source)(), onProgress = { steps = it })
        val from = current ?: return fresh()
        return try {
            client.continueFrom(from.id, action, onProgress = { steps = it })
        } catch (failure: XilogRepairException) {
            // Nothing is drafted yet, so the edit can simply start from the program as it is now.
            if (draft != null || failure.code !in setOf("draft_expired", "pgm_changed")) throw failure
            opened = null
            fresh()
        }
    }

    private fun accept(next: XilogSheetDraft) {
        if (!next.changed) {
            opened = next
            drafts = emptyList()
        } else if (next.id != draft?.id) {
            drafts = (drafts + next).takeLast(MAX_UNDO)
            requestId = UUID.randomUUID().toString()
        }
        proposed = true
    }

    private fun run(message: String, saving: Boolean = false, keepStatus: Boolean = false, onFailure: (String) -> Unit = {}, work: suspend () -> Unit) {
        if (busy) return
        working = message
        if (!keepStatus) status = null
        steps = emptyList()
        scope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val refusal = failure as? XilogRepairException
                val reason = when {
                    saving && refusal?.terminal != true ->
                        "The save could not be confirmed. Tap Save to program again to check the same request."
                    failure is IOException && refusal == null && failure !is XilogPreviewException ->
                        "Could not reach the CNC. Check the connection and try again."
                    else -> failure.message ?: "The CNC could not check this change."
                }
                // A refused save changed nothing, so the next one is a new request.
                if (saving && refusal?.terminal == true) requestId = UUID.randomUUID().toString()
                status = reason
                onFailure(reason)
            } finally {
                working = null
                asking = false
            }
        }
    }

    private companion object {
        const val MAX_UNDO = 12
        const val MAX_EDIT_ANSWER = 8000
    }
}

/** Kept by the sheet viewer, so an unsaved edit survives a look at another sheet or view. */
internal class XilogSheetEditPanelState(val review: XilogSheetEditReview) {
    var expanded by mutableStateOf(false)
    var showCode by mutableStateOf(false)
    /** The code of the back face of a two-sided sheet. Follows the face on the preview. */
    var showBack by mutableStateOf(false)
    private var openedByFullscreen = false

    /** Fullscreen opens the code, unless the operator already has the panel open. */
    fun showCodeForFullscreen() {
        if (expanded) return
        openedByFullscreen = true
        showCode = true
        expanded = true
    }

    fun leaveFullscreen() {
        if (openedByFullscreen && review.draft == null && !review.busy) expanded = false
        openedByFullscreen = false
    }
}

/** The program of a sheet that cuts its parts out: not the A side of a two-sided one. */
internal fun xilogFinishingProgram(programs: List<String>): String =
    programs.firstOrNull { !it.substringBeforeLast('.').endsWith("A", ignoreCase = true) } ?: programs.first()
