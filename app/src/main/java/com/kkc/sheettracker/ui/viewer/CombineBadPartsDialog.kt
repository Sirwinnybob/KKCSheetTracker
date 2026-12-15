package com.kkc.sheettracker.ui.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.mixservice.RenestSheet
import com.kkc.sheettracker.data.models.PageMetadata
import com.kkc.sheettracker.data.mixfiles.sheetPages

internal fun matchingRemakeSheets(
    anchor: RenestSheet,
    pages: List<PageMetadata>,
    fromS2m: Boolean,
    marks: (Int) -> Set<Int>,
): List<RenestSheet> {
    val open = pages.singleOrNull { it.pageNumber == anchor.page } ?: return emptyList()
    fun programs(page: PageMetadata): List<String> {
        val files = sheetPages(listOf(page)).singleOrNull()?.pgmFiles ?: return emptyList()
        if (files.size == 1 && !page.doubleSided && files.first().endsWith("N.pgm", true)) return files
        val first = files.singleOrNull { it.endsWith("A.pgm", true) } ?: return emptyList()
        val finish = files.singleOrNull { it.endsWith("Z.pgm", true) || it.endsWith("B.pgm", true) }
            ?: return emptyList()
        return if (files.size == 2 && finish.dropLast(5).equals(first.dropLast(5), true)) listOf(finish, first)
            else emptyList()
    }
    val openFiles = programs(open)
    if (openFiles.none { it.equals(anchor.program, true) } || open.sheetDimensions == null ||
        (!fromS2m && open.ocrSource != "cv_placement")) return emptyList()
    val shopProgram = Regex("R[0-9]{6}[NZBA][.]pgm", RegexOption.IGNORE_CASE)
    val candidates = pages.mapNotNull { page ->
        if (page.pageNumber == anchor.page || page.trackingExcluded || page.hiddenInApp ||
            page.isPartListContinuation || page.sheetDimensions != open.sheetDimensions ||
            (!fromS2m && page.ocrSource != "cv_placement")) return@mapNotNull null
        val program = programs(page).firstOrNull() ?: return@mapNotNull null
        if (openFiles.any { it.equals(program, true) }) return@mapNotNull null
        if (!program.endsWith("N.pgm", true) || !anchor.program.endsWith("N.pgm", true)) {
            if (!shopProgram.matches(anchor.program) || !shopProgram.matches(program) ||
                !program.take(5).equals(anchor.program.take(5), true) ||
                program.take(7).equals(anchor.program.take(7), true)) return@mapNotNull null
        }
        val numbers = marks(page.pageNumber).sorted()
        if (numbers.isEmpty()) null else RenestSheet(page.pageNumber, program, numbers)
    }.distinctBy { it.program.lowercase() }.sortedBy { it.page }
    return if (candidates.isEmpty()) emptyList() else listOf(anchor) + candidates
}

@Composable
internal fun CombineBadPartsDialog(
    sheets: List<RenestSheet>,
    pages: List<PageMetadata>,
    onDismiss: () -> Unit,
    onThisSheet: () -> Unit,
    onPreview: (List<RenestSheet>, String) -> Unit,
) {
    var chosen by remember(sheets) {
        mutableStateOf(sheets.flatMap { s -> s.partNumbers.map { s.page to it } }.toSet())
    }
    var alongY by remember { mutableStateOf(false) }
    val groups = sheets.mapNotNull { sheet ->
        val numbers = sheet.partNumbers.filter { (sheet.page to it) in chosen }
        if (numbers.isEmpty()) null else sheet.copy(partNumbers = numbers)
    }
    val issue = when {
        groups.firstOrNull()?.page != sheets.first().page -> "Keep at least one part from the open sheet."
        groups.size < 2 -> "Select parts on at least two sheets."
        groups.size > 32 || chosen.size > 256 -> "Choose up to 32 sheets and 256 parts."
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Combine marked bad parts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Matching sheets in this run and material")
                if (groups.any { !it.program.endsWith("N.pgm", true) }) {
                    Text("This remake uses both faces. Review A and Z before saving.")
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    sheets.forEach { sheet ->
                        Text("Sheet ${sheet.page} · ${sheet.program}", style = MaterialTheme.typography.titleSmall)
                        val parts = pages.firstOrNull { it.pageNumber == sheet.page }?.parts.orEmpty()
                        sheet.partNumbers.forEach { number ->
                            val key = sheet.page to number
                            val checked = key in chosen
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked) {
                                    chosen = if (it) chosen + key else chosen - key
                                },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Checkbox(checked, onCheckedChange = null)
                                val part = parts.singleOrNull { it.number == number }
                                Text(listOfNotNull("Part #$number", part?.name?.takeIf { it.isNotBlank() },
                                    part?.cabNumber?.takeIf { it > 0 }?.let { "Cab $it" }).joinToString(" · "))
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!alongY, { alongY = false }, label = { Text("Fill along X") })
                    FilterChip(alongY, { alongY = true }, label = { Text("Fill along Y") })
                }
                Text(issue ?: "${chosen.size} parts from ${groups.size} sheets")
            }
        },
        confirmButton = {
            Button(enabled = issue == null, onClick = { onPreview(groups, if (alongY) "pack_y" else "pack") }) {
                Text("Preview remake")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = onThisSheet) { Text("This sheet only") }
            }
        },
    )
}
