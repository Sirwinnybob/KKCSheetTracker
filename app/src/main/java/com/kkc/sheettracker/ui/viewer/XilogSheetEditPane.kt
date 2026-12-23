package com.kkc.sheettracker.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.mixservice.MAX_EDIT_INSTRUCTION
import com.kkc.sheettracker.data.mixservice.XilogSheetAction
import com.kkc.sheettracker.data.mixservice.XilogSheetDraft
import com.kkc.sheettracker.data.mixservice.XilogSheetFace
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import com.kkc.sheettracker.ui.theme.KKCSpacing
import kotlinx.coroutines.launch

/** A filter chip that stays readable over the sheet drawing. */
@Composable
internal fun PreviewChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val surface = MaterialTheme.colorScheme.surface
    FilterChip(selected, onClick, label, modifier, enabled, leadingIcon,
        colors = FilterChipDefaults.filterChipColors(containerColor = surface, disabledContainerColor = surface))
}

/** Offered while exactly one part is picked. Left and right are as the preview shows the part. */
@Composable
internal fun XilogTurnButton(onTurn: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        PreviewChip(selected = open, onClick = { open = true }, label = { Text("Rotate") })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf("180°" to 180, "90° left" to 90, "90° right" to 270).forEach { (label, degrees) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    open = false
                    onTurn(degrees)
                })
            }
        }
    }
}

