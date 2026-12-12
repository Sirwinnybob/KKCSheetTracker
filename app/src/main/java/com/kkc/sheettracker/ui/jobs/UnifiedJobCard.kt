package com.kkc.sheettracker.ui.jobs

import com.kkc.sheettracker.ui.components.kkcCardFill
import com.kkc.sheettracker.ui.components.activeKKCGlass
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.data.models.StationProgress
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.ui.components.CountStatusChip
import com.kkc.sheettracker.ui.components.MaterialSegmentData
import com.kkc.sheettracker.ui.components.PinButton
import com.kkc.sheettracker.ui.components.ProgressCard
import com.kkc.sheettracker.ui.components.emptyProgressSegmentColor
import com.kkc.sheettracker.ui.components.tintedProgressTrackColor
import com.kkc.sheettracker.ui.components.StatusChip
import com.kkc.sheettracker.ui.components.StatusSummaryRow
import com.kkc.sheettracker.ui.components.parseJobLabelColor
import com.kkc.sheettracker.ui.hardwoods.toStatusCounts
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.components.kkcCardDepth
import com.kkc.sheettracker.ui.components.icons.ReferenceDeliverySheetIcon
import com.kkc.sheettracker.ui.components.icons.JobLabelsIcon

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedJobCard(
    modifier: Modifier = Modifier,
    model: UnifiedJobUiModel,
    adminMode: Boolean = false,
    sortByName: Boolean = false,
    onTogglePin: () -> Unit = {},
    onEditLabels: () -> Unit = {},
    dragModifier: Modifier = Modifier,
    /** Grip handle shown only when admin mode is on and this card can be reordered. */
    showDragHandle: Boolean = adminMode,
    // Grid view: job number, status chips and pin share the top line, the name gets its own
    // line (no marquee: it redrew the whole screen every vsync while idle), and every
    // variable-height section reserves space so all cards in a mode match height.
    gridLayout: Boolean = false,
    reservedStationRows: Int = 0,
    /** Deeper light-mode card depth (see kkcCardDepth); grid-view cards, including pinned ones. */
    lifted: Boolean = gridLayout,
    /** False when a container draws the depth instead (the pin flight's cross-faded copies). */
    showDepth: Boolean = true
) {
    val statusColors = KKCThemeColors.statusColors

    // For CNC/Hardwoods: used for segmented progress bar inside ProgressCard.
    // For Assembly/Specialty: not passed to ProgressCard (hidePrimaryProgressBar = true),
    // but computed here for count chips in headerActions.
    val statusCounts: StatusCounts? = remember(model.progressStyle) {
        when (val p = model.progressStyle) {
            is ProgressStyle.Cnc -> p.counts
            is ProgressStyle.Hardwoods -> p.counts.toStatusCounts()
            is ProgressStyle.Assembly -> StatusCounts(
                total = p.cncCounts.total + p.hardwoodCounts.totalPieces,
                complete = p.cncCounts.complete + p.hardwoodCounts.donePieces,
                bad = p.cncCounts.bad + p.hardwoodCounts.badPieces,
                skipped = p.cncCounts.skipped + p.hardwoodCounts.skippedPieces,
                notStarted = p.cncCounts.notStarted + p.hardwoodCounts.remainingPieces
            )
            is ProgressStyle.Specialty -> StatusCounts(
                total = p.totalItems.coerceAtLeast(0),
                complete = p.completedItems.coerceIn(0, p.totalItems.coerceAtLeast(0)),
                bad = 0,
                skipped = 0,
                notStarted = (p.totalItems - p.completedItems).coerceAtLeast(0)
            )
        }
    }

    val materialSegments: List<MaterialSegmentData>? = remember(model.progressStyle) {
        when (val p = model.progressStyle) {
            is ProgressStyle.Cnc -> p.materialSegments
            is ProgressStyle.Hardwoods -> p.docSegments
            else -> null
        }
    }

    val subtitle = remember(model.progressStyle) {
        when (val p = model.progressStyle) {
            is ProgressStyle.Cnc -> "${p.counts.complete}/${p.counts.total} complete"
            is ProgressStyle.Hardwoods -> "${p.counts.donePieces + p.counts.badPieces}/${p.counts.effectiveTotalPieces} pcs"
            is ProgressStyle.Assembly -> {
                if (p.bothModes) {
                    "CNC: ${p.cncCounts.complete}/${p.cncCounts.total} | HW: ${p.hardwoodCounts.donePieces}/${p.hardwoodCounts.totalPieces}"
                } else {
                    "${statusCounts?.complete ?: 0}/${statusCounts?.total ?: 0} items"
                }
            }
            is ProgressStyle.Specialty -> "${p.completedItems}/${p.totalItems} complete"
        }
    }

    val fraction = remember(model.progressStyle) {
        when (val p = model.progressStyle) {
            is ProgressStyle.Cnc -> p.fraction
            is ProgressStyle.Hardwoods -> p.fraction
            is ProgressStyle.Assembly -> {
                val total = p.cncCounts.total + p.hardwoodCounts.totalPieces
                if (total <= 0) 0f else (p.cncCounts.complete + p.hardwoodCounts.donePieces).toFloat() / total
            }
            is ProgressStyle.Specialty -> p.fraction
        }
    }

    // Assembly and Specialty use custom inline bars, not ProgressCard's built-in segmented bar
    val hidePrimary = model.progressStyle is ProgressStyle.Assembly ||
            model.progressStyle is ProgressStyle.Specialty
    val segmentedCounts = if (hidePrimary) null else statusCounts

    // CNC only: sheets still open in remake / custom (misc) materials. Re-nested sheets are
    // already excluded from counts.total, so a finished or re-nested material contributes 0
    // and its tag disappears.
    val openRemakeSheets = remember(model.progressStyle) {
        (model.progressStyle as? ProgressStyle.Cnc)?.materialSegments.orEmpty()
            .filter { it.isRemake }.sumOf { (it.counts.total - it.counts.complete).coerceAtLeast(0) }
    }
    val openCustomSheets = remember(model.progressStyle) {
        (model.progressStyle as? ProgressStyle.Cnc)?.materialSegments.orEmpty()
            .filter { it.isMisc }.sumOf { (it.counts.total - it.counts.complete).coerceAtLeast(0) }
    }
    // Finished in this mode: same size and grid spot (the board is the production order), but a
    // quiet surface and thin bar so the jobs with work left stand out. See kkc-layout-direction.
    val totalUnits = statusCounts?.total ?: 0
    val isFinished = totalUnits > 0 && fraction >= 0.999f
    val openUnits = statusCounts?.let { (it.total - it.complete).coerceAtLeast(0) } ?: 0
    val hasCover = model.onViewCoverSheetClick != null || model.badges.contains(JobBadge.HAS_DELIVERY_SHEET)

    // Every tag is always shown (the tag row wraps); level kept for the list layout's header row.
    val statusChips: @Composable RowScope.(Int) -> Unit = { level ->
        model.labels.forEach { label ->
            StatusChip(
                text = label.name,
                backgroundColor = parseJobLabelColor(label.colorHex),
                contentColor = Color.White
            )
        }

        // The lineup position used to be a "#N" chip here when sorted by name; LineupPositionBadge
        // now always leads the title, so it is not repeated as a tag.

        if (model.badges.contains(JobBadge.HIDDEN_IN_PRODUCTION)) {
            StatusChip(
                text = "Hidden in Production",
                backgroundColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        if (openRemakeSheets > 0 && level < 6) {
            CountStatusChip("Remake", openRemakeSheets, statusColors.remakeBg, forceFilled = true)
        }
        if (openCustomSheets > 0 && level < 5) {
            CountStatusChip("Custom", openCustomSheets, statusColors.miscBg, forceFilled = true)
        }

        // Count chips only for CNC and Hardwoods — Assembly/Specialty use inline bars
        if (statusCounts != null && (model.progressStyle is ProgressStyle.Cnc || model.progressStyle is ProgressStyle.Hardwoods)) {
            if (level < 2) {
                CountStatusChip(
                    label = "Done",
                    count = statusCounts.complete,
                    color = statusColors.completeBorder,
                    forceFilled = statusCounts.total > 0 && statusCounts.complete >= statusCounts.total
                )
            }
            if (statusCounts.bad > 0 && level < 4) {
                CountStatusChip("Bad", statusCounts.bad, statusColors.bad)
            }
            if (statusCounts.skipped > 0 && level < 3) {
                CountStatusChip("Skip", statusCounts.skipped, statusColors.skipBorder)
            }
            if (model.progressStyle is ProgressStyle.Cnc && statusCounts.reNested > 0 && level < 1) {
                CountStatusChip("Renested", statusCounts.reNested, statusColors.completeBg)
            }
        }
    }

    val cardControls: @Composable RowScope.() -> Unit = {
        if (hasCover) {
            JobCoverButton(quiet = isFinished, onClick = { model.onViewCoverSheetClick?.invoke() })
        }
        PinButton(isPinned = model.isPinned, onClick = onTogglePin)

        if (adminMode) {
            IconButton(onClick = onEditLabels) {
                Icon(JobLabelsIcon, contentDescription = "Edit Labels")
            }
        }
        if (adminMode && showDragHandle) {
            JobsReorderHandle(dragModifier)
        }
    }

    val cardShape = MaterialTheme.shapes.medium
    // Glass themes: the depth modifier makes the card frosted glass, so the card's own fills go
    // see-through (finished cards keep a light quiet wash over the glass).
    val glassOn = showDepth && activeKKCGlass() != null
    val quietSurface = if (glassOn) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            .compositeOver(MaterialTheme.colorScheme.surface)
    }
    ProgressCard(
        modifier = modifier
            // Same corner shape as the ProgressCard inside, so the depth's edge follows the card.
            .then(
                if (!showDepth) Modifier.clip(cardShape)
                else if (isFinished) Modifier.kkcCardDepth(cardShape, lifted = false, elevation = 1.dp)
                else Modifier.kkcCardDepth(cardShape, lifted = lifted)
            )
            .background(if (showDepth) kkcCardFill() else MaterialTheme.colorScheme.surface)
            .then(
                if (isFinished) Modifier
                else Modifier.border(2.dp, MaterialTheme.colorScheme.primary, cardShape)
            ),
        containerColorOverride = if (isFinished) quietSurface else if (glassOn) Color.Transparent else null,
        subtitleEmphasis = if (!isFinished && openUnits > 0) "$openUnits left" else null,
        progressBarHeight = if (isFinished) 4.dp else 10.dp,
        showStatusEdge = !isFinished,
        title = model.folderName,
        subtitle = subtitle,
        useBounceClick = true,
        fraction = fraction,
        expanded = false,
        onToggleExpanded = {},
        onClick = model.onCardClick,
        showBottomProgressBar = false,
        hidePrimaryProgressBar = hidePrimary,
        segmentedStatusCounts = segmentedCounts,
        materialSegments = materialSegments,
        showExpandToggle = false,
        titleContent = {
            val jobNumberStyle = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            if (gridLayout) {
                // Line 1: production-order position, job number, then Cover / pin / admin controls.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    model.lineupPosition?.let { LineupPositionBadge(position = it, quiet = isFinished) }
                    Text(
                        text = model.jobNumber,
                        style = jobNumberStyle,
                        color = if (isFinished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    cardControls()
                }
                // Always one line, even when blank, so every card in a mode keeps the same height.
                Text(
                    text = model.jobName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = if (isFinished) FontWeight.Medium else FontWeight.SemiBold
                    ),
                    color = if (isFinished) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Tags get their own row and wrap, so none is ever dropped for space. The row keeps
                // one chip line of height even when empty so cards in a mode stay aligned.
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 22.dp)
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    statusChips(0)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    model.lineupPosition?.let { LineupPositionBadge(position = it, quiet = isFinished) }
                    Text(text = model.jobNumber, style = jobNumberStyle, maxLines = 1)
                    if (model.jobName.isNotBlank()) {
                        Text(
                            text = "– ${model.jobName}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        headerActions = if (gridLayout) null else {
            {
                statusChips(0)
                cardControls()
            }
        },
        inlineContent = {
            // Assembly: dual-mode labeled progress bars (CNC blue | Hardwoods segmented)
            if (model.progressStyle is ProgressStyle.Assembly) {
                val p = model.progressStyle
                val cncStatusCounts = p.cncCounts
                val hwStatusCounts = StatusCounts(
                    total = p.hardwoodCounts.totalPieces,
                    complete = p.hardwoodCounts.donePieces,
                    bad = p.hardwoodCounts.badPieces,
                    skipped = p.hardwoodCounts.skippedPieces,
                    notStarted = p.hardwoodCounts.remainingPieces
                )
                Spacer(Modifier.height(4.dp))
                DualModeProgressBars(cncCounts = cncStatusCounts, hardwoodCounts = hwStatusCounts)
                Spacer(Modifier.height(4.dp))
            }

            // Specialty: per-station bars or single purple bar
            if (model.progressStyle is ProgressStyle.Specialty) {
                val p = model.progressStyle
                Spacer(Modifier.height(4.dp))
                Box {
                    // Invisible placeholder rows keep grid cards as tall as the job with the most stations.
                    if (gridLayout && reservedStationRows > 0) {
                        Box(Modifier.alpha(0f)) {
                            StationProgressBars(List(reservedStationRows) { StationProgress(station = "SAW", completed = 0, total = 0) })
                        }
                    }
                    when {
                        p.stationProgress.isNotEmpty() -> StationProgressBars(p.stationProgress)
                        p.totalItems > 0 -> {
                            val frac = p.fraction.coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = Color(0xFF7C3AED),
                                trackColor = tintedProgressTrackColor(Color(0xFF7C3AED))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    ) {
        if (model.progressStyle is ProgressStyle.Hardwoods) {
            val h = model.progressStyle
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusSummaryRow(statusCounts ?: h.counts.toStatusCounts())
                Text(
                    text = "Cutlists: ${h.docCount} + Rip Cut List",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** The job's spot in the production order (lineup), shown first on the card. */
@Composable
private fun LineupPositionBadge(position: Int, quiet: Boolean) {
    val container = if (quiet) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
    val content = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .widthIn(min = 24.dp)
            .background(container, CircleShape)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = position.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1
        )
    }
}

/** Opens the job's cover (delivery) sheet. Lives in the card header; History was removed. */
@Composable
private fun JobCoverButton(quiet: Boolean, onClick: () -> Unit) {
    val colors = if (quiet) {
        ButtonDefaults.outlinedButtonColors()
    } else {
        ButtonDefaults.filledTonalButtonColors()
    }
    val label: @Composable RowScope.() -> Unit = {
        Icon(
            imageVector = ReferenceDeliverySheetIcon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text("Cover", style = MaterialTheme.typography.labelLarge)
    }
    if (quiet) {
        OutlinedButton(
            onClick = onClick,
            colors = colors,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.height(36.dp),
            content = label
        )
    } else {
        FilledTonalButton(
            onClick = onClick,
            colors = colors,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.height(36.dp),
            content = label
        )
    }
}

// ─── Assembly: Dual-mode labeled progress bars ───────────────────────────────

@Composable
private fun DualModeProgressBars(
    cncCounts: StatusCounts,
    hardwoodCounts: StatusCounts
) {
    val cncColor = Color(0xFF2B6CB0)
    val hardwoodDone = Color(0xFF2F855A)
    val hardwoodBad = Color(0xFFC05621)
    val hardwoodSkipped = Color(0xFF718096)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "CNC",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = {
                    if (cncCounts.total <= 0) 0f
                    else cncCounts.complete.toFloat() / cncCounts.total.toFloat()
                },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = cncColor,
                trackColor = emptyProgressSegmentColor()
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Hardwoods",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            AssemblySegmentedHardwoodsBar(
                counts = hardwoodCounts,
                doneColor = hardwoodDone,
                badColor = hardwoodBad,
                skippedColor = hardwoodSkipped
            )
        }
    }
}

@Composable
private fun AssemblySegmentedHardwoodsBar(
    counts: StatusCounts,
    doneColor: Color,
    badColor: Color,
    skippedColor: Color
) {
    val total = counts.total.coerceAtLeast(0)
    val done = counts.complete.coerceIn(0, total)
    val bad = counts.bad.coerceIn(0, (total - done).coerceAtLeast(0))
    val skipped = counts.skipped.coerceIn(0, (total - done - bad).coerceAtLeast(0))
    val remaining = (total - done - bad - skipped).coerceAtLeast(0)

    if (total <= 0) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = emptyProgressSegmentColor(),
            shape = RoundedCornerShape(999.dp)
        ) {}
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
    ) {
        if (done > 0) Surface(Modifier.weight(done.toFloat()).fillMaxHeight(), color = doneColor) {}
        if (bad > 0) Surface(Modifier.weight(bad.toFloat()).fillMaxHeight(), color = badColor) {}
        if (skipped > 0) Surface(Modifier.weight(skipped.toFloat()).fillMaxHeight(), color = skippedColor) {}
        if (remaining > 0) Surface(
            Modifier.weight(remaining.toFloat()).fillMaxHeight(),
            color = emptyProgressSegmentColor()
        ) {}
    }
}

// ─── Specialty: Per-station progress bars ────────────────────────────────────

@Composable
private fun StationProgressBars(stationProgress: List<StationProgress>) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        stationProgress.forEach { sp ->
            val frac = if (sp.total <= 0) 0f else sp.completed.toFloat() / sp.total.toFloat()
            val barColor = stationBarColor(sp.station)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${stationDisplayName(sp.station)} · ${sp.completed}/${sp.total}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(110.dp)
                )
                LinearProgressIndicator(
                    progress = { frac.coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(8.dp),
                    color = barColor,
                    trackColor = tintedProgressTrackColor(barColor)
                )
            }
        }
    }
}

private fun stationDisplayName(station: String): String = when (station.uppercase()) {
    "SAW" -> "Saw"
    "ASSEMBLY", "ASSM" -> "Assembly"
    "HARDWOODS", "HW" -> "Hardwoods"
    "SPECIALTY", "SPEC" -> "Specialty"
    "CNC" -> "CNC"
    "EDGE_BANDER", "EDGE" -> "Edge Bander"
    "DELIVERY" -> "Delivery"
    else -> station
}

internal fun stationBarColor(station: String): Color = when (station.uppercase()) {
    "SAW" -> Color(0xFFD97706)
    "ASSEMBLY", "ASSM" -> Color(0xFF2563EB)
    "HARDWOODS", "HW" -> Color(0xFF16A34A)
    "SPECIALTY", "SPEC" -> Color(0xFF7C3AED)
    "CNC" -> Color(0xFF6366F1)
    "EDGE_BANDER", "EDGE" -> Color(0xFF0891B2)
    "DELIVERY" -> Color(0xFF16A34A)
    else -> Color(0xFF6366F1)
}
