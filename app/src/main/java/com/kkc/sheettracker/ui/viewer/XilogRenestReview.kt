package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.RenestSheet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.mixservice.DEFAULT_RENEST_INSTRUCTION
import com.kkc.sheettracker.data.mixservice.MAX_RENEST_INSTRUCTION
import com.kkc.sheettracker.data.mixservice.MAX_RENEST_REPLIES
import com.kkc.sheettracker.data.mixservice.MAX_RENEST_REPLY
import com.kkc.sheettracker.data.mixservice.XilogRenestClient
import com.kkc.sheettracker.data.mixservice.XilogRenestProposal
import com.kkc.sheettracker.data.mixservice.XilogRenestTurn
import com.kkc.sheettracker.data.mixservice.XilogRepairException
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.components.icons.SupplySendIcon
import com.kkc.sheettracker.ui.dashboard.DashboardSectionHeader
import com.kkc.sheettracker.ui.dashboard.DashboardSurfaceCard
import com.kkc.sheettracker.ui.theme.KKCSpacing
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import dev.chrisbanes.haze.HazeState
import com.kkc.sheettracker.ui.components.frostedBlur
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One line of the Shop Assistant conversation as the operator sees it. */
internal sealed interface RenestChatEntry {
    val text: String
    data class User(override val text: String) : RenestChatEntry
    data class Assistant(override val text: String) : RenestChatEntry
    data class Failure(override val text: String) : RenestChatEntry
    data class Saved(override val text: String) : RenestChatEntry
}

/**
 * Re-nest conversation with the CNC's Shop Assistant.
 *
 * The CNC agent takes an opening instruction plus up to [MAX_RENEST_REPLIES] question/answer
 * pairs ([replies]) and answers with a question or a layout proposal. Free chat maps onto that:
 * the first message is the instruction, an answer to a question is a reply, and a message sent
 * while a proposal is on screen is a reply to the proposal's summary ([followUpPrompt]).
 * [log] is only what the operator sees; [replies] is what the agent is sent.
 */
