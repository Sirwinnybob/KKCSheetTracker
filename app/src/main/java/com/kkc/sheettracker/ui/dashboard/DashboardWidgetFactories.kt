package com.kkc.sheettracker.ui.dashboard

import com.kkc.sheettracker.ui.components.AppContentScaffold
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import com.kkc.sheettracker.ui.theme.KKCAlpha
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.models.AssemblyJobCard
import com.kkc.sheettracker.data.models.DashboardRecentMaterialItem
import com.kkc.sheettracker.data.models.DashboardUiModel
import com.kkc.sheettracker.data.models.HardwoodJobSummary
import com.kkc.sheettracker.data.models.HardwoodStatusCounts
import com.kkc.sheettracker.data.models.SUPPLY_STATUS_PRIORITY
import com.kkc.sheettracker.data.models.ScanStatus
import com.kkc.sheettracker.data.models.StatusCounts
import com.kkc.sheettracker.data.models.SupplyCategory
import com.kkc.sheettracker.data.models.SupplyItem
import com.kkc.sheettracker.data.models.SpecialtyJobCard
import com.kkc.sheettracker.ui.components.KKCBrandedTitle
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.MarkdownText
import com.kkc.sheettracker.ui.components.StatusChip
import com.kkc.sheettracker.ui.components.TopBarClock
import com.kkc.sheettracker.ui.components.headerBackground
import com.kkc.sheettracker.ui.components.icons.DashboardQualityIcon
import com.kkc.sheettracker.ui.components.icons.DashboardRemainingIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetCheckIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetCrackIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetSkipIcon
import com.kkc.sheettracker.ui.components.icons.DashboardSheetStackIcon
import com.kkc.sheettracker.ui.components.icons.NavJobsSelected
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.supply.supplyStatusColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import kotlin.math.roundToInt
import com.kkc.sheettracker.ui.effects.themeEffectsLedge

fun buildCncDashboardWidgets(
    dashboard: DashboardUiModel
): List<DashboardWidgetModel> {
    val completionFraction = safeFraction(dashboard.completedSheets, dashboard.totalSheets)
    val alertAccent = qualityAccent(
        badCount = dashboard.badPartsSheets,
        skippedCount = dashboard.skippedSheets
    )
    val hasQualityAlerts = dashboard.badPartsSheets > 0 || dashboard.skippedSheets > 0
    val remaining = remainingCount(dashboard.completedSheets, dashboard.totalSheets)

    return listOfNotNull(
        DashboardWidgetModel.SummaryBand(
            key = "cnc-summary",
            title = "Overall progress · CNC",
            primaryValue = "${dashboard.completedSheets} of ${dashboard.totalSheets} sheets",
            percentLabel = percentLabel(completionFraction),
            progressFraction = completionFraction,
            chips = summaryChips(
                done = dashboard.completedSheets,
                remaining = remaining,
                bad = dashboard.badPartsSheets,
                skipped = dashboard.skippedSheets,
                jobs = dashboard.totalJobs
            ),
            qualityClearLabel = if (hasQualityAlerts) null else "Quality: no alerts",
            accent = alertAccent
        ),
        if (!hasQualityAlerts) null else DashboardWidgetModel.AlertBlock(
            key = "cnc-alert",
            title = "Quality Review",
            message = buildQualityAlertMessage(
                badCount = dashboard.badPartsSheets,
                skippedCount = dashboard.skippedSheets
            ),
            accent = alertAccent,
            icon = DashboardQualityIcon
        ),
        DashboardWidgetModel.RecentItemsBlock(
            key = "cnc-recents",
            title = "Recent In-Progress Materials",
            items = dashboard.recentInProgressMaterials
                .sortedByDescending(DashboardRecentMaterialItem::lastTouchedAtMs)
                .map(::toRecentItemModel),
            icon = DashboardSheetStackIcon
        )
    )
}

/**
 * CNC jobs with sheets still open, in production (lineup) order, from the cache index the Jobs
 * board uses. [liveCounts] mirrors the Jobs board's live overlay: (folder, canonical total) ->
 * counts, or null to fall back to the index snapshot.
 */
