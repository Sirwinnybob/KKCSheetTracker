package com.kkc.sheettracker.ui.viewer

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import com.kkc.sheettracker.logging.AppLog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.compositeOver
import com.kkc.sheettracker.ui.theme.kkcZebraTint
import androidx.compose.material.icons.Icons
import com.kkc.sheettracker.ui.components.icons.MarkupPenIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSheetListIcon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.PdfMarkupStore
import com.kkc.sheettracker.ui.components.ContinuousReferencePdfPane
import com.kkc.sheettracker.ui.components.ImmersiveDialogDecor
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.NavBarPenDecoration
import com.kkc.sheettracker.ui.components.PdfLabelScrollbar
import com.kkc.sheettracker.ui.components.PdfViewportState
import com.kkc.sheettracker.ui.components.ReferencePdfPane
import com.kkc.sheettracker.ui.components.navigatorPreviewPages
import com.kkc.sheettracker.ui.components.referencePdfThumbnailMatteColorArgb
import com.kkc.sheettracker.ui.markup.PdfMarkupToolState
import com.kkc.sheettracker.ui.markup.PdfMarkupToolbar
import com.kkc.sheettracker.ui.markup.PdfMarkupPageStates
import com.kkc.sheettracker.ui.markup.buildPdfMarkupSnapshots
import com.kkc.sheettracker.ui.markup.pdfMarkupPageKey
import com.kkc.sheettracker.update.awaitOrThrow
import dev.chrisbanes.haze.hazeSource
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

data class UnifiedVirtualPageSource(
    val pdfFilename: String,
    val page: Int,
    val cabinet: String? = null,
    val sourceVariant: String? = null
)

data class UnifiedVirtualPageMapping(
    val totalDisplayPages: Int,
    val defaultPdfFilename: String,
    val sourceByDisplayPage: Map<Int, UnifiedVirtualPageSource>
)

data class UnifiedVirtualSanitizationResult(
    val mapping: UnifiedVirtualPageMapping?,
    val cabinetToPages: Map<String, List<Int>> = emptyMap(),
    val oldToNewDisplayPage: Map<Int, Int> = emptyMap(),
    val warningMessage: String? = null
)

data class UnifiedCabinetSearchResult(
    val cabinet: String,
    val pages: List<Int>
)

internal data class NavigatorRowModel(
    val page: Int,
    val cabinets: List<String>,
    val roomKey: String?,
    val source: UnifiedVirtualPageSource?,
    val isPlanView: Boolean,
    val matchedCabinets: List<String>,
    val primaryLabel: String,
    val secondaryLabel: String
)

internal fun buildNavigatorRowModels(
    totalPages: Int,
    virtualMapping: UnifiedVirtualPageMapping?,
    navigatorCabinetToPages: Map<String, List<Int>>,
    navigatorPlanViewLabels: Map<Int, String>,
    navigatorPrimaryLabel: (page: Int, cabinets: List<String>, source: UnifiedVirtualPageSource?) -> String =
        ::defaultNavigatorPrimaryLabel,
    navigatorSecondaryLabel: (page: Int, cabinets: List<String>, source: UnifiedVirtualPageSource?) -> String =
        ::defaultNavigatorSecondaryLabel
): List<NavigatorRowModel> {
    if (totalPages <= 0) return emptyList()
    val pages = (1..totalPages).toList()
    val pageToCabinets = buildPageToCabinets(navigatorCabinetToPages)
    val pageToRoomKey = buildPageToRoomKey(totalPages = totalPages, navigatorPlanViewLabels = navigatorPlanViewLabels)
    return pages.map { page ->
        val source = virtualMapping?.sourceByDisplayPage?.get(page)
        val cabinets = buildList {
            val sourceCabinet = source?.cabinet?.trim().orEmpty()
            if (sourceCabinet.isNotBlank()) add(sourceCabinet)
            pageToCabinets[page].orEmpty().forEach { cabinet ->
                if (cabinet !in this) add(cabinet)
            }
        }
        val planViewLabel = navigatorPlanViewLabels[page]?.trim().orEmpty()
        val isPlanView = planViewLabel.isNotBlank()
        val primaryLabel = if (isPlanView) planViewLabel else navigatorPrimaryLabel(page, cabinets, source)
        val secondaryLabel = if (isPlanView) "Sheet $page • Plan View" else navigatorSecondaryLabel(page, cabinets, source)
        NavigatorRowModel(
            page = page,
            cabinets = cabinets,
            roomKey = pageToRoomKey[page],
            source = source,
            isPlanView = isPlanView,
            matchedCabinets = emptyList(),
            primaryLabel = primaryLabel,
            secondaryLabel = secondaryLabel
        )
    }
}

internal data class NavigatorSearchRow(
    val page: Int,
    val cabinets: List<String>,
    val roomKey: String?,
    val isPlanView: Boolean
)

internal data class NavigatorSearchFilteredRow(
    val page: Int,
    val matchedCabinets: List<String>
)

private data class ThumbnailRequest(
    val file: File,
    val pageIndex: Int
)

internal fun resolveDisplayPageFromSource(
    reverseIndex: Map<Pair<String, Int>, Int>,
    sourceFilename: String,
    sourcePage: Int
): Int? {
    if (sourceFilename.isBlank() || sourcePage <= 0) return null
    return reverseIndex[sourceFilename.lowercase(Locale.US) to sourcePage]
}