internal class XilogRenestReview(
    private val client: XilogRenestClient,
    private val scope: CoroutineScope,
    private val program: String,
    private val onProposal: () -> Unit,
) {
    var proposal by mutableStateOf<XilogRenestProposal?>(null)
        private set
    var proposed by mutableStateOf(false)
    var firstFace by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var steps by mutableStateOf<List<String>>(emptyList())
        private set
    var question by mutableStateOf<String?>(null)
        private set
    var replies by mutableStateOf<List<List<String>>>(emptyList())
        private set
    var log by mutableStateOf<List<RenestChatEntry>>(emptyList())
        private set
    var savedTo by mutableStateOf<String?>(null)
        private set
    var draft by mutableStateOf("")
    private var parts: List<Int> = emptyList()
    private var revision: String = ""
    private var instruction: String = DEFAULT_RENEST_INSTRUCTION
    private var information: String? = null
    private var requestId = ""

    private val face get() = proposal?.let { (if (firstFace) it.first else null) ?: it.finish }
    val view get() = face?.let { if (proposed) it.proposed else it.original }
    val displayedProgram get() = face?.program
    val started get() = revision.isNotEmpty()

    /** True when the next message would exceed what one agent conversation can hold. */
    val continuing get() = question != null || proposal != null || information != null
    val atLimit get() = question == null && continuing && replies.size >= MAX_RENEST_REPLIES
    val canSend get() = started && !busy && savedTo == null && !atLimit
    val lastFailed get() = log.lastOrNull() is RenestChatEntry.Failure

    var combined by mutableStateOf(false)
        private set

    fun combine(sheets: List<RenestSheet>, revision: String, mode: String) {
        if (busy) return
        reset()
        combined = true
        this.revision = revision
        log = listOf(RenestChatEntry.User(sheets.joinToString("\n") {
            "Sheet ${it.page} · ${it.program} · " + it.partNumbers.joinToString { n -> "#$n" }
        }))
        run {
            steps = listOf("Checking ${sheets.size} sheets and packing the marked parts…")
            val next = client.combine(sheets, revision, mode)
            onProposal()
            proposal = next
            proposed = true
            firstFace = false
            requestId = UUID.randomUUID().toString().replace("-", "")
            val advice = if (next.first == null) "Review the remake before saving."
                else "Review both faces. Original shows ${next.first.program} and ${next.finish.program}."
            log = log + RenestChatEntry.Assistant("Packed ${next.partNumbers.size} parts from ${sheets.size} sheets. $advice")
        }
    }

    fun preview(parts: List<Int>, revision: String, runImmediately: Boolean = true) {
        if (busy) return
        this.parts = parts
        this.revision = revision
        reset()
        if (runImmediately) begin(DEFAULT_RENEST_INSTRUCTION)
    }

    /** Sends [text] as the next chat message: a reply, a requested change, or a new instruction. */
    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || !canSend) return
        val prompt = question ?: information ?: proposal?.let(::followUpPrompt)
        if (prompt == null) {
            reset()
            begin(message.limitUtf8(MAX_RENEST_INSTRUCTION))
            return
        }
        log = log + RenestChatEntry.User(message)
        ask(replies + listOf(listOf(prompt.limitUtf8(MAX_RENEST_REPLY), message.limitUtf8(MAX_RENEST_REPLY))), typed = message)
    }

    /** Leaves a follow-up question unanswered and returns to the proposal on screen. */
    fun keepCurrent() {
        if (busy || question == null || proposal == null) return
        question = null
        log = log + RenestChatEntry.User("Keep this remake.")
    }

    /** Clears the conversation so the next message starts a fresh one for the same parts. */
    fun startOver() {
        if (busy || !started) return
        reset()
    }

    /** Suggested messages for the current turn; each is sent as typed text. */
    val suggestions: List<String>
        get() = when {
            !canSend -> emptyList()
            question != null -> emptyList()
            proposal?.mode in setOf("pack", "pack_y") -> listOf("Cut them in their original positions instead")
            proposal?.mode == "in_place" -> listOf("Pack them at the pins instead")
            parts.isNotEmpty() && proposal == null -> listOf(DEFAULT_RENEST_INSTRUCTION)
            else -> emptyList()
        }

    private fun begin(text: String) {
        instruction = text
        log = listOf(RenestChatEntry.User(text))
        ask(emptyList(), typed = text.takeUnless { it == DEFAULT_RENEST_INSTRUCTION })
    }

    private fun followUpPrompt(current: XilogRenestProposal): String {
        return "${current.layoutLabel()} · Parts ${current.partNumbers.joinToString(", ")}. What would you like to change?"
    }

    /** [typed] is the operator's own text: it leaves the composer now and comes back if the turn fails. */
    private fun ask(transcript: List<List<String>>, typed: String?) {
        if (typed != null && draft.trim() == typed) draft = ""
        run(onFailure = { if (typed != null && draft.isBlank()) draft = typed }) {
            steps = emptyList()
            val turn = client.preview(parts, revision, transcript, onProgress = { steps = it }, instruction = instruction)
            replies = transcript
            when (turn) {
                is XilogRenestTurn.Question -> {
                    information = null
                    question = turn.text
                    log = log + RenestChatEntry.Assistant(turn.text)
                }
                is XilogRenestTurn.Answer -> {
                    information = turn.text
                    question = null
                    log = log + RenestChatEntry.Assistant(turn.text)
                }
                is XilogRenestTurn.Proposal -> {
                    information = null
                    question = null
                    val next = turn.value
                    firstFace = next.first?.program.equals(program, ignoreCase = true)
                    onProposal()
                    proposal = next
                    proposed = true
                    requestId = UUID.randomUUID().toString().replace("-", "")
                    log = log + RenestChatEntry.Assistant(next.summarySentence())
                }
            }
        }
    }

    fun apply() {
        val review = proposal ?: return
        if (!proposed || question != null) return
        saving = true
        run(applying = true, onFailure = { saving = false }) {
            val saved = client.apply(review, requestId)
            proposal = null
            savedTo = saved
            saving = false
            log = log + RenestChatEntry.Saved("Remake sheet saved in $saved.")
        }
    }

    fun close() {
        parts = emptyList()
        revision = ""
        reset()
    }

    private fun reset() {
        combined = false
        proposal = null
        question = null
        information = null
        replies = emptyList()
        log = emptyList()
        draft = ""
        steps = emptyList()
        savedTo = null
        instruction = DEFAULT_RENEST_INSTRUCTION
    }

    private fun run(applying: Boolean = false, onFailure: () -> Unit = {}, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val refusal = failure as? XilogRepairException
                val message = if (applying && refusal?.retryable == true) {
                    "Not saved. ${refusal.message} Then tap Save remake sheet again."
                } else if (applying && refusal?.terminal != true) {
                    listOfNotNull("The save could not be confirmed.", refusal?.message,
                        "Tap Save remake sheet again to check the same request.").joinToString(" ")
                } else {
                    if (applying) proposal = null
                    failure.message ?: "The remake could not be checked."
                }
                log = log + RenestChatEntry.Failure(message)
                onFailure()
            } finally {
                steps = emptyList()
                busy = false
            }
        }
    }
}