/** On the sheet preview: what the unsaved edit does, and the only way to save it. */
@Composable
internal fun XilogSheetEditControls(review: XilogSheetEditReview, quiet: Boolean) {
    val draft = review.draft
    val working = review.working.takeUnless { quiet }
    if (draft == null && review.status == null && working == null) return
    var confirmSave by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    BackHandler(enabled = draft != null && !review.busy) { confirmDiscard = true }
    if (confirmSave && draft != null) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            title = { Text("Save with these warnings?") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(KKCSpacing.s)) { draft.warnings.forEach { Text(it) } }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSave = false
                    review.save(acceptWarnings = true)
                }) { Text("Save anyway") }
            },
            dismissButton = { TextButton(onClick = { confirmSave = false }) { Text("Go back") } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this edit?") },
            text = { Text("Nothing was saved. The program on the CNC stays as it is.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    review.discard()
                }) { Text("Discard edit") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    Surface(Modifier.widthIn(max = 620.dp), shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
            if (draft != null) {
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !review.proposed, enabled = !review.busy, onClick = { review.proposed = false },
                        label = { Text("Original") })
                    FilterChip(selected = review.proposed, enabled = !review.busy, onClick = { review.proposed = true },
                        label = { Text("Edited") })
                    TextButton(enabled = !review.busy && review.proposed && draft.canApply, onClick = {
                        if (draft.warnings.isEmpty()) review.save(acceptWarnings = false) else confirmSave = true
                    }) { Text("Save to program") }
                    TextButton(enabled = !review.busy, onClick = review::undo) { Text("Undo") }
                    TextButton(enabled = !review.busy, onClick = { confirmDiscard = true }) { Text("Discard") }
                }
                Column(Modifier.heightIn(max = 132.dp).verticalScroll(rememberScrollState())
                    .padding(start = 6.dp, end = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(sheetEditSummary(draft), style = MaterialTheme.typography.bodySmall)
                    draft.warnings.forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            (working ?: review.status)?.let { message ->
                Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                    if (working != null) CircularProgressIndicator(Modifier.padding(start = 6.dp).size(14.dp), strokeWidth = 2.dp)
                    Text(message, Modifier.weight(1f, fill = false).padding(horizontal = 6.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall)
                    if (working == null) TextButton(onClick = review::dismissStatus) { Text("Dismiss") }
                }
            }
        }
    }
}

internal fun sheetEditSummary(draft: XilogSheetDraft): String = listOfNotNull(
    draft.changes.size.takeIf { it > 1 }?.let { "$it changes. Last:" },
    draft.changes.lastOrNull(),
    draft.moved.takeIf { it.isNotEmpty() }?.let { "Labels and the printed sheet still show the old place of ${partList(it)}." },
    if (draft.canApply) null else "Saving is unavailable on this CNC.",
).joinToString(" ")

internal fun partList(numbers: List<Int>): String {
    val sorted = numbers.distinct().sorted()
    return if (sorted.size == 1) "part ${sorted.single()}"
    else if (sorted.size <= 12) "parts ${sorted.dropLast(1).joinToString(", ")} and ${sorted.last()}"
    else "${sorted.size} parts"
}

/** Shop Assistant and code of the sheet's programs, over the part list. */
@Composable
internal fun XilogSheetEditPane(panel: XilogSheetEditPanelState, modifier: Modifier = Modifier) {
    val review = panel.review
    val focus = LocalFocusManager.current
    fun collapse() {
        focus.clearFocus()
        panel.expanded = false
    }
    LaunchedEffect(review, review.saves) { review.open() }
    BackHandler(onBack = ::collapse)
    Surface(modifier.fillMaxSize().semantics { paneTitle = "Edit program" }, color = assistantBackground()) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = KKCSpacing.l, end = KKCSpacing.xs),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KKCSpacing.m)) {
                Text("Edit program", style = MaterialTheme.typography.titleLarge)
                KKCSlidingPillRow(
                    options = listOf(
                        KKCPillOption("Assistant", !panel.showCode, { panel.showCode = false }),
                        KKCPillOption("Code", panel.showCode, { panel.showCode = true }),
                    ),
                    modifier = Modifier.weight(1f),
                    fillWidth = true,
                    persistKey = "sheet-edit-view",
                )
                IconButton(onClick = ::collapse, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse program edit")
                }
            }
            HorizontalDivider()
            if (panel.showCode) SheetCode(panel, Modifier.fillMaxWidth().weight(1f))
            else SheetAssistant(review, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun SheetAssistant(review: XilogSheetEditReview, modifier: Modifier) {
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val last = review.log.size - 1 + if (review.asking) 1 else 0
    LaunchedEffect(last, review.steps.size) { if (last >= 0) list.animateScrollToItem(last) }
    fun submit() {
        focus.clearFocus()
        review.ask(review.input)
    }
    Column(modifier) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = list, contentPadding = PaddingValues(KKCSpacing.l),
            verticalArrangement = Arrangement.spacedBy(KKCSpacing.s)) {
            if (review.log.isEmpty() && !review.asking) item(key = "empty") {
                Text("Say what to change on this sheet: turn a part, move it, keep only one part, nest parts again, or " +
                    "change the code. Hold parts on the preview to point at them. Nothing is saved until you tap " +
                    "Save to program.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(review.log, key = { index, _ -> "log-$index" }) { _, entry -> ChatMessage(entry) }
            if (review.asking) item(key = "working") { WorkingBubble(review.steps, "Thinking…") }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.padding(start = KKCSpacing.l, end = KKCSpacing.l, top = KKCSpacing.s,
            bottom = appNavBottomPadding(portrait = 148.dp, landscape = KKCSpacing.s))) {
            AssistantInput(review.input, { review.input = it.take(MAX_EDIT_INSTRUCTION) }, enabled = !review.busy && !review.atLimit,
                busy = review.asking, placeholder = when {
                    review.atLimit -> "Save or discard this edit to keep chatting"
                    review.busy -> "The CNC is working…"
                    else -> "Tell the assistant what to change"
                }, onSend = ::submit)
        }
    }
}

private data class EditedLines(val back: Boolean, val start: Int, val end: Int, val expected: String)

@Composable
private fun SheetCode(panel: XilogSheetEditPanelState, modifier: Modifier) {
    val review = panel.review
    val current = review.current
    if (current == null) {
        Column(modifier.padding(KKCSpacing.l), horizontalAlignment = Alignment.CenterHorizontally) {
            if (review.busy) CircularProgressIndicator(Modifier.semantics { contentDescription = "Reading the program" })
            else {
                Text(review.status ?: "The program was not read.", textAlign = TextAlign.Center)
                TextButton(onClick = review::open) { Text("Retry") }
            }
        }
        return
    }
    val showBack = panel.showBack && current.faces.size > 1
    val face: XilogSheetFace = current.faces[if (showBack) 1 else 0]
    val lines = remember(face.source) { face.source.split('\n') }
    var selection by remember(face.source, showBack) { mutableStateOf<IntRange?>(null) }
    var editing by remember(face.source, showBack) { mutableStateOf<EditedLines?>(null) }
    var search by remember(review) { mutableStateOf("") }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    fun findNext() {
        val text = search.trim()
        if (text.isEmpty()) return
        val from = (selection?.first ?: 0)
        val found = (1..lines.size).map { (from + it - 1) % lines.size + 1 }
            .firstOrNull { lines[it - 1].contains(text, ignoreCase = true) } ?: return review.refuse("\"$text\" is not in ${face.program}.")
        selection = found..found
        scope.launch { list.scrollToItem((found - 3).coerceAtLeast(0)) }
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = KKCSpacing.l, vertical = KKCSpacing.s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KKCSpacing.s)) {
            if (current.faces.size > 1) {
                KKCSlidingPillRow(options = listOf(
                    KKCPillOption(current.faces[0].program.substringBeforeLast('.'), !showBack, { panel.showBack = false }),
                    KKCPillOption(current.faces[1].program.substringBeforeLast('.'), showBack, { panel.showBack = true }),
                ))
            }
            OutlinedTextField(search, { search = it.take(80) }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text("Find in ${face.program}", maxLines = 1) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onSearch = { findNext() }))
            TextButton(enabled = search.isNotBlank(), onClick = ::findNext) { Text("Next") }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = list) {
            itemsIndexed(lines) { index, line ->
                val number = index + 1
                val picked = selection?.contains(number) == true
                Row(Modifier.fillMaxWidth().background(if (picked) scheme.primaryContainer else scheme.surface.copy(alpha = 0f))
                    // The header sets the panel for the whole program and is not edited here.
                    .clickable(enabled = number > 1) {
                        val old = selection
                        selection = when {
                            old == null -> number..number
                            old.first == number && old.last == number -> null
                            old.first == old.last -> minOf(old.first, number)..maxOf(old.first, number)
                            else -> number..number
                        }
                    }.semantics { selected = picked }.padding(horizontal = KKCSpacing.l, vertical = 7.dp)) {
                    Text("$number", Modifier.width(52.dp), style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace, color = scheme.onSurfaceVariant)
                    Text(line.trimEnd('\r').ifEmpty { " " }, style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace, color = if (picked) scheme.onPrimaryContainer else scheme.onSurface)
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(start = KKCSpacing.l, end = KKCSpacing.l,
            bottom = appNavBottomPadding(portrait = 148.dp, landscape = KKCSpacing.s)),
            verticalAlignment = Alignment.CenterVertically) {
            val chosen = selection
            Text(if (chosen == null) "Tap a line to edit it, then another to take the lines between."
                else lineLabel(chosen).replaceFirstChar { it.uppercase() },
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = chosen != null && !review.busy, onClick = {
                val range = chosen ?: return@TextButton
                review.dismissStatus()
                editing = EditedLines(showBack, range.first, range.last,
                    lines.subList(range.first - 1, range.last).joinToString("\n"))
            }) { Text("Edit") }
        }
    }
    editing?.let { change ->
        EditLinesDialog(review, face.program, change, onDone = {
            editing = null
            selection = null
        }, onDismiss = { editing = null })
    }
}

