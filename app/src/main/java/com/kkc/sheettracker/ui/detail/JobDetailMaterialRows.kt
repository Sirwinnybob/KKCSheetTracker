package com.kkc.sheettracker.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.cnc.CncMachine
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.ui.cnc.cncMachineAccent
import com.kkc.sheettracker.ui.cnc.cncPillMachineFor
import com.kkc.sheettracker.ui.components.CountStatusChip
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.PageStatusBar
import com.kkc.sheettracker.ui.components.StatusChip
import com.kkc.sheettracker.ui.theme.KKCThemeColors

/** Job detail groups, in the order they are shown. Work still open always comes first. */
internal enum class JobDetailGroup(val title: String) {
    IN_PROGRESS("In progress"),
    NOT_STARTED("Not started"),
    DONE("Done")
}

/** Done = every sheet complete or re-nested; in progress = anything touched; else not started. */
internal fun jobDetailGroupOf(counts: StatusCounts): JobDetailGroup = when {
    counts.total > 0 && counts.complete + counts.reNested >= counts.total -> JobDetailGroup.DONE
    counts.complete + counts.bad + counts.skipped + counts.reNested > 0 -> JobDetailGroup.IN_PROGRESS
    else -> JobDetailGroup.NOT_STARTED
}

/**
 * Mix rows used to read "19mm Pre_FinishedMix - 19mm Pre_Finished". The material name is shown once
 * and the mix becomes a chip: "MIX" when the mix is just "<material>Mix", else what is left of its
 * title ("Mix 2", or the whole title when it does not start with the material name).
 */
internal fun jobDetailMixChipLabel(mixTitle: String, materialName: String): String {
    if (!mixTitle.startsWith(materialName, ignoreCase = true)) return mixTitle.trim().ifBlank { "MIX" }
    val rest = mixTitle.substring(materialName.length).trim().trimStart('-', '_', ' ', '·').trim()
    return when {
        rest.isBlank() || rest.equals("mix", ignoreCase = true) -> "MIX"
        else -> rest
    }
}

/** Everything one Job detail row draws. Built in the screen from the same data the old cards used. */
internal data class JobDetailRowModel(
    val key: String,
    val materialName: String,
    val mixChip: String?,
    val machine: CncMachine?,
    val flags: List<String>,
    val counts: StatusCounts,
    val pageCount: Int,
    val statusOfPage: (Int) -> SheetStatus,
    val pendingBadPartCount: Int,
    val showReportBadParts: Boolean,
    /** Open remake/misc material: the row keeps its tag color while sheets remain. */
    val tagLabel: String?,
    val tagColor: Color?,
    val catalogNotice: String?,
) {
    val group: JobDetailGroup get() = jobDetailGroupOf(counts)
}

@Composable
internal fun JobDetailGroupHeader(group: JobDetailGroup, count: Int) {
    Row(
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(group.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "$count material${if (count == 1) "" else "s"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** "9 / 38 sheets complete · 29 left · 7 materials", plus bad/skip counts when there are any. */
@Composable
internal fun JobDetailSummaryLine(totals: StatusCounts, materialCount: Int) {
    val colors = KKCThemeColors.statusColors
    val left = (totals.total - totals.complete - totals.reNested).coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "${totals.complete} / ${totals.total}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            "sheets complete ·",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            if (left > 0) "$left left" else "all done",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "· $materialCount material${if (materialCount == 1) "" else "s"}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (totals.bad > 0) CountStatusChip("Bad", totals.bad, colors.bad)
        if (totals.skipped > 0) CountStatusChip("Skip", totals.skipped, colors.skipBorder)
        if (totals.reNested > 0) CountStatusChip("Renested", totals.reNested, colors.completeBg)
    }
}

/**
 * One material (or one mix of it) as a 64dp row: machine dot, name with MIX/tag chips, the per-sheet
 * status bar, count, bad/skip chips and a chevron. Finished rows go quiet but keep their spot.
 */
@Composable
internal fun JobDetailMaterialRow(
    model: JobDetailRowModel,
    onClick: () -> Unit,
    onReportBadParts: (() -> Unit)?,
    onRetryCatalog: () -> Unit,
) {
    val colors = KKCThemeColors.statusColors
    val done = model.group == JobDetailGroup.DONE
    val surface = MaterialTheme.colorScheme.surface
    val container = when {
        model.tagColor != null && !done -> model.tagColor.copy(alpha = 0.22f).compositeOver(surface)
        done -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f).compositeOver(surface)
        else -> surface
    }
    val shape = RoundedCornerShape(14.dp)
    val shadowsOff = LocalLowEndMode.current.shadowsDisabled
    Surface(
        shape = shape,
        color = container,
        shadowElevation = if (done || shadowsOff) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (done || shadowsOff) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
                else Modifier
            )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val dot = model.machine?.let { m -> cncPillMachineFor(m.displayName)?.let(::cncMachineAccent) }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(dot ?: Color.Transparent, CircleShape)
                )
                Column(
                    modifier = Modifier.weight(0.46f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            model.materialName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (done) FontWeight.SemiBold else FontWeight.Bold,
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        model.mixChip?.let {
                            StatusChip(
                                text = it,
                                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (model.tagLabel != null && model.tagColor != null) {
                            StatusChip(text = model.tagLabel, backgroundColor = model.tagColor, contentColor = Color(0xFF1B1B1F))
                        }
                    }
                    val subtitle = listOfNotNull(model.machine?.displayName).plus(model.flags).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                PageStatusBar(
                    pageCount = model.pageCount,
                    getStatus = model.statusOfPage,
                    modifier = Modifier
                        .weight(0.38f)
                        .height(if (done) 6.dp else 10.dp)
                )
                Text(
                    "${model.counts.complete}/${model.counts.total}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.width(52.dp)
                )
                if (model.counts.bad > 0) CountStatusChip("Bad", model.counts.bad, colors.bad)
                if (model.counts.skipped > 0) CountStatusChip("Skip", model.counts.skipped, colors.skipBorder)
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (model.showReportBadParts && onReportBadParts != null) {
                TextButton(
                    onClick = onReportBadParts,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.bad),
                    modifier = Modifier
                        .padding(start = 30.dp)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        "Report ${model.pendingBadPartCount} Bad Part${if (model.pendingBadPartCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            model.catalogNotice?.let { notice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 36.dp, end = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        notice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryCatalog, modifier = Modifier.heightIn(min = 44.dp)) { Text("Retry") }
                }
            }
        }
    }
}