internal fun buildVirtualReverseIndex(mapping: UnifiedVirtualPageMapping): Map<Pair<String, Int>, Int> {
    return mapping.sourceByDisplayPage.entries
        .mapNotNull { (displayPage, source) ->
            val filename = source.pdfFilename.trim()
            if (displayPage <= 0 || filename.isBlank() || source.page <= 0) return@mapNotNull null
            (filename.lowercase(Locale.US) to source.page) to displayPage
        }
        .toMap()
}

internal data class ResolvedPageSource(
    val pdfFilename: String,
    val sourcePage: Int
)

internal fun resolvePageSource(
    displayPage: Int,
    virtualMapping: UnifiedVirtualPageMapping?,
    defaultPdfFilename: String
): ResolvedPageSource {
    val source = virtualMapping?.sourceByDisplayPage?.get(displayPage)
    val filename = source?.pdfFilename?.takeIf { it.isNotBlank() } ?: defaultPdfFilename
    val sourcePage = source?.page?.takeIf { it > 0 } ?: displayPage
    return ResolvedPageSource(pdfFilename = filename, sourcePage = sourcePage)
}

internal fun buildPageToCabinets(cabinetToPages: Map<String, List<Int>>): Map<Int, List<String>> {
    if (cabinetToPages.isEmpty()) return emptyMap()
    val out = linkedMapOf<Int, MutableList<String>>()
    cabinetToPages.entries.sortedWith(compareBy({ cabinetSortKey(it.key).first }, { cabinetSortKey(it.key).second }))
        .forEach { (cabinet, pages) ->
        val cleanCab = cabinet.trim()
        if (cleanCab.isBlank()) return@forEach
        pages.filter { it > 0 }.distinct().sorted().forEach { page ->
            val list = out.getOrPut(page) { mutableListOf() }
            if (cleanCab !in list) list += cleanCab
        }
    }
    return out.mapValues { (_, cabinets) -> cabinets.toList() }
}

private fun cabinetSortKey(value: String): Pair<Int, String> {
    val clean = value.trim()
    val numeric = clean.toIntOrNull()
    return if (numeric != null) numeric to ""
    else Int.MAX_VALUE to clean.lowercase(Locale.US)
}

private fun compressCabinetList(cabinets: List<String>): String {
    val ordered = cabinets.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    if (ordered.isEmpty()) return ""

    data class Group(val original: String, val numeric: Int?)
    val groups = ordered.map { Group(it, it.toIntOrNull()) }
        .sortedWith(compareBy<Group>({ it.numeric ?: Int.MAX_VALUE }, { it.original.lowercase(Locale.US) }))

    val numeric = groups.filter { it.numeric != null }.mapNotNull { it.numeric }.distinct()
    val nonNumeric = groups.filter { it.numeric == null }.map { it.original }

    val numericParts = mutableListOf<String>()
    var i = 0
    while (i < numeric.size) {
        var j = i
        while (j + 1 < numeric.size && numeric[j + 1] == numeric[j] + 1) j++
        val runLength = j - i + 1
        if (runLength >= 3) {
            numericParts += "${numeric[i]}-${numeric[j]}"
        } else {
            for (k in i..j) numericParts += numeric[k].toString()
        }
        i = j + 1
    }

    return (numericParts + nonNumeric).joinToString(", ")
}

internal fun prefixCabinetMatches(
    cabinetToPages: Map<String, List<Int>>,
    query: String
): List<UnifiedCabinetSearchResult> {
    val normalizedQuery = query.trim().lowercase(Locale.US)
    if (normalizedQuery.isBlank()) return emptyList()
    return cabinetToPages.entries
        .asSequence()
        .map { it.key.trim() to it.value.filter { page -> page > 0 }.distinct().sorted() }
        .filter { (cabinet, pages) ->
            cabinet.isNotBlank() &&
                pages.isNotEmpty() &&
                cabinet.lowercase(Locale.US).startsWith(normalizedQuery)
        }
        .sortedBy { it.first.lowercase(Locale.US) }
        .map { (cabinet, pages) -> UnifiedCabinetSearchResult(cabinet = cabinet, pages = pages) }
        .toList()
}