fun buildCncJobsInProgress(
    infos: List<com.kkc.sheettracker.data.unified.UnifiedJobInfo>,
    liveCounts: (folderName: String, canonicalTotal: Int) -> StatusCounts? = { _, _ -> null }
): List<DashboardJobProgressRow> = infos
    .mapNotNull { info ->
        val cnc = info.indexProgress?.cnc ?: return@mapNotNull null
        val live = liveCounts(info.folderName, cnc.totalSheets)?.takeIf { it.total > 0 }
        val total = live?.total ?: (cnc.totalSheets - cnc.renested)
        val complete = live?.complete ?: cnc.done
        if (total <= 0 || complete >= total) return@mapNotNull null
        DashboardJobProgressRow(
            folderName = info.folderName,
            jobNumber = info.jobNumber.ifBlank { info.folderName },
            jobName = info.jobName,
            lineupPosition = info.lineupPosition,
            complete = complete,
            total = total
        )
    }
    .sortedWith(compareBy(nullsLast()) { it.lineupPosition })

fun buildHardwoodsDashboardWidgets(
    totalJobs: Int,
    totalCounts: HardwoodStatusCounts,
    recentJobs: List<DashboardProgressItemModel>
): List<DashboardWidgetModel> {
    val completionFraction = safeFraction(totalCounts.donePieces, totalCounts.totalPieces)
    val remainingPieces = remainingCount(totalCounts.donePieces, totalCounts.totalPieces)
    val alertAccent = qualityAccent(
        badCount = totalCounts.badPieces,
        skippedCount = totalCounts.skippedPieces
    )
    val hasQualityAlerts = totalCounts.badPieces > 0 || totalCounts.skippedPieces > 0

    return listOfNotNull(
        DashboardWidgetModel.SummaryBand(
            key = "hardwoods-summary",
            title = "Overall progress · Hardwoods",
            primaryValue = "${totalCounts.donePieces} of ${totalCounts.totalPieces} pieces",
            percentLabel = percentLabel(completionFraction),
            progressFraction = completionFraction,
            chips = summaryChips(
                done = totalCounts.donePieces,
                remaining = remainingPieces,
                bad = totalCounts.badPieces,
                skipped = totalCounts.skippedPieces,
                jobs = totalJobs,
                flagListsAvailable = false
            ),
            qualityClearLabel = if (hasQualityAlerts) null else "Quality: no alerts",
            accent = alertAccent
        ),
        if (!hasQualityAlerts) null else DashboardWidgetModel.AlertBlock(
            key = "hardwoods-alert",
            title = "Quality Review",
            message = buildHardwoodsQualityMessage(
                badPieces = totalCounts.badPieces,
                skippedPieces = totalCounts.skippedPieces
            ),
            accent = alertAccent,
            icon = DashboardQualityIcon
        ),
        DashboardWidgetModel.RecentItemsBlock(
            key = "hardwoods-recents",
            title = "Recent Jobs",
            items = recentJobs,
            emptyMessage = "No recent hardwood jobs yet.",
            icon = NavJobsSelected
        )
    )
}

fun buildAssemblyDashboardWidgets(
    cards: List<AssemblyJobCard>,
    specialtyStatus: ScanStatus,
    specialtySummary: SpecialtySummary,
    totalCabinets: Int
): List<DashboardWidgetModel> {
    val totalCncSheets = cards.sumOf { it.cncSummary.totalSheets }
    val completedCncSheets = cards.sumOf { it.cncSummary.completedSheets }
    val completionFraction = safeFraction(completedCncSheets, totalCncSheets)
    val specialtyJobCount = specialtySummary.jobCount
    val completedSpecialtyItems = specialtySummary.completedItems
    val totalSpecialtyItems = specialtySummary.totalItems

    return listOf(
        DashboardWidgetModel.Hero(
            key = "assembly-hero",
            title = "Assembly Overview",
            primaryValue = "$totalCabinets ${pluralize("cabinet", totalCabinets)}",
            secondaryValue = "${cards.size} ${pluralize("job", cards.size)} in view",
            tertiaryValue = if (totalCncSheets > 0) {
                "$completedCncSheets of $totalCncSheets CNC sheets complete"
            } else {
                "CNC progress is ready to populate"
            },
            progressFraction = completionFraction,
            accent = if (cards.isEmpty()) DashboardAccent.NEUTRAL else DashboardAccent.INFO
        ),
        DashboardWidgetModel.AlertBlock(
            key = "assembly-specialty",
            title = "Specialty",
            message = buildSpecialtyMessage(
                specialtyStatus = specialtyStatus,
                jobCount = specialtyJobCount,
                completedItems = completedSpecialtyItems,
                totalItems = totalSpecialtyItems
            ),
            supportingText = buildSpecialtySupportingText(
                specialtyStatus = specialtyStatus,
                jobCount = specialtyJobCount
            ),
            accent = specialtyAccent(specialtyStatus, completedSpecialtyItems, totalSpecialtyItems)
        ),
        DashboardWidgetModel.JobsBlock(
            key = "assembly-jobs",
            title = "Assembly Jobs",
            items = cards.map(::toAssemblyJobItemModel),
            summary = "${cards.size} ${pluralize("job", cards.size)} • $totalCabinets ${pluralize("cabinet", totalCabinets)}",
            icon = NavJobsSelected
        )
    )
}