private fun lineLabel(range: IntRange) =
    if (range.first == range.last) "line ${range.first}" else "lines ${range.first} to ${range.last}"

@Composable
private fun EditLinesDialog(review: XilogSheetEditReview, program: String, change: EditedLines, onDone: () -> Unit,
                            onDismiss: () -> Unit) {
    var text by remember(change) { mutableStateOf(change.expected.replace("\r", "")) }
    // The program keeps the line ends it has.
    val end = if ('\r' in change.expected) "\r\n" else "\n"
    fun send(replacement: String) {
        val lines = replacement.trimEnd('\n').replace("\n", end)
        val kept = if (lines.isNotEmpty() && change.expected.endsWith('\r')) lines + "\r" else lines
        review.code(XilogSheetAction.Code(change.back, change.start, change.end, change.expected, kept), onDone)
    }
    AlertDialog(
        onDismissRequest = { if (!review.busy) onDismiss() },
        title = { Text("$program, ${lineLabel(change.start..change.end)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(KKCSpacing.s)) {
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(max = 320.dp)
                    .semantics { contentDescription = "Program lines" },
                    enabled = !review.busy, textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
                (review.working ?: review.status)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = if (review.busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !review.busy && text.isNotBlank() && text != change.expected.replace("\r", ""),
                onClick = { send(text) }) { Text("Check and use") }
        },
        dismissButton = {
            Row {
                TextButton(enabled = !review.busy, onClick = { send("") }) { Text("Delete lines") }
                TextButton(enabled = !review.busy, onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