fun sanitizeVirtualAssemblyData(
    totalVirtualPages: Int,
    defaultPdfFilename: String,
    sourceByDisplayPage: Map<Int, UnifiedVirtualPageSource>,
    cabinetToPages: Map<String, List<Int>>
): UnifiedVirtualSanitizationResult {
    if (totalVirtualPages <= 0 || sourceByDisplayPage.isEmpty()) {
        return UnifiedVirtualSanitizationResult(mapping = null)
    }

    val sortedEntries = sourceByDisplayPage.entries
        .asSequence()
        .filter { (page, source) -> page > 0 && source.pdfFilename.isNotBlank() && source.page > 0 }
        .sortedBy { it.key }
        .toList()
    if (sortedEntries.isEmpty()) return UnifiedVirtualSanitizationResult(mapping = null)

    fun normalizedVariant(source: UnifiedVirtualPageSource): String {
        return source.sourceVariant
            ?.trim()
            ?.uppercase(Locale.US)
            .orEmpty()
    }

    val variants = sortedEntries.map { normalizedVariant(it.value) }.filter { it.isNotBlank() }.toSet()
    val hasFaceFrame = variants.contains("FACE_FRAME")
    val hasFrameless = variants.contains("FRAMELESS")
    val hasBase = variants.contains("BASE")

    val warningMessage = if (hasFaceFrame && hasFrameless && hasBase) {
        "Assembly index includes BASE + FF/FL. BASE was ignored for stable BOTH-mode navigation."
    } else {
        null
    }

    val filteredEntries = if (hasFaceFrame && hasFrameless) {
        sortedEntries.filter { (_, source) ->
            val variant = normalizedVariant(source)
            variant.isBlank() || variant == "FACE_FRAME" || variant == "FRAMELESS"
        }
    } else {
        sortedEntries
    }

    val oldToNewDisplayPage = mutableMapOf<Int, Int>()
    val sanitizedSources = linkedMapOf<Int, UnifiedVirtualPageSource>()
    filteredEntries.forEachIndexed { index, (oldDisplayPage, source) ->
        val newDisplayPage = index + 1
        oldToNewDisplayPage[oldDisplayPage] = newDisplayPage
        sanitizedSources[newDisplayPage] = source
    }

    val fallbackPageToCabinets = buildPageToCabinets(cabinetToPages)
    val sourceWithCabinets = sanitizedSources.mapValues { (displayPage, source) ->
        if (!source.cabinet.isNullOrBlank()) source
        else {
            source.copy(cabinet = fallbackPageToCabinets[displayPage]?.firstOrNull())
        }
    }

    val sanitizedCabinetToPages = cabinetToPages
        .mapValues { (_, pages) ->
            pages.mapNotNull { oldToNewDisplayPage[it] }.distinct().sorted()
        }
        .filterValues { it.isNotEmpty() }

    val mapping = UnifiedVirtualPageMapping(
        totalDisplayPages = sourceWithCabinets.size,
        defaultPdfFilename = defaultPdfFilename,
        sourceByDisplayPage = sourceWithCabinets
    )

    return UnifiedVirtualSanitizationResult(
        mapping = mapping,
        cabinetToPages = sanitizedCabinetToPages,
        oldToNewDisplayPage = oldToNewDisplayPage,
        warningMessage = warningMessage
    )
}

internal fun defaultNavigatorPrimaryLabel(
    page: Int,
    cabinets: List<String>,
    source: UnifiedVirtualPageSource?
): String {
    if (cabinets.isNotEmpty()) {
        val compressed = compressCabinetList(cabinets)
        return if (cabinets.size == 1) "Cabinet $compressed" else "Cabinets $compressed"
    }
    return if (source != null) "Sheet $page" else "Page $page"
}

internal fun defaultNavigatorSecondaryLabel(
    page: Int,
    cabinets: List<String>,
    source: UnifiedVirtualPageSource?
): String {
    if (source != null) {
        val variantLabel = when (source.sourceVariant?.trim()?.uppercase(Locale.US)) {
            "FACE_FRAME" -> "FF"
            "FRAMELESS" -> "FL"
            "BASE" -> "BASE"
            else -> source.pdfFilename.substringBeforeLast(".pdf")
        }
        return "Sheet $page • $variantLabel p${source.page}"
    }
    if (cabinets.isNotEmpty()) return "Sheet $page"
    return "Page $page"
}

fun extractRoomDisplayName(roomRaw: String?): String? {
    val raw = roomRaw?.trim().orEmpty()
    if (raw.isBlank()) return null
    val fromParens = Regex("""\(([^)]+)\)""").find(raw)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    val candidate = if (fromParens.isNotBlank()) fromParens else raw
    return candidate.takeIf { it.isNotBlank() }?.uppercase(Locale.US)
}

fun buildPlanViewLabelsFromPageToRoom(pageToRoom: Map<Int, String>): Map<Int, String> {
    if (pageToRoom.isEmpty()) return emptyMap()
    val firstPageByRoom = mutableMapOf<String, Int>()
    pageToRoom.entries.sortedBy { it.key }.forEach { (page, room) ->
        if (page <= 0 || room.isBlank()) return@forEach
        firstPageByRoom[room] = minOf(firstPageByRoom[room] ?: Int.MAX_VALUE, page)
    }
    val out = linkedMapOf<Int, String>()
    firstPageByRoom.entries.sortedBy { it.value }.forEach { (room, firstPage) ->
        val planPage = (firstPage - 1).coerceAtLeast(1)
        if (planPage !in out) {
            out[planPage] = "$room - PLAN VIEW"
        }
    }
    return out
}

internal fun findPrefixCabinetMatches(cabinets: List<String>, query: String): List<String> {
    val normalized = query.trim().lowercase(Locale.US)
    if (normalized.isBlank()) return emptyList()
    return cabinets
        .map { it.trim() }
        .filter { it.isNotBlank() && it.lowercase(Locale.US).startsWith(normalized) }
        .distinct()
}

internal fun buildPageToRoomKey(
    totalPages: Int,
    navigatorPlanViewLabels: Map<Int, String>
): Map<Int, String> {
    if (totalPages <= 0 || navigatorPlanViewLabels.isEmpty()) return emptyMap()

    val planPages = navigatorPlanViewLabels.entries
        .mapNotNull { (page, label) ->
            val room = label
                .trim()
                .removeSuffix(" - PLAN VIEW")
                .trim()
                .takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            page.takeIf { it > 0 }?.let { it to room }
        }
        .sortedBy { it.first }

    if (planPages.isEmpty()) return emptyMap()

    val out = mutableMapOf<Int, String>()
    planPages.forEachIndexed { index, (planPage, room) ->
        val endPage = if (index + 1 < planPages.size) {
            planPages[index + 1].first - 1
        } else {
            totalPages
        }
        val start = planPage.coerceAtLeast(1)
        val end = endPage.coerceAtMost(totalPages)
        if (start > end) return@forEachIndexed
        for (page in start..end) {
            out[page] = room
        }
    }
    return out
}