fun buildSpecialtyDashboardWidgets(
    totalJobs: Int,
    totalItems: Int,
    completedItems: Int,
    recentJobs: List<DashboardProgressItemModel>,
    jobItems: List<DashboardProgressItemModel>,
    inProgressItems: List<DashboardProgressItemModel>
): List<DashboardWidgetModel> {
    val completionFraction = safeFraction(completedItems, totalItems)
    val remainingItems = remainingCount(completedItems, totalItems)
    return listOf(
        DashboardWidgetModel.Hero(
            key = "specialty-hero",
            title = "Specialty Overview",
            primaryValue = "$completedItems of $totalItems items",
            secondaryValue = "${totalJobs} ${pluralize("job", totalJobs)} tracked",
            tertiaryValue = progressSummary(completionFraction),
            progressFraction = completionFraction,
            accent = if (totalItems > 0 && completedItems >= totalItems) DashboardAccent.SUCCESS else DashboardAccent.INFO
        ),
        DashboardWidgetModel.StatsRow(
            key = "specialty-stats",
            stats = listOf(
                DashboardStatModel(
                    label = "Complete",
                    value = completedItems.toString(),
                    supportingText = "$totalItems total",
                    accent = DashboardAccent.SUCCESS,
                    icon = DashboardSheetCheckIcon
                ),
                DashboardStatModel(
                    label = "Remaining",
                    value = remainingItems.toString(),
                    accent = if (remainingItems > 0) DashboardAccent.WARNING else DashboardAccent.NEUTRAL,
                    icon = DashboardRemainingIcon
                ),
                DashboardStatModel(
                    label = "Jobs",
                    value = totalJobs.toString(),
                    accent = DashboardAccent.INFO,
                    icon = NavJobsSelected
                )
            )
        ),
        DashboardWidgetModel.RecentItemsBlock(
            key = "specialty-in-progress",
            title = "Recent In-Progress Items",
            items = inProgressItems,
            emptyMessage = "No in-progress specialty items yet.",
            icon = DashboardRemainingIcon
        ),
        DashboardWidgetModel.JobsBlock(
            key = "specialty-recents",
            title = "Recent Jobs",
            items = recentJobs,
            summary = "${recentJobs.size} ${pluralize("job", recentJobs.size)} shown",
            emptyMessage = "No specialty jobs found yet.",
            icon = NavJobsSelected
        ),
        DashboardWidgetModel.JobsBlock(
            key = "specialty-jobs",
            title = "All Jobs",
            items = jobItems,
            summary = "${jobItems.size} ${pluralize("job", jobItems.size)}",
            icon = NavJobsSelected
        )
    )
}