private fun XilogRenestProposal.layoutLabel(): String = when (mode) {
    "pack" -> "Pack at the pins along X"
    "pack_y" -> "Pack at the pins along Y"
    "in_place" -> "Keep parts in place"
    "isolate_pins" -> "Isolate at the pins"
    "isolate_in_place" -> "Isolate in place"
    "isolate_bracket" -> "Isolate at the bracket"
    "isolate_corner" -> "Isolate at X ${corner?.get(0)}, Y ${corner?.get(1)}"
    else -> error("Unknown re-nest mode: $mode")
}

private fun XilogRenestProposal.summarySentence(): String {
    val skin = if (skinPassAdded) " A skin pass was added." else ""
    return "${layoutLabel()} · Parts ${partNumbers.joinToString(", ")}.$skin"
}

private fun String.limitUtf8(maxBytes: Int): String {
    if (toByteArray(Charsets.UTF_8).size <= maxBytes) return this
    var end = length
    while (end > 0 && substring(0, end).toByteArray(Charsets.UTF_8).size > maxBytes) end--
    return substring(0, end)
}

internal class XilogRenestPanelState {
    var visible by mutableStateOf(false)
        private set
    var expanded by mutableStateOf(false)
        private set
    var review by mutableStateOf<XilogRenestReview?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun show(review: XilogRenestReview? = null, message: String? = null) {
        this.review = review
        this.message = message
        visible = true
        expanded = true
    }

    fun toggle() {
        expanded = !expanded
    }

    fun dismiss() {
        review?.close()
        review = null
        message = null
        visible = false
        expanded = false
    }
}

private enum class AssistantState { Idle, Working, Reply, Ready, Saved, Problem }

private fun XilogRenestPanelState.assistantState(): AssistantState {
    val review = review ?: return if (message != null) AssistantState.Problem else AssistantState.Idle
    return when {
        review.busy -> AssistantState.Working
        review.savedTo != null -> AssistantState.Saved
        review.lastFailed -> AssistantState.Problem
        review.question != null -> AssistantState.Reply
        review.proposal != null -> AssistantState.Ready
        else -> AssistantState.Idle
    }
}

@Composable
private fun AssistantState.label(review: XilogRenestReview?): String = when (this) {
    AssistantState.Working -> review?.steps?.lastOrNull() ?: if (review?.saving == true) "Saving the remake sheet…" else "Working…"
    AssistantState.Reply -> "Waiting for your reply"
    AssistantState.Ready -> "Remake ready to review"
    AssistantState.Saved -> "Remake sheet saved"
    AssistantState.Problem -> "Needs attention"
    AssistantState.Idle -> "Re-nest marked parts"
}

@Composable
private fun AssistantState.tone(): Color {
    val status = KKCThemeColors.statusColors
    return when (this) {
        AssistantState.Working, AssistantState.Ready -> MaterialTheme.colorScheme.primary
        AssistantState.Reply -> status.skip
        AssistantState.Saved -> status.complete
        AssistantState.Problem -> status.bad
        AssistantState.Idle -> MaterialTheme.colorScheme.primary
    }
}

/** Same sheet colour as the Supply modals (`SupplyModalFrame`), so the panel reads as one of them. */
@Composable
private fun assistantBackground(): Color =
    if (LocalKKCIsDarkTheme.current) Color(0xFF1B2028) else Color(0xFFFFFFFF)

private val AssistantCardShape = RoundedCornerShape(9.dp)
private val AssistantFieldShape = RoundedCornerShape(10.dp)