internal fun filterNavigatorRowsForSearch(
    rows: List<NavigatorSearchRow>,
    query: String
): List<NavigatorSearchFilteredRow> {
    val normalized = query.trim()
    if (normalized.isBlank()) {
        return rows.map { NavigatorSearchFilteredRow(page = it.page, matchedCabinets = emptyList()) }
    }

    val matchedRooms = mutableSetOf<String>()
    val rowMatchesByPage = mutableMapOf<Int, List<String>>()

    rows.forEach { row ->
        if (row.isPlanView) return@forEach
        val matches = findPrefixCabinetMatches(row.cabinets, normalized)
        if (matches.isNotEmpty()) {
            rowMatchesByPage[row.page] = matches
            row.roomKey?.trim()?.takeIf { it.isNotBlank() }?.let { matchedRooms += it }
        }
    }

    return rows.mapNotNull { row ->
        val directMatches = rowMatchesByPage[row.page]
        if (directMatches != null) {
            NavigatorSearchFilteredRow(page = row.page, matchedCabinets = directMatches)
        } else if (row.isPlanView && row.roomKey != null && row.roomKey in matchedRooms) {
            NavigatorSearchFilteredRow(page = row.page, matchedCabinets = emptyList())
        } else {
            null
        }
    }
}

// A single writer for markup saves, so saves run in the order the strokes were made. Separate
// Dispatchers.IO launches could land out of order and let an older page snapshot overwrite a newer one.
// Shared with SheetViewerScreen, so every markup save is ordered and awaitPendingMarkupSaves sees it.
internal val markupSaveDispatcher = Dispatchers.IO.limitedParallelism(1)

/**
 * Waits (at most [timeoutMs]) for markup saves already queued on [markupSaveDispatcher]. The writer
 * runs tasks in submission order, so an empty task finishing means every earlier save has finished.
 * Throws on timeout. The updater calls this before an install so a stroke drawn a moment ago is not
 * lost to the restart.
 */