fun buildSupplyCategoryWidgets(
    category: SupplyCategory,
    items: List<SupplyItem>,
    isSubscribed: Boolean,
    notificationCount: Int,
    onAddItem: (() -> Unit)? = null
): List<DashboardWidgetModel> {
    val sortedItems = items.sortedWith(
        compareBy<SupplyItem>(
            { SUPPLY_STATUS_PRIORITY[it.status] ?: Int.MAX_VALUE },
            { it.name.lowercase() }
        )
    )
    val urgentCount = sortedItems.count { (SUPPLY_STATUS_PRIORITY[it.status] ?: Int.MAX_VALUE) <= 3 }
    val categoryAccent = when {
        urgentCount > 0 -> DashboardAccent.WARNING
        isSubscribed -> DashboardAccent.INFO
        else -> DashboardAccent.NEUTRAL
    }

    return listOf(
        DashboardWidgetModel.Hero(
            key = "supply-hero-${category.id}",
            title = "${category.name} Overview",
            primaryValue = "${sortedItems.size} ${pluralize("item", sortedItems.size)}",
            secondaryValue = if (isSubscribed) "Subscribed for updates" else "Not subscribed for updates",
            tertiaryValue = if (notificationCount > 0) {
                "$notificationCount ${pluralize("notification", notificationCount)} waiting"
            } else {
                "No active notifications"
            },
            accent = categoryAccent
        ),
        DashboardWidgetModel.InventoryBlock(
            key = "supply-inventory-${category.id}",
            title = category.name,
            subtitle = if (isSubscribed) "Watching this category" else "Category overview",
            items = sortedItems.map(::toInventoryItemModel),
            summary = buildSupplySummary(
                itemCount = sortedItems.size,
                urgentCount = urgentCount,
                notificationCount = notificationCount
            ),
            onHeaderAction = onAddItem
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardShell(
    title: String,
    subtitle: String? = null,
    loading: Boolean,
    /** False hides the full-width progress bar while loading. */
    showLoadingBar: Boolean = true,
    errorMessage: String? = null,
    emptyMessage: String? = null,
    hasContent: Boolean = true,
    scrollable: Boolean = true,
    topBarActions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    AppContentScaffold(
        topBar = {
            KKCTopAppBar(
                title = {
                    if (!subtitle.isNullOrBlank()) {
                        KKCBrandedTitle()
                    } else {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                    }
                },
                actions = {
                    topBarActions()
                    TopBarClock()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = floatingActionButton
    ) { padding ->
        val backgroundBrush = if (LocalKKCIsDarkTheme.current) {
            androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    androidx.compose.ui.graphics.Color.Black,
                    androidx.compose.ui.graphics.Color.Black
                )
            )
        } else {
            androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
        Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(backgroundBrush)
        ) {
            Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .then(
                        if (scrollable) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (loading && showLoadingBar) {
                    LinearProgressIndicator(modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                }
                if (!errorMessage.isNullOrBlank()) {
                    Surface(shape = MaterialTheme.shapes.medium) {
                        Column(
                            modifier = androidx.compose.ui.Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Unable to load dashboard", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Text(errorMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (!loading && !hasContent && emptyMessage != null) {
                    Surface(shape = MaterialTheme.shapes.medium) {
                        Column(
                            modifier = androidx.compose.ui.Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    content()
                }
            }
        }
    }
}

/** One headline count in the summary band ("359 done"); tappable when it opens a flagged list. */
@Composable
private fun SummaryChip(stat: DashboardStatModel, onClick: (() -> Unit)?) {
    val accentColor = if (stat.accent == DashboardAccent.NEUTRAL) {
        MaterialTheme.colorScheme.onSurface
    } else {
        DashboardSurfaceDefaults.accentColor(stat.accent)
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = accentColor,
        modifier = Modifier
            .height(44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            stat.icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) }
            Text(stat.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(stat.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Collapsed Quality Review: one dark chip while there are no bad/skipped alerts. */
@Composable
private fun QualityClearChip(label: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = Modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                DashboardQualityIcon,
                contentDescription = null,
                tint = KKCThemeColors.statusColors.completeBg,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardWidgetRenderer(
    widgets: List<DashboardWidgetModel>,
    onStatAction: (DashboardStatAction) -> Unit = {},
    onItemClick: (DashboardItemModel) -> Unit = {},
    onItemLongPress: ((DashboardItemModel) -> Unit)? = null,
    onAlertAction: (() -> Unit)? = null
) {
    val lowEnd = LocalLowEndMode.current
    if (widgets.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        widgets.forEach { widget ->
            when (widget) {
                is DashboardWidgetModel.Hero -> DashboardHeroSurface(accent = widget.accent) {
                    // In bold mode the card background is a team gradient, not colorScheme.surface,
                    // so onSurfaceVariant (tuned for a light/dark neutral surface) can lose contrast.
                    // DashboardHeroSurface provides a contrasting LocalContentColor for bold mode;
                    // muting via alpha on that (instead of hardcoding onSurfaceVariant) keeps the
                    // secondary/tertiary text visible against either background.
                    val boldMode = LocalKKCThemeTokens.current.boldMode
                    val mutedContentColor = if (boldMode) {
                        LocalContentColor.current.copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        widget.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    )
                    Text(
                        widget.primaryValue,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    widget.secondaryValue?.let {
                        Text(it, color = mutedContentColor)
                    }
                    widget.tertiaryValue?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedContentColor
                        )
                    }
                    widget.progressFraction?.let { fraction ->
                        val animSpec = if (lowEnd.animationsDisabled) snap<Float>() else spring(
                            stiffness = Spring.StiffnessLow,
                            dampingRatio = Spring.DampingRatioNoBouncy
                        )
                        val animatedFraction by animateFloatAsState(
                            targetValue = fraction,
                            animationSpec = animSpec,
                            label = "widgetProgressFraction"
                        )
                        LinearProgressIndicator(progress = { animatedFraction }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                    }
                }

                is DashboardWidgetModel.SummaryBand -> DashboardHeroSurface(accent = widget.accent) {
                    val boldMode = LocalKKCThemeTokens.current.boldMode
                    val mutedContentColor = if (boldMode) {
                        LocalContentColor.current.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                widget.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = mutedContentColor
                            )
                            Text(
                                widget.primaryValue,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            widget.percentLabel,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    val animSpec = if (lowEnd.animationsDisabled) snap<Float>() else spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioNoBouncy
                    )
                    val animatedFraction by animateFloatAsState(
                        targetValue = widget.progressFraction,
                        animationSpec = animSpec,
                        label = "summaryProgressFraction"
                    )
                    LinearProgressIndicator(progress = { animatedFraction }, modifier = Modifier.fillMaxWidth())
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        widget.chips.forEach { stat -> SummaryChip(stat = stat, onClick = stat.action?.let { a -> { onStatAction(a) } }) }
                        widget.qualityClearLabel?.let { QualityClearChip(it) }
                    }
                }

                is DashboardWidgetModel.StatsRow -> DashboardSurfaceCard {
                    DashboardStatRowSurface {
                        widget.stats.forEach { stat ->
                            val statModifier = if (stat.action != null) {
                                androidx.compose.ui.Modifier
                                    .weight(1f)
                                    .clickable { onStatAction(stat.action) }
                            } else {
                                androidx.compose.ui.Modifier.weight(1f)
                            }
                            Surface(
                                shape = DashboardSurfaceDefaults.sectionShape,
                                modifier = statModifier,
                                color = DashboardSurfaceDefaults.accentWash(stat.accent)
                            ) {
                                Column(
                                    modifier = androidx.compose.ui.Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stat.value,
                                            modifier = Modifier.weight(1f),
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            color = DashboardSurfaceDefaults.accentColor(stat.accent)
                                        )
                                        stat.icon?.let {
                                            Icon(
                                                imageVector = it,
                                                contentDescription = null,
                                                tint = DashboardSurfaceDefaults.accentColor(stat.accent),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        stat.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    stat.supportingText?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                is DashboardWidgetModel.AlertBlock -> DashboardSurfaceCard(accent = widget.accent) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            widget.icon?.let { DashboardHeaderIcon(it) }
                            Text(widget.title, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        }
                        Text(widget.message)
                        widget.supportingText?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (onAlertAction != null) {
                            TextButton(onClick = onAlertAction) { Text("Open") }
                        }
                    }
                }

                is DashboardWidgetModel.RecentItemsBlock -> DashboardSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DashboardSectionHeader(title = widget.title, icon = widget.icon)
                        if (widget.items.isEmpty()) {
                            Text(widget.emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            widget.items.forEach { item ->
                                DashboardSurfaceCard(
                                    accent = item.accent,
                                    modifier = androidx.compose.ui.Modifier.combinedClickable(
                                        onClick = { onItemClick(item) },
                                        onLongClick = { onItemLongPress?.invoke(item) }
                                    ),
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Text(item.title, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                    Text(
                                        item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    item.supportingText?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                is DashboardWidgetModel.JobsBlock -> DashboardSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DashboardSectionHeader(title = widget.title, subtitle = widget.summary, icon = widget.icon)
                        if (widget.items.isEmpty()) {
                            Text(widget.emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            widget.items.forEach { item ->
                                DashboardSurfaceCard(
                                    accent = item.accent,
                                    modifier = androidx.compose.ui.Modifier.combinedClickable(
                                        onClick = { onItemClick(item) },
                                        onLongClick = { onItemLongPress?.invoke(item) }
                                    ),
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Text(item.title, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                    Text(
                                        item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    item.supportingText?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                is DashboardWidgetModel.InventoryBlock -> DashboardSurfaceCard(contentPadding = PaddingValues(0.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                DashboardSectionHeader(title = widget.title, subtitle = widget.subtitle)
                                widget.summary?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            widget.onHeaderAction?.let { action ->
                                TextButton(
                                    onClick = action,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Item", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        if (widget.items.isEmpty()) {
                            Text(widget.emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            widget.items.forEach { item ->
                                HighDensityInventoryItemRow(
                                    item = item,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongPress?.invoke(item) }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

private fun toRecentItemModel(item: DashboardRecentMaterialItem): DashboardProgressItemModel {
    val fraction = if (item.completionFraction > 0f) {
        item.completionFraction.coerceIn(0f, 1f)
    } else {
        safeFraction(item.counts.complete, item.counts.total)
    }
    return DashboardProgressItemModel(
        id = "${item.jobFolderName}|${item.pdfFilename}|${item.fileFingerprint}",
        title = item.materialName,
        subtitle = "${item.jobFolderName} • Next sheet ${item.nextIncompletePage}",
        supportingText = buildCountsSummary(item.counts),
        progressLabel = "${item.counts.complete}/${item.counts.total}",
        progressFraction = fraction,
        accent = countsAccent(item.counts)
    )
}

private fun toAssemblyJobItemModel(card: AssemblyJobCard): DashboardProgressItemModel {
    val cncFraction = safeFraction(card.cncSummary.completedSheets, card.cncSummary.totalSheets)
    val hardwoodFraction = safeFraction(card.hardwoodsSummary.donePieces, card.hardwoodsSummary.totalPieces)
    val progressFraction = when {
        card.hasBothModes -> listOf(cncFraction, hardwoodFraction).average().toFloat()
        card.cncSummary.totalSheets > 0 -> cncFraction
        card.hardwoodsSummary.totalPieces > 0 -> hardwoodFraction
        else -> 0f
    }.coerceIn(0f, 1f)
    val title = card.jobName.ifBlank { card.folderName }
    val subtitle = buildString {
        append(card.jobNumber.ifBlank { card.folderName })
        if (card.hasBothModes) append(" • CNC + Hardwoods")
    }
    val supportingText = buildString {
        append("CNC ${card.cncSummary.completedSheets}/${card.cncSummary.totalSheets}")
        if (card.hardwoodsSummary.totalPieces > 0) {
            append(" • HW ${card.hardwoodsSummary.donePieces}/${card.hardwoodsSummary.totalPieces}")
        }
    }
    return DashboardProgressItemModel(
        id = card.folderName,
        title = title,
        subtitle = subtitle,
        supportingText = supportingText,
        progressLabel = if (card.hasBothModes) "Dual mode" else "Assembly",
        progressFraction = progressFraction,
        accent = when {
            progressFraction >= 1f -> DashboardAccent.SUCCESS
            progressFraction > 0f -> DashboardAccent.INFO
            else -> DashboardAccent.NEUTRAL
        }
    )
}

private fun toInventoryItemModel(item: SupplyItem): DashboardInventoryItemModel {
    val quantity = item.fields["quantity"]?.takeIf { it.isNotBlank() }
    val sku = item.fields["sku"]?.takeIf { it.isNotBlank() }
    val supportingText = listOfNotNull(
        quantity?.let { "Qty $it" },
        item.notes?.takeIf { it.isNotBlank() }
    ).joinToString("\n").ifBlank { null }
    return DashboardInventoryItemModel(
        id = item.id,
        title = item.name,
        subtitle = "",
        supportingText = supportingText,
        badge = item.status,
        accent = supplyAccent(item.status),
        sku = sku,
        quantity = quantity,
        notes = item.notes
    )
}

private fun buildQualityAlertMessage(
    badCount: Int,
    skippedCount: Int
): String = when {
    badCount > 0 && skippedCount > 0 ->
        "$badCount bad-part ${pluralize("sheet", badCount)} and $skippedCount skipped ${pluralize("sheet", skippedCount)} need review"
    badCount > 0 ->
        "$badCount bad-part ${pluralize("sheet", badCount)} need review"
    skippedCount > 0 ->
        "$skippedCount skipped ${pluralize("sheet", skippedCount)} need review"
    else -> "No active bad-part or skipped sheet alerts."
}

private fun buildHardwoodsQualityMessage(
    badPieces: Int,
    skippedPieces: Int
): String = when {
    badPieces > 0 && skippedPieces > 0 ->
        "$badPieces bad ${pluralize("piece", badPieces)} and $skippedPieces skipped ${pluralize("piece", skippedPieces)} need review"
    badPieces > 0 ->
        "$badPieces bad ${pluralize("piece", badPieces)} need review"
    skippedPieces > 0 ->
        "$skippedPieces skipped ${pluralize("piece", skippedPieces)} need review"
    else -> "No active bad-piece or skipped-piece alerts."
}

private fun buildSpecialtyMessage(
    specialtyStatus: ScanStatus,
    jobCount: Int,
    completedItems: Int,
    totalItems: Int
): String = when (specialtyStatus) {
    ScanStatus.LOADING -> "Specialty scan is in progress."
    ScanStatus.ERROR -> "Specialty scan failed. Review the latest scan state."
    ScanStatus.IDLE -> "Specialty tracking is waiting for a refresh."
    ScanStatus.READY -> "$completedItems / $totalItems items complete across $jobCount ${pluralize("job", jobCount)}"
}

private fun buildSpecialtySupportingText(
    specialtyStatus: ScanStatus,
    jobCount: Int
): String? = when (specialtyStatus) {
    ScanStatus.READY -> "$jobCount ${pluralize("job", jobCount)} currently contribute specialty work"
    ScanStatus.LOADING -> "Counts will settle when the specialty scan finishes"
    ScanStatus.ERROR -> "Retrying or refreshing should repopulate this block"
    ScanStatus.IDLE -> null
}

private fun buildSupplySummary(
    itemCount: Int,
    urgentCount: Int,
    notificationCount: Int
): String = buildString {
    append("$itemCount ${pluralize("item", itemCount)}")
    append(" • ")
    append("$urgentCount urgent")
    append(" • ")
    append("$notificationCount ${pluralize("notification", notificationCount)}")
}

private fun buildCountsSummary(counts: StatusCounts): String = buildString {
    append("${counts.complete}/${counts.total} complete")
    if (counts.bad > 0) append(" • ${counts.bad} bad")
    if (counts.skipped > 0) append(" • ${counts.skipped} skipped")
    if (counts.notStarted > 0) append(" • ${counts.notStarted} remaining")
}

private fun progressSummary(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}% complete"

private fun percentLabel(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100).roundToInt()}%"

/**
 * Headline counts for a [DashboardWidgetModel.SummaryBand]. Bad/skipped chips stay tappable (they
 * open the flagged-sheet lists) only while they have something to show. "Left" is neutral: orange
 * means skipped everywhere in this app, so it is never used for plain remaining work.
 */
private fun summaryChips(
    done: Int,
    remaining: Int,
    bad: Int,
    skipped: Int,
    jobs: Int,
    /** False where the screen has no flagged-list dialog to open (Hardwoods). */
    flagListsAvailable: Boolean = true
): List<DashboardStatModel> = listOf(
    DashboardStatModel(label = "done", value = done.toString(), accent = DashboardAccent.SUCCESS, icon = DashboardSheetCheckIcon),
    DashboardStatModel(label = "left", value = remaining.toString(), accent = DashboardAccent.NEUTRAL, icon = DashboardRemainingIcon),
    DashboardStatModel(
        label = "bad",
        value = bad.toString(),
        accent = if (bad > 0) DashboardAccent.DANGER else DashboardAccent.NEUTRAL,
        action = if (bad > 0 && flagListsAvailable) DashboardStatAction.BAD_PARTS else null,
        icon = DashboardSheetCrackIcon
    ),
    DashboardStatModel(
        label = "skipped",
        value = skipped.toString(),
        accent = if (skipped > 0) DashboardAccent.WARNING else DashboardAccent.NEUTRAL,
        action = if (skipped > 0 && flagListsAvailable) DashboardStatAction.SKIPPED else null,
        icon = DashboardSheetSkipIcon
    ),
    DashboardStatModel(label = pluralize("job", jobs), value = jobs.toString(), accent = DashboardAccent.INFO, icon = NavJobsSelected)
)

private fun qualityAccent(
    badCount: Int,
    skippedCount: Int
): DashboardAccent = when {
    badCount > 0 -> DashboardAccent.DANGER
    skippedCount > 0 -> DashboardAccent.WARNING
    else -> DashboardAccent.SUCCESS
}

private fun countsAccent(counts: StatusCounts): DashboardAccent = qualityAccent(
    badCount = counts.bad,
    skippedCount = counts.skipped
).takeUnless { counts.complete <= 0 && counts.bad <= 0 && counts.skipped <= 0 } ?: DashboardAccent.NEUTRAL

private fun specialtyAccent(
    specialtyStatus: ScanStatus,
    completedItems: Int,
    totalItems: Int
): DashboardAccent = when (specialtyStatus) {
    ScanStatus.ERROR -> DashboardAccent.DANGER
    ScanStatus.LOADING -> DashboardAccent.INFO
    ScanStatus.IDLE -> DashboardAccent.NEUTRAL
    ScanStatus.READY -> if (totalItems > 0 && completedItems >= totalItems) DashboardAccent.SUCCESS else DashboardAccent.INFO
}

internal fun supplyAccent(status: String): DashboardAccent = when (status.uppercase()) {
    "OUT", "ASAP", "MALFUNCTIONING", "NEED" -> DashboardAccent.DANGER
    "LOW" -> DashboardAccent.WARNING
    "ORDERED", "IN PROCESS", "ACKNOWLEDGED" -> DashboardAccent.INFO
    "IN STOCK", "COMPLETE", "RECEIVED" -> DashboardAccent.SUCCESS
    else -> DashboardAccent.NEUTRAL
}

private fun safeFraction(completed: Int, total: Int): Float {
    if (total <= 0) return 0f
    return (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

private fun remainingCount(completed: Int, total: Int): Int = (total - completed).coerceAtLeast(0)

private fun pluralize(word: String, count: Int): String = if (count == 1) word else "${word}s"

@Composable
fun getSoftStatusColors(status: String, baseColor: Color): Pair<Color, Color> {
    // status is kept for call-site compatibility but unused: baseColor is already the
    // theme-aware, tier-derived color for this status (every caller computes it via
    // supplyStatusColor(tier) before calling this). Deriving a separate DashboardAccent
    // bucket from the status string here caused a real bug — the string "ORDERED" is
    // ambiguous (used both for a supply-order tier and a completed to-order tier with a
    // different intended color), so the tier-derived baseColor is the only source of
    // truth that's actually unambiguous. Use it directly for both the wash and text color.
    return baseColor.copy(alpha = KKCAlpha.statusBadgeBg) to baseColor
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HighDensityInventoryItemRow(
    item: DashboardInventoryItemModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val tier = item.badge?.let { SUPPLY_STATUS_PRIORITY[it] } ?: 99
    val statusColor = supplyStatusColor(tier)
    val shape = RoundedCornerShape(9.dp)
    
    Card(
        modifier = Modifier.themeEffectsLedge(shape)
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = shape, clip = false)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = statusColor.copy(alpha = 0.06f).compositeOver(MaterialTheme.colorScheme.surface)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        // Content Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
                // Left Column: Title & Metadata
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    // Metadata row: SKU, notes, etc.
                    val metadataParts = remember(item.sku, item.notes) {
                        buildList {
                            if (!item.sku.isNullOrBlank()) {
                                add("SKU: ${item.sku}")
                            }
                            if (!item.notes.isNullOrBlank()) {
                                val cleanNotes = item.notes.replace("\n", " ").trim()
                                if (cleanNotes.length > 50) {
                                    add(cleanNotes.take(47) + "...")
                                } else {
                                    add(cleanNotes)
                                }
                            }
                        }
                    }
                    if (metadataParts.isNotEmpty()) {
                        Text(
                            text = metadataParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // Right Column: Status chip & Quantity
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.badge?.let { badge ->
                        val (chipBgColor, chipTextColor) = getSoftStatusColors(badge, statusColor)
                        StatusChip(
                            text = badge,
                            backgroundColor = chipBgColor,
                            contentColor = chipTextColor,
                            modifier = Modifier.border(
                                BorderStroke(0.5.dp, chipTextColor.copy(alpha = 0.25f)),
                                shape = CircleShape
                            )
                        )
                    }
                    
                    if (!item.quantity.isNullOrBlank()) {
                        Text(
                            text = "Qty: ${item.quantity}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
    }
}