@Composable
internal fun XilogRenestPartsPane(
    panel: XilogRenestPanelState,
    modifier: Modifier = Modifier,
    parts: @Composable (Modifier) -> Unit,
) {
    val focus = LocalFocusManager.current
    val expanded = panel.visible && panel.expanded
    fun collapse() {
        focus.clearFocus()
        panel.toggle()
    }
    BackHandler(enabled = expanded, onBack = ::collapse)
    Column(modifier.fillMaxSize()) {
        if (panel.visible && !panel.expanded) {
            AssistantHeader(panel, expanded = false, onToggle = panel::toggle, onClose = panel::dismiss)
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val listModifier = if (expanded) Modifier.semantics { hideFromAccessibility() } else Modifier
            Box(listModifier.fillMaxSize()) { parts(Modifier.fillMaxSize()) }
            androidx.compose.animation.AnimatedVisibility(
                visible = expanded,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = expandVertically(expandFrom = Alignment.Bottom),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize().semantics { paneTitle = "Shop Assistant" },
                    color = assistantBackground(),
                ) {
                    Column(Modifier.fillMaxSize().imePadding()) {
                        AssistantHeader(panel, expanded = true, onToggle = ::collapse, onClose = panel::dismiss)
                        val review = panel.review
                        if (review == null) {
                            Column(Modifier.fillMaxWidth().weight(1f).padding(KKCSpacing.l)) {
                                panel.message?.let { ChatMessage(RenestChatEntry.Failure(it)) }
                            }
                        } else {
                            AssistantConversation(review, Modifier.fillMaxWidth().weight(1f))
                            if (!review.combined) AssistantComposer(review)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantHeader(panel: XilogRenestPanelState, expanded: Boolean, onToggle: () -> Unit, onClose: () -> Unit) {
    val state = panel.assistantState()
    val review = panel.review
    val tone = state.tone()
    // Supply modal header: the state colour washed over the sheet, a 2dp rule of it underneath.
    Column(Modifier.fillMaxWidth().background(tone.copy(alpha = 0.16f).compositeOver(assistantBackground()))) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .then(if (expanded) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = "Expand assistant", onClick = onToggle))
                .padding(start = KKCSpacing.l, end = KKCSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KKCSpacing.m),
        ) {
            AssistantAvatar(busy = state == AssistantState.Working, size = 40)
            Column(Modifier.weight(1f)) {
                Text("Shop Assistant", style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(state.label(review), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
                Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (expanded) "Collapse assistant" else "Expand assistant")
            }
            IconButton(onClick = onClose, enabled = review?.busy != true, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close assistant")
            }
        }
        HorizontalDivider(thickness = 2.dp, color = tone.copy(alpha = 0.85f))
    }
}

@Composable
private fun AssistantAvatar(busy: Boolean, size: Int = 32) {
    MessageAvatar(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, size) { tint ->
        if (busy) {
            CircularProgressIndicator(Modifier.size((size - 14).dp), color = tint, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = tint, modifier = Modifier.size((size / 2).dp))
        }
    }
}

@Composable
private fun MessageAvatar(background: Color, tint: Color, size: Int = 32, content: @Composable (Color) -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        content(tint)
    }
}

@Composable
private fun AssistantConversation(review: XilogRenestReview, modifier: Modifier) {
    val list = rememberLazyListState()
    val animate = !LocalLowEndMode.current.animationsDisabled
    val proposal = review.proposal
    val trailing = (if (review.busy) 1 else 0) + (if (proposal != null) 1 else 0)
    val lastIndex = review.log.size + trailing - 1
    LaunchedEffect(review.log.size, review.busy, review.steps.size, proposal) {
        if (lastIndex >= 0) {
            if (animate) list.animateScrollToItem(lastIndex) else list.scrollToItem(lastIndex)
        }
    }
    LazyColumn(
        modifier,
        state = list,
        contentPadding = PaddingValues(horizontal = KKCSpacing.l, vertical = KKCSpacing.l),
        verticalArrangement = Arrangement.spacedBy(KKCSpacing.s),
    ) {
        if (review.log.isEmpty() && !review.busy) {
            item(key = "empty") {
                Text(
                    "Tell the Shop Assistant how to re-nest the marked parts, or pick a suggestion below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = KKCSpacing.xl),
                )
            }
        }
        itemsIndexed(review.log, key = { index, _ -> "log-$index" }) { _, entry -> ChatMessage(entry) }
        if (proposal != null) {
            item(key = "proposal") { ProposalCard(review, proposal) }
        }
        if (review.busy) {
            item(key = "working") { WorkingBubble(review) }
        }
    }
}

@Composable
private fun ChatMessage(entry: RenestChatEntry) {
    // Laid out like a Supply comment (`CommentCard`): avatar, name, text, on a raised 9dp card.
    val scheme = MaterialTheme.colorScheme
    val status = KKCThemeColors.statusColors
    val tint = when (entry) {
        is RenestChatEntry.User -> scheme.primary
        is RenestChatEntry.Failure -> status.bad
        is RenestChatEntry.Saved -> status.complete
        is RenestChatEntry.Assistant -> null
    }
    DashboardSurfaceCard(
        contentPadding = PaddingValues(12.dp),
        shape = AssistantCardShape,
        tinted = tint != null,
        tintOverride = tint,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (entry) {
                is RenestChatEntry.User -> MessageAvatar(scheme.primaryContainer, scheme.onPrimaryContainer) {
                    Icon(Icons.Default.Person, null, Modifier.size(18.dp), tint = it)
                }
                is RenestChatEntry.Assistant -> AssistantAvatar(busy = false)
                is RenestChatEntry.Failure -> MessageAvatar(scheme.error, scheme.onError) {
                    Icon(Icons.Default.ErrorOutline, null, Modifier.size(18.dp), tint = it)
                }
                is RenestChatEntry.Saved -> MessageAvatar(status.complete, Color.White) {
                    Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = it)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (entry is RenestChatEntry.User) "You" else "Shop Assistant",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (entry is RenestChatEntry.Failure) scheme.error else scheme.primary,
                )
                Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            }
        }
    }
}

@Composable
private fun WorkingBubble(review: XilogRenestReview) {
    val scheme = MaterialTheme.colorScheme
    val steps = review.steps
    DashboardSurfaceCard(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        contentPadding = PaddingValues(12.dp),
        shape = AssistantCardShape,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AssistantAvatar(busy = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KKCSpacing.xxs)) {
                Text("Shop Assistant", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    color = scheme.primary)
                steps.dropLast(1).forEach { step ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KKCSpacing.s)) {
                        Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp), tint = KKCThemeColors.statusColors.complete)
                        Text(step, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                val current = steps.lastOrNull() ?: if (review.saving) "Saving the remake sheet…" else "Thinking…"
                Text(current, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            }
        }
    }
}