internal fun awaitPendingMarkupSaves(timeoutMs: Long = 800L) {
    awaitOrThrow("pdf markup saves", timeoutMs) {
        withContext(markupSaveDispatcher) { }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedReferenceViewer(
    modifier: Modifier = Modifier,
    displayPage: Int,
    onDisplayPageChange: (Int) -> Unit,
    defaultPdfFilename: String,
    pdfFileForFilename: (String) -> File?,
    fileIdentitySeed: Long = 0L,
    preferDarkMode: Boolean = false,
    virtualMapping: UnifiedVirtualPageMapping? = null,
    navigatorCabinetToPages: Map<String, List<Int>> = emptyMap(),
    navigatorPlanViewLabels: Map<Int, String> = emptyMap(),
    navigatorWarningMessage: String? = null,
    navigatorTitle: String = "Sheet Navigator",
    navigatorPrimaryLabel: (page: Int, cabinets: List<String>, source: UnifiedVirtualPageSource?) -> String =
        ::defaultNavigatorPrimaryLabel,
    navigatorSecondaryLabel: (page: Int, cabinets: List<String>, source: UnifiedVirtualPageSource?) -> String =
        ::defaultNavigatorSecondaryLabel,
    showDocControls: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null,
    missingText: String = "Reference PDF not found",
    unreadableText: String = "Unable to read PDF",
    // True while the caller is still resolving which PDF file to show (async lookup not yet
    // complete) — shows a loading message instead of missingText so a job that legitimately has
    // the PDF doesn't flash a false "not found" during the lookup.
    isResolving: Boolean = false,
    onTotalPagesChanged: (Int) -> Unit = {},
    onViewportStateChange: (PdfViewportState) -> Unit = {},
    showHeaderRow: Boolean = true,
    showNavigationButtons: Boolean = true,
    navigatorInHeader: Boolean = false,
    pageStepper: com.kkc.sheettracker.ui.components.ReferencePageStepper? = null,
    showMarkupToggleButton: Boolean = true,
    innerPadding: androidx.compose.ui.unit.Dp = 8.dp,
    tocRequestToken: Int = 0,
    onSingleTap: (() -> Unit)? = null,
    compactArrows: Boolean = false,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    pdfMarkupStore: PdfMarkupStore? = null,
    pdfMarkupJobFolderName: String = "",
    markupEnabled: Boolean = false,
    onToggleMarkupEnabled: (() -> Unit)? = null,
    markupToolState: PdfMarkupToolState? = null,
    ownsNavBarMarkupControls: Boolean = true,
    // When true, pen controls slide in as a decoration tab (against the search tab) in the
    // minimized nav bar instead of swapping the whole bar to the full extendedControls layout.
    markupControlsAsSlidingTab: Boolean = false,
    continuousScrollEnabled: Boolean = false,
    continuousChromeTopPadding: Dp = 0.dp,
    isSplitPaneActive: Boolean = false,
    // Whether this pane's bottom edge is actually AppScaffold's floating nav bar (fullscreen
    // panes, or the bottom/right pane of a split) vs. a split-pane divider above another pane
    // (e.g. Hardwoods' top PDF pane) — see PdfLabelScrollbar's bottomClearance.
    hasNavBarBelow: Boolean = true,
    // Shared with the caller's own frosted chrome (e.g. AssemblyViewerScreen's nav bar) so the
    // continuous-scroll scrollbar's expanded panel can blur the same PDF content behind it
    // instead of a second, disconnected blur source. Null falls back to a solid translucent
    // panel — see PdfLabelScrollbar.
    hazeState: dev.chrisbanes.haze.HazeState? = null
) {
    val scope = rememberCoroutineScope()
    var sourceTotalPages by remember(defaultPdfFilename, virtualMapping) { mutableIntStateOf(0) }
    val effectiveTotalPages = if (virtualMapping != null) {
        virtualMapping.totalDisplayPages
    } else {
        sourceTotalPages
    }
    val clampedDisplayPage = displayPage.coerceIn(1, effectiveTotalPages.coerceAtLeast(1))
    var continuousEdgeOverscrollFraction by remember(defaultPdfFilename, virtualMapping, continuousScrollEnabled) {
        mutableFloatStateOf(0f)
    }

    val reverseIndex = remember(virtualMapping) {
        virtualMapping?.let(::buildVirtualReverseIndex).orEmpty()
    }

    val resolvedSource = resolvePageSource(clampedDisplayPage, virtualMapping, defaultPdfFilename)
    val resolvedPdfFilename = resolvedSource.pdfFilename
    val sourcePage = resolvedSource.sourcePage
    val pdfFile = remember(resolvedPdfFilename, fileIdentitySeed, preferDarkMode) {
        resolvedPdfFilename.takeIf { it.isNotBlank() }?.let(pdfFileForFilename)
    }

    // Plans & Elevations / Cover Sheet docs have no virtualMapping, so effectiveTotalPages falls
    // back to sourceTotalPages. In single-page mode that's discovered via ReferencePdfPane's
    // onTotalPagesChanged callback, but ContinuousReferencePdfPane has no equivalent — without
    // this effect, continuous mode for these doc types would render zero pages forever.
    LaunchedEffect(continuousScrollEnabled, virtualMapping, pdfFile, fileIdentitySeed) {
        if (!continuousScrollEnabled || virtualMapping != null || pdfFile == null) return@LaunchedEffect
        val engine = com.kkc.sheettracker.ui.components.PdfRenderEngine(pdfFile)
        try {
            val count = withContext(Dispatchers.IO) { engine.pageCount() }
            sourceTotalPages = count
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { engine.close() }
        }
    }

    // ReferencePdfPane's own onTotalPagesChanged branch (below) only fires in single-page
    // mode. Continuous mode needs the same external callback kept in sync — for virtualMapping
    // docs (e.g. Assembly) effectiveTotalPages is already known synchronously; for the
    // no-mapping case it becomes known once the discovery effect above populates
    // sourceTotalPages. Callers (AssemblyViewerScreen's per-pane page counters, etc.) rely on
    // this firing regardless of which pane/branch is active.
    LaunchedEffect(continuousScrollEnabled, effectiveTotalPages) {
        if (continuousScrollEnabled && effectiveTotalPages > 0) {
            onTotalPagesChanged(effectiveTotalPages)
        }
    }

    // Markup for every page of the job, so the continuous viewer can draw on and show strokes for
    // any visible page. Each add/erase persists only the page it touched.
    val markupPageStates = remember(pdfMarkupStore, pdfMarkupJobFolderName) {
        PdfMarkupPageStates { key, snapshot, onSaved ->
            if (pdfMarkupStore != null && pdfMarkupJobFolderName.isNotBlank()) {
                // UNDISPATCHED enqueues onto the single writer right now, in call order.
                // NonCancellable: a stroke made just before leaving the viewer still saves.
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    withContext(markupSaveDispatcher + NonCancellable) {
                        // A failed write must neither crash the viewer nor leave the page
                        // flagged "unsaved" forever (every later reload would skip it).
                        runCatching {
                            pdfMarkupStore.savePageMarkup(
                                jobFolderName = pdfMarkupJobFolderName,
                                pdfFilename = key.pdfFilename,
                                page = key.page,
                                strokes = snapshot.visibleStrokes,
                                deletedStrokeIds = snapshot.deletedIds
                            )
                        }.onFailure { error ->
                            AppLog.e("PdfMarkupDebug", "savePageMarkup failed pdf=${key.pdfFilename} page=${key.page}", error)
                        }
                    }
                    onSaved() // back on the main thread
                }
            }
        }
    }
    var markupStrokesVisible by remember(pdfMarkupStore, pdfMarkupJobFolderName) { mutableStateOf(true) }
    val markupChangeGeneration = rememberPdfMarkupChangeGeneration(pdfMarkupStore, pdfMarkupJobFolderName)
    val currentMarkupKey = pdfMarkupPageKey(resolvedPdfFilename, sourcePage)

    LaunchedEffect(pdfMarkupStore, pdfMarkupJobFolderName, markupChangeGeneration) {
        if (pdfMarkupStore == null || pdfMarkupJobFolderName.isBlank()) {
            markupPageStates.clear()
            return@LaunchedEffect
        }
        // Guard first: our own save fires this reload (the observer sees the MOVED_TO), and a
        // stroke drawn while we read must not be replaced by the older disk copy.
        val guard = markupPageStates.beginReload()
        val snapshots = withContext(Dispatchers.IO) {
            buildPdfMarkupSnapshots(
                merged = pdfMarkupStore.getMergedActiveStrokesByPage(pdfMarkupJobFolderName),
                ownPages = pdfMarkupStore.loadTabletMarkup(pdfMarkupJobFolderName).pages
            )
        }
        markupPageStates.replaceAll(snapshots, guard)
        AppLog.d(
            "PdfMarkupDebug",
            "UnifiedReferenceViewer reload job=$pdfMarkupJobFolderName pages=${snapshots.size}"
        )
    }

    var showSheetNavigator by remember(virtualMapping, defaultPdfFilename) { mutableStateOf(false) }
    var searchQuery by remember(virtualMapping, defaultPdfFilename) { mutableStateOf("") }
    val tocThumbCache = remember(virtualMapping, defaultPdfFilename, preferDarkMode, fileIdentitySeed) { mutableStateMapOf<Int, Bitmap?>() }
    val tocLruOrder = remember(tocThumbCache) { mutableListOf<Int>() }
    val tocLoadedCount by remember(tocThumbCache) { derivedStateOf { tocThumbCache.count { it.value != null } } }

    LaunchedEffect(navigatorWarningMessage) {
        if (!navigatorWarningMessage.isNullOrBlank()) {
            Log.w("UnifiedReferenceViewer", navigatorWarningMessage)
        }
    }
    // derivedStateOf: recompose only when the answer flips, not on every stroke on any page.
    val hasMarkupHistory by remember(markupPageStates, currentMarkupKey) {
        derivedStateOf { markupPageStates.hasUndo(currentMarkupKey) }
    }
    val navBarDeco = LocalNavBarDecoration.current
    // The toolbar content lambda (and the NavBarPenDecoration that can wrap it) must NOT be
    // rebuilt from scratch every recomposition: NavBarPenDecoration is a data class, so a fresh
    // instance (with a fresh lambda field) always compares unequal to what's already published,
    // making every reader of navBarDeco.penDecoration/extendedControls see a "changed" value and
    // recompose -- which re-runs this SideEffect and publishes another fresh instance, forever,
    // at full frame rate. (Same bug as UnifiedJobsScreen/JobsSearchNavBar.kt and
    // AssemblyViewerScreen's assemblySearchDecoration.) Remembering it against every field that
    // actually varies -- including the plain (non-State) locals closed over by onUndo, which
    // would otherwise go stale once the remembered closure stops being rebuilt -- keeps its
    // identity stable across recompositions where none of them changed.
    val toolbar: (@Composable RowScope.() -> Unit)? = remember(
        markupEnabled,
        markupToolState,
        hasMarkupHistory,
        markupStrokesVisible,
        markupPageStates,
        currentMarkupKey,
        onToggleMarkupEnabled
    ) {
        if (markupEnabled && markupToolState != null) {
            {
                PdfMarkupToolbar(
                    state = markupToolState,
                    hasUndo = hasMarkupHistory,
                    onUndo = { markupPageStates.undoLast(currentMarkupKey) },
                    strokesVisible = markupStrokesVisible,
                    onToggleVisibility = { markupStrokesVisible = !markupStrokesVisible },
                    onHide = onToggleMarkupEnabled
                )
            }
        } else {
            null
        }
    }
    // Pen slides in as a tab against the search decoration — no full-bar swap. Remembered on
    // `toolbar` alone so this wrapper is also identity-stable whenever the content is unchanged.
    val penDecoration = remember(toolbar) { toolbar?.let { NavBarPenDecoration(content = it) } }
    SideEffect {
        if (ownsNavBarMarkupControls) {
            if (markupControlsAsSlidingTab) {
                navBarDeco.penDecoration = penDecoration
            } else {
                navBarDeco.extendedControls = toolbar
            }
        }
    }
    DisposableEffect(navBarDeco) {
        onDispose {
            if (ownsNavBarMarkupControls) {
                navBarDeco.extendedControls = null
                navBarDeco.penDecoration = null
            }
        }
    }

    val rowModels = remember(
        effectiveTotalPages,
        virtualMapping,
        navigatorCabinetToPages,
        navigatorPlanViewLabels,
        navigatorPrimaryLabel,
        navigatorSecondaryLabel
    ) {
        buildNavigatorRowModels(
            totalPages = effectiveTotalPages,
            virtualMapping = virtualMapping,
            navigatorCabinetToPages = navigatorCabinetToPages,
            navigatorPlanViewLabels = navigatorPlanViewLabels,
            navigatorPrimaryLabel = navigatorPrimaryLabel,
            navigatorSecondaryLabel = navigatorSecondaryLabel
        )
    }

    Box(modifier = modifier) {
        if (!continuousScrollEnabled) {
            ReferencePdfPane(
                modifier = Modifier.fillMaxSize(),
                pdfFile = pdfFile,
                currentPage = sourcePage,
                onCurrentPageChange = { nextSourcePage ->
                    if (virtualMapping != null) {
                        val mapped = resolveDisplayPageFromSource(
                            reverseIndex = reverseIndex,
                            sourceFilename = resolvedPdfFilename,
                            sourcePage = nextSourcePage
                        )
                        if (mapped != null && mapped != clampedDisplayPage) {
                            onDisplayPageChange(mapped)
                        }
                    } else {
                        onDisplayPageChange(nextSourcePage)
                    }
                },
                showDocControls = showDocControls,
                missingText = missingText,
                unreadableText = unreadableText,
                onTotalPagesChanged = { totalPages ->
                    sourceTotalPages = totalPages
                    if (virtualMapping != null) {
                        onTotalPagesChanged(virtualMapping.totalDisplayPages)
                    } else {
                        onTotalPagesChanged(totalPages)
                    }
                },
                onViewportStateChange = onViewportStateChange,
                showHeaderRow = showHeaderRow,
                showNavigationButtons = showNavigationButtons,
                navigatorInHeader = navigatorInHeader,
                pageStepper = pageStepper,
                showMarkupToggleButton = showMarkupToggleButton,
                innerPadding = innerPadding,
                displayPageOverride = clampedDisplayPage,
                displayTotalPagesOverride = effectiveTotalPages,
                onStepPage = {
                    onDisplayPageChange(
                        (clampedDisplayPage + it).coerceIn(1, effectiveTotalPages.coerceAtLeast(1))
                    )
                },
                onOpenSheetNavigator = { showSheetNavigator = true },
                onSingleTap = onSingleTap,
                compactArrows = compactArrows,
                preferDarkMode = preferDarkMode,
                contentPadding = contentPadding,
                markupEnabled = markupEnabled,
                onToggleMarkupEnabled = onToggleMarkupEnabled,
                markupToolState = markupToolState,
                markupStrokes = if (markupStrokesVisible) markupPageStates.strokesFor(currentMarkupKey) else emptyList(),
                onMarkupStrokeAdded = { stroke -> markupPageStates.add(currentMarkupKey, stroke) },
                onMarkupStrokeErased = { strokeId -> markupPageStates.erase(currentMarkupKey, strokeId) }
            )
        } else if (pdfFile == null) {
            // ReferencePdfPane shows missingText/unreadableText for these two states; continuous
            // mode had no equivalent at all — an empty LazyColumn (0 items) just renders blank,
            // silently, with no explanation to the user.
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                if (isResolving) {
                    Text("Loading PDF…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(missingText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (effectiveTotalPages <= 0) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(unreadableText, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                ContinuousReferencePdfPane(
                    // hazeSource lives here, on the actual background content, NOT on the shared
                    // outer `modifier` — PdfLabelScrollbar's hazeEffect panel is a sibling of this
                    // pane, and a hazeEffect consumer can't be nested inside its own source (that's
                    // a self-referential capture and silently produces no visible blur).
                    modifier = Modifier
                        .fillMaxSize()
                        .let { source -> if (hazeState != null) source.hazeSource(hazeState) else source },
                    orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
                    totalPages = effectiveTotalPages,
                    resolvePage = { page -> resolvePageSource(page, virtualMapping, defaultPdfFilename) },
                    pdfFileForFilename = pdfFileForFilename,
                    fileIdentitySeed = fileIdentitySeed,
                    docKey = defaultPdfFilename to virtualMapping,
                    preferDarkMode = preferDarkMode,
                    onCenteredPageChange = onDisplayPageChange,
                    scrollToPage = clampedDisplayPage,
                    markupEnabled = markupEnabled,
                    markupToolState = markupToolState,
                    markupStrokesForPage = { filename, page ->
                        if (markupStrokesVisible) {
                            markupPageStates.strokesFor(pdfMarkupPageKey(filename, page))
                        } else {
                            emptyList()
                        }
                    },
                    onMarkupStrokeAdded = { filename, page, stroke ->
                        markupPageStates.add(pdfMarkupPageKey(filename, page), stroke)
                    },
                    onMarkupStrokeErased = { filename, page, strokeId ->
                        markupPageStates.erase(pdfMarkupPageKey(filename, page), strokeId)
                    },
                    contentPadding = contentPadding,
                    onSingleTap = onSingleTap,
                    onEdgeOverscrollChange = { fraction ->
                        continuousEdgeOverscrollFraction = fraction.takeIf { it.isFinite() }?.coerceIn(-1f, 1f) ?: 0f
                    }
                )
                // Screens that don't host their own pencil rely on this one; paged mode draws it
                // inside ReferencePdfPane, so continuous mode needs it here to be able to ink.
                val showContinuousMarkupToggle = onToggleMarkupEnabled != null && showMarkupToggleButton
                if (showHeaderRow || showNavigationButtons || showContinuousMarkupToggle) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = continuousChromeTopPadding)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showHeaderRow) {
                            showDocControls?.invoke(this)
                            Spacer(Modifier.weight(1f))
                            Text("Page $clampedDisplayPage/$effectiveTotalPages", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (showNavigationButtons) {
                            IconButton(
                                onClick = { showSheetNavigator = true },
                                enabled = effectiveTotalPages > 0
                            ) {
                                Icon(ViewerSheetListIcon, contentDescription = "Sheet list")
                            }
                        }
                        if (showContinuousMarkupToggle && onToggleMarkupEnabled != null) {
                            IconButton(
                                onClick = onToggleMarkupEnabled,
                                modifier = Modifier.background(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                    shape = CircleShape
                                )
                            ) {
                                Icon(
                                    MarkupPenIcon,
                                    contentDescription = if (markupEnabled) "Disable drawing" else "Enable drawing",
                                    tint = if (markupEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                PdfLabelScrollbar(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = continuousChromeTopPadding),
                    rows = rowModels,
                    currentPage = clampedDisplayPage,
                    onPageSelected = onDisplayPageChange,
                    pdfFileForFilename = pdfFileForFilename,
                    defaultPdfFilename = defaultPdfFilename,
                    preferDarkMode = preferDarkMode,
                    hazeState = hazeState,
                    isSplitPaneActive = isSplitPaneActive,
                    hasNavBarBelow = hasNavBarBelow,
                    edgeOverscrollFraction = continuousEdgeOverscrollFraction
                )
            }
        }
    }

    // Handle toolbar requests once across both modes. Loading a dark/light PDF
    // resets the page count and must never replay a dismissed request.
    LaunchedEffect(tocRequestToken) {
        if (tocRequestToken > 0) showSheetNavigator = true
    }

    val searchFilteredRows = remember(rowModels, searchQuery) {
        if (searchQuery.trim().isBlank()) {
            rowModels
        } else {
            val filteredByPage = filterNavigatorRowsForSearch(
                rows = rowModels.map { row ->
                    NavigatorSearchRow(
                        page = row.page,
                        cabinets = row.cabinets,
                        roomKey = row.roomKey,
                        isPlanView = row.isPlanView
                    )
                },
                query = searchQuery
            ).associateBy { it.page }

            rowModels.mapNotNull { row ->
                val match = filteredByPage[row.page] ?: return@mapNotNull null
                row.copy(matchedCabinets = match.matchedCabinets)
            }
        }
    }

    fun thumbnailRequestForPage(page: Int): ThumbnailRequest? {
        if (page <= 0) return null
        if (virtualMapping != null) {
            val source = virtualMapping.sourceByDisplayPage[page] ?: return null
            val sourceFile = source.pdfFilename.takeIf { it.isNotBlank() }?.let(pdfFileForFilename) ?: return null
            val sourceIndex = (source.page - 1).coerceAtLeast(0)
            return ThumbnailRequest(file = sourceFile, pageIndex = sourceIndex)
        }
        val sourceFile = pdfFile ?: return null
        return ThumbnailRequest(file = sourceFile, pageIndex = (page - 1).coerceAtLeast(0))
    }

    if (showSheetNavigator) {
        val navigatorListState = rememberLazyListState()
        LaunchedEffect(navigatorListState, searchFilteredRows, virtualMapping, resolvedPdfFilename, preferDarkMode, fileIdentitySeed) {
            if (!showSheetNavigator || effectiveTotalPages <= 0) return@LaunchedEffect
            snapshotFlow { navigatorListState.layoutInfo.visibleItemsInfo.map { it.index } }
                .distinctUntilChanged()
                .collectLatest { visibleIndices ->
                    for (page in navigatorPreviewPages(searchFilteredRows.map { it.page }, visibleIndices)) {
                        if (!tocThumbCache.containsKey(page)) {
                            val thumb = withContext(Dispatchers.IO) {
                                thumbnailRequestForPage(page)?.let { request ->
                                    renderVirtualThumbnail(
                                        request.file,
                                        request.pageIndex,
                                        matteColorArgb = referencePdfThumbnailMatteColorArgb(preferDarkMode)
                                    )
                                }
                            }
                            tocThumbCache[page] = thumb
                        }
                        tocLruOrder.remove(page)
                        tocLruOrder.add(page)
                        trimVirtualTocCache(tocThumbCache, tocLruOrder, maxEntries = 40)
                        yield()
                    }
                }
        }

        ModalBottomSheet(onDismissRequest = { showSheetNavigator = false }) {
            ImmersiveDialogDecor()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(620.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(navigatorTitle, style = MaterialTheme.typography.titleLarge)
                if (!navigatorWarningMessage.isNullOrBlank()) {
                    Text(
                        navigatorWarningMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (navigatorCabinetToPages.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search cabinet") },
                        placeholder = { Text("Prefix match, e.g. 12") }
                    )
                }
                if (searchQuery.isNotBlank()) {
                    if (searchFilteredRows.isEmpty()) {
                        Text(
                            "No cabinet matches",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LazyColumn(
                    state = navigatorListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(searchFilteredRows, key = { _, row -> row.page }) { rowIndex, row ->
                        val selected = row.page == clampedDisplayPage
                        val thumb = tocThumbCache[row.page]
                        val zebra = kkcZebraTint(rowIndex)
                        val backgroundColor = when {
                            selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            row.isPlanView -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.30f)
                            else -> zebra.compositeOver(MaterialTheme.colorScheme.surface)
                        }
                        Surface(
                            tonalElevation = if (selected) 3.dp else 1.dp,
                            color = backgroundColor,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDisplayPageChange(row.page)
                                    showSheetNavigator = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 120.dp, height = 90.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        thumb != null -> Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = "Page ${row.page}",
                                            modifier = Modifier.size(width = 120.dp, height = 90.dp)
                                        )
                                        else -> Text(
                                            if (tocThumbCache.containsKey(row.page)) "No preview" else "Loading preview…",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        row.primaryLabel,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        row.secondaryLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (row.matchedCabinets.isNotEmpty()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        row.matchedCabinets.take(4).forEach { matchedCabinet ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = MaterialTheme.shapes.small
                                            ) {
                                                Text(
                                                    text = matchedCabinet,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        val extraMatches = row.matchedCabinets.size - 4
                                        if (extraMatches > 0) {
                                            Text(
                                                text = "+$extraMatches",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.size(1.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun trimVirtualTocCache(
    cache: MutableMap<Int, Bitmap?>,
    lruOrder: MutableList<Int>,
    maxEntries: Int
) {
    while (lruOrder.size > maxEntries) {
        val stale = lruOrder.removeAt(0)
        // Drop the reference only — do NOT recycle. asImageBitmap() shares this buffer with a live
        // Compose Image; recycling an evicted-but-still-drawn thumbnail crashes with
        // "Canvas: trying to use a recycled bitmap". GC reclaims the evicted bitmap safely.
        cache.remove(stale)
    }
}

private fun renderVirtualThumbnail(
    pdfFile: File,
    pageIndex: Int,
    matteColorArgb: Int = Color.WHITE
): Bitmap? {
    if (!pdfFile.exists()) return null
    var fd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    var page: PdfRenderer.Page? = null
    return try {
        fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(fd)
        if (pageIndex !in 0 until renderer.pageCount) return null
        page = renderer.openPage(pageIndex)
        val maxWidth = 420
        val scale = maxWidth.toFloat() / page.width.toFloat().coerceAtLeast(1f)
        val width = (page.width * scale).toInt().coerceAtLeast(1)
        val height = (page.height * scale).toInt().coerceAtLeast(1)
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
            bmp.eraseColor(matteColorArgb)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { page?.close() }
        runCatching { renderer?.close() }
        runCatching { fd?.close() }
    }
}