@Composable
private fun ProposalCard(review: XilogRenestReview, proposal: XilogRenestProposal) {
    // A Supply detail section (`DetailSection`): accent bar + title, summary underneath, then the
    // controls on one row — preview switch beside the one filled action.
    val scheme = MaterialTheme.colorScheme
    val canSave = !review.busy && review.proposed && review.question == null
    val count = proposal.partNumbers.size
    val reference = proposal.sheets.firstOrNull { !it.program.endsWith("N.pgm", true) }
        ?: proposal.sheets.firstOrNull()
    val layout = proposal.layoutLabel()
    DashboardSurfaceCard(shape = AssistantCardShape, contentPadding = PaddingValues(16.dp)) {
        DashboardSectionHeader(
            title = "Remake sheet",
            subtitle = listOfNotNull(
                layout,
                "$count ${if (count == 1) "part" else "parts"} (" + proposal.partNumbers.joinToString(", ") { "#$it" } + ")",
                "skin pass added".takeIf { proposal.skinPassAdded },
            ).joinToString(" · "),
        )
        Spacer(Modifier.height(KKCSpacing.xxs))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KKCSpacing.m),
        ) {
            KKCSlidingPillRow(
                options = listOf(
                    KKCPillOption(if (reference != null) "Sheet ${reference.page}" else "Original", !review.proposed, { review.proposed = false }, enabled = !review.busy),
                    KKCPillOption("Remake", review.proposed, { review.proposed = true }, enabled = !review.busy),
                ),
                modifier = Modifier.weight(1f),
                fillWidth = true,
                persistKey = "renest-view",
            )
            Button(
                onClick = review::apply,
                enabled = canSave,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = AssistantFieldShape,
            ) {
                if (review.saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    Spacer(Modifier.size(KKCSpacing.s))
                    Text("Saving…")
                } else {
                    Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(KKCSpacing.s))
                    Text("Save remake sheet", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        if (proposal.first != null) {
            KKCSlidingPillRow(
                options = listOf(
                    KKCPillOption("A side", review.firstFace, { review.firstFace = true }, enabled = !review.busy),
                    KKCPillOption("Z Side", !review.firstFace, { review.firstFace = false }, enabled = !review.busy),
                ),
                fillWidth = true,
                persistKey = "renest-face",
            )
        }
        val hint = when {
            review.question != null -> "Answer the assistant or keep this remake to save it."
            !review.proposed -> "Showing the original program. Switch to Remake to save."
            else -> null
        }
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AssistantComposer(review: XilogRenestReview) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val newConversation = !review.continuing
    val limit = if (newConversation) MAX_RENEST_INSTRUCTION else MAX_RENEST_REPLY
    fun submit(text: String) {
        focus.clearFocus()
        review.send(text)
    }
    Surface(color = assistantBackground()) {
        Column {
            HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant.copy(alpha = 0.6f))
            // The portrait navbar floats over the bottom of this pane (and rides up with the keyboard),
            // so the composer sits above it like the parts table's bottom clearance; the composer's
            // background keeps running behind the glass. Landscape's rail is on the other side.
            Column(
                Modifier.fillMaxWidth().padding(start = KKCSpacing.l, end = KKCSpacing.l, top = KKCSpacing.s,
                    bottom = appNavBottomPadding(portrait = 148.dp, landscape = KKCSpacing.s)),
                verticalArrangement = Arrangement.spacedBy(KKCSpacing.s),
            ) {
                val chips = review.suggestions
                val keep = review.question != null && review.proposal != null && !review.busy
                if (chips.isNotEmpty() || keep || review.atLimit || review.savedTo != null) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(KKCSpacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (keep) AssistantChip("Keep this remake") { review.keepCurrent() }
                        chips.forEach { suggestion -> AssistantChip(suggestion) { submit(suggestion) } }
                        if (review.atLimit) {
                            Text("This conversation is full.", style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant)
                        }
                        if (review.atLimit || (review.savedTo == null && review.lastFailed && !review.busy)) {
                            TextButton(onClick = review::startOver, enabled = !review.busy) {
                                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.size(KKCSpacing.xs))
                                Text("Start over")
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(KKCSpacing.s)) {
                    val placeholder = when {
                        review.savedTo != null -> "Remake saved"
                        review.busy -> "The assistant is working…"
                        review.atLimit -> "Start over to keep chatting"
                        review.question != null -> "Reply to the assistant"
                        review.proposal != null -> "Ask for a change"
                        else -> "Tell the assistant how to re-nest these parts"
                    }
                    OutlinedTextField(
                        value = review.draft,
                        onValueChange = { review.draft = it.take(limit) },
                        enabled = review.canSend,
                        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        maxLines = 4,
                        shape = AssistantFieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit(review.draft) }),
                        modifier = Modifier.weight(1f),
                    )
                    // Same send control as the Supply comment composer.
                    FilledIconButton(
                        onClick = { submit(review.draft) },
                        enabled = review.canSend && review.draft.isNotBlank(),
                        modifier = Modifier.padding(bottom = 2.dp).size(52.dp),
                    ) {
                        if (review.busy) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(SupplySendIcon, contentDescription = "Send to the assistant")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantChip(label: String, onClick: () -> Unit) {
    SuggestionChip(
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        shape = AssistantFieldShape,
        colors = SuggestionChipDefaults.suggestionChipColors(
            containerColor = assistantBackground(),
            labelColor = MaterialTheme.colorScheme.primary,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.height(44.dp),
    )
}

@Composable
internal fun RenestBadPartsButton(haze: HazeState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Fixed deep red: white text keeps its contrast in dark themes, where the status red is pale.
    RenestButton("Re-Nest Bad Parts", Color(0xFFB91C1C), Color.White, haze, onClick, modifier)
}

/** Same button in the colour the picked parts are highlighted with. */
@Composable
internal fun RenestPickedPartsButton(haze: HazeState, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    RenestButton("Re-Nest $count ${if (count == 1) "Part" else "Parts"}", scheme.primary, scheme.onPrimary, haze, onClick, modifier)
}

@Composable
private fun RenestButton(label: String, fill: Color, ink: Color, haze: HazeState, onClick: () -> Unit, modifier: Modifier) {
    val shape = MaterialTheme.shapes.small
    val lowEnd = LocalLowEndMode.current
    val frosted = LocalKKCThemeTokens.current.frosted
    val background = if (lowEnd.blurDisabled) Modifier.background(fill) else {
        Modifier.frostedBlur(
            state = haze,
            backgroundColor = fill,
            blurRadius = frosted.blurDp.coerceAtLeast(1f).dp
        ).background(fill.copy(alpha = 0.94f))
    }
    Row(
        modifier.height(36.dp).clip(shape).then(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = KKCSpacing.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KKCSpacing.xs),
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
        Text(label, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}
