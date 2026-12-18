package com.kkc.sheettracker.ui.standards

import com.kkc.sheettracker.ui.components.appNavSidePadding
import com.kkc.sheettracker.ui.components.appNavBottomPadding
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.graphics.compositeOver
import com.kkc.sheettracker.ui.theme.kkcZebraTint
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle
import com.kkc.sheettracker.ui.components.KKCPillOption
import com.kkc.sheettracker.ui.components.KKCSlidingPillRow
import com.kkc.sheettracker.ui.components.LocalLandscapeChrome
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.kkc.sheettracker.data.MoldingLibraryRepository
import com.kkc.sheettracker.data.models.MoldingLibrary
import com.kkc.sheettracker.data.models.MoldingLibraryItem
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.components.LocalNavBarDecoration
import com.kkc.sheettracker.ui.components.NavBarSearchDecoration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.kkc.sheettracker.ui.effects.themeEffectsLedge

/**
 * Read-only molding profile library: category tabs + a grid of profile cards.
 * Data comes from [MoldingLibraryRepository], which reads the cache Hours Tracker publishes
 * under `.metadata/moldings_cache/` — this screen never writes anything.
 */
internal const val MOLDING_PREFS = "kkc_ui_prefs"
internal const val MOLDING_SHOW_MEASUREMENTS_KEY = "molding_show_measurements"

/** Narrowest molding card; the grid fits as many per row as the width allows. */
internal val MoldingCardMinWidth = 180.dp

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MoldingListScreen(
    repository: MoldingLibraryRepository,
    onBack: () -> Unit,
    onOpenMolding: ((MoldingLibraryItem) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    useStandardSheets: Boolean = false
) {
    val isDarkPreview = MoldingLibraryScreenLogic.shouldUseDarkPreview(isDarkTheme, useStandardSheets)
    val svgImageLoader = rememberSvgImageLoader()

    var library by remember { mutableStateOf(MoldingLibrary()) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    // The Measurements switch is remembered on this tablet across visits and restarts.
    val prefsContext = LocalContext.current
    val uiPrefs = remember(prefsContext) {
        prefsContext.getSharedPreferences(MOLDING_PREFS, android.content.Context.MODE_PRIVATE)
    }
    var showMeasurements by remember {
        mutableStateOf(uiPrefs.getBoolean(MOLDING_SHOW_MEASUREMENTS_KEY, false))
    }
    val setShowMeasurements: (Boolean) -> Unit = { on ->
        showMeasurements = on
        uiPrefs.edit().putBoolean(MOLDING_SHOW_MEASUREMENTS_KEY, on).apply()
    }
    val landscape = LocalLandscapeChrome.current
    var usageCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var searchQuery by remember { mutableStateOf(TextFieldValue("")) }
    var expandedItem by remember { mutableStateOf<MoldingLibraryItem?>(null) }
    var collapsedFrameGroups by remember { mutableStateOf(setOf<FrameStyleGroup>()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { repository.fetchLibrary() }
        library = loaded
        selectedCategory = MoldingLibraryScreenLogic.defaultCategory(loaded)
        usageCounts = withContext(Dispatchers.IO) { repository.fetchUsageCounts() }
    }

    val navBarDeco = LocalNavBarDecoration.current
    val focusManager = LocalFocusManager.current
    val currentSearchQuery = searchQuery
    val ownerId = "standards_molding_list"

    // Keep the decoration's identity stable across recompositions where the visible query
    // text hasn't changed -- constructing a fresh NavBarSearchDecoration (data class, fresh
    // lambdas) every recomposition made every reader see a "changed" value each time,
    // self-sustaining a recompose loop. Same bug and fix as UnifiedJobsScreen/JobsSearchNavBar.kt.
    val moldingSearchDecoration = remember(currentSearchQuery) {
        NavBarSearchDecoration(
            searchTextValue = currentSearchQuery,
            onSearchTextChange = { searchQuery = it },
            onGo = { focusManager.clearFocus() },
            isPartsEnabled = false,
            onParts = {},
            contextLine = if (currentSearchQuery.text.isNotBlank())
                "Filtering moldings by \"${currentSearchQuery.text}\"" else "",
            placeholder = "Search moldings...",
            showParts = false,
            onScan = null
        )
    }
    SideEffect {
        if (expandedItem != null) {
            if (navBarDeco.owner == ownerId) {
                navBarDeco.searchDecoration = null
                navBarDeco.keepSearchDeco = false
            }
        } else {
            navBarDeco.owner = ownerId
            navBarDeco.searchDecoration = moldingSearchDecoration
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (navBarDeco.owner == ownerId) {
                navBarDeco.searchDecoration = null
                navBarDeco.keepSearchDeco = false
                navBarDeco.owner = ""
            }
        }
    }

    val gridState = rememberLazyGridState()
    var isScrollingUp by remember { mutableStateOf(false) }

    LaunchedEffect(gridState) {
        var prevIndex = gridState.firstVisibleItemIndex
        var prevOffset = gridState.firstVisibleItemScrollOffset
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (currentIndex, currentOffset) ->
                if (currentIndex < prevIndex) {
                    isScrollingUp = true
                } else if (currentIndex > prevIndex) {
                    isScrollingUp = false
                } else if (currentOffset < prevOffset) {
                    isScrollingUp = true
                } else if (currentOffset > prevOffset) {
                    isScrollingUp = false
                }
                prevIndex = currentIndex
                prevOffset = currentOffset
            }
    }

    val extraPadding by animateDpAsState(
        targetValue = if (isScrollingUp) 100.dp else 0.dp,
        label = "scrollingUpPadding"
    )

    val listBottomPadding = appNavBottomPadding((if (navBarDeco.searchDecoration != null) 172.dp else 16.dp) + extraPadding)

    SharedTransitionLayout {
        Box(modifier = Modifier.fillMaxSize()) {
            com.kkc.sheettracker.ui.components.AppHeaderColumn(
                modifier = Modifier.fillMaxSize(),
                header = {
                    KKCTopAppBar(
                        title = { Text("Molding") },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            // Landscape: the switch sits beside the category slider instead.
                            if (!landscape) {
                                Text("Measurements", modifier = Modifier.padding(end = 4.dp))
                                Switch(checked = showMeasurements, onCheckedChange = setShowMeasurements)
                            }
                        }
                    )
                }
            ) {

                if (library.categories.isNotEmpty() || landscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = appNavSidePadding())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (library.categories.isNotEmpty()) {
                            Box(Modifier.weight(1f)) {
                                KKCSlidingPillRow(
                                    options = library.categories.map { category ->
                                        KKCPillOption(
                                            label = category,
                                            isSelected = category == selectedCategory,
                                            onClick = { selectedCategory = category }
                                        )
                                    },
                                    fillWidth = true
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (landscape) {
                            Text(
                                "Measurements",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(start = 16.dp, end = 8.dp)
                            )
                            Switch(checked = showMeasurements, onCheckedChange = setShowMeasurements)
                        }
                    }
                }

                val visible = MoldingLibraryScreenLogic.searchMoldings(
                    library = library,
                    selectedCategory = selectedCategory,
                    query = searchQuery.text
                )
                val isCrownBrowse = MoldingLibraryScreenLogic.isCrownBrowse(selectedCategory, searchQuery.text)

                LazyVerticalGrid(
                    state = gridState,
                    // As many compact cards per row as fit: ~4 in portrait, ~6 in landscape.
                    columns = GridCells.Adaptive(MoldingCardMinWidth),
                    contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = listBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize().padding(end = appNavSidePadding())
                ) {
                    if (isCrownBrowse) {
                        MoldingLibraryScreenLogic.crownFrameGroups(visible).forEach { (group, groupItems) ->
                            item(span = { GridItemSpan(maxLineSpan) }, key = "header-${group.name}") {
                                FrameStyleSectionHeader(
                                    modifier = Modifier.animateItem(),
                                    group = group,
                                    count = groupItems.size,
                                    collapsed = group in collapsedFrameGroups,
                                    onToggle = {
                                        collapsedFrameGroups = if (group in collapsedFrameGroups)
                                            collapsedFrameGroups - group
                                        else
                                            collapsedFrameGroups + group
                                    }
                                )
                            }
                            if (group !in collapsedFrameGroups) {
                                itemsIndexed(groupItems, key = { _, it -> it.id }) { index, item ->
                                    MoldingCard(
                                        // Cards fade in/out as the section opens/closes and the rest
                                        // of the grid glides into place.
                                        modifier = Modifier.animateItem(),
                                        item = item,
                                        repository = repository,
                                        svgImageLoader = svgImageLoader,
                                        showMeasurements = showMeasurements,
                                        usageCount = usageCounts[item.id] ?: 0,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        isExpanded = expandedItem?.id == item.id,
                                        isDarkPreview = isDarkPreview,
                                        onClick = { expandedItem = item }
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(visible, key = { _, it -> it.id }) { index, item ->
                            MoldingCard(
                                modifier = Modifier.animateItem(),
                                item = item,
                                repository = repository,
                                svgImageLoader = svgImageLoader,
                                showMeasurements = showMeasurements,
                                usageCount = usageCounts[item.id] ?: 0,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                isExpanded = expandedItem?.id == item.id,
                                isDarkPreview = isDarkPreview,
                                onClick = { expandedItem = item }
                            )
                        }
                    }
                }
            }

            // Transparent input-blocker: sits between the list content (Z=0) and the
            // overlay (Z=2). Any tap that misses an interactive element in the overlay
            // — e.g. a near-miss on the × button landing on the Settings icon behind it
            // — is swallowed here before it can reach the underlying screen.
            if (expandedItem != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false).consume()
                            }
                        }
                )
            }

            AnimatedVisibility(
                visible = expandedItem != null,
                enter = fadeIn() + scaleIn(initialScale = 0.95f),
                exit = fadeOut() + scaleOut(targetScale = 0.95f)
            ) {
                expandedItem?.let { item ->
                    MoldingDetailOverlay(
                        item = item,
                        repository = repository,
                        svgImageLoader = svgImageLoader,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedVisibility,
                        isDarkPreview = isDarkPreview,
                        onDismiss = { expandedItem = null }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MoldingCard(
    modifier: Modifier = Modifier,
    item: MoldingLibraryItem,
    repository: MoldingLibraryRepository,
    svgImageLoader: ImageLoader,
    showMeasurements: Boolean,
    usageCount: Int,
    sharedTransitionScope: SharedTransitionScope? = null,
    isExpanded: Boolean = false,
    isDarkPreview: Boolean = false,
    onClick: () -> Unit
) {
    var svgData by remember(item.id, showMeasurements, isDarkPreview) { mutableStateOf<Any?>(null) }
    LaunchedEffect(item.id, showMeasurements, isDarkPreview) {
        svgData = withContext(Dispatchers.IO) {
            if (isDarkPreview) {
                repository.profileSvgBytes(item.category, item.fileId, showMeasurements, isDarkPreview = true)
            } else {
                repository.profileSvgFile(item.category, item.fileId, showMeasurements)
            }
        }
    }

    val isDark = isDarkPreview
    val previewBgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardShape = RoundedCornerShape(12.dp)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

    // Compact card so a screen holds several rows: profile, then name and use count.
    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .themeEffectsLedge(cardShape)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .background(previewBgColor),
                contentAlignment = Alignment.Center
            ) {
                val baseImageModifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)

                val imageModifier = if (sharedTransitionScope != null) {
                    with(sharedTransitionScope) {
                        baseImageModifier.sharedElementWithCallerManagedVisibility(
                            sharedContentState = rememberSharedContentState(key = "molding-image-${item.id}"),
                            visible = !isExpanded
                        )
                    }
                } else {
                    baseImageModifier
                }

                AsyncImage(
                    model = svgData,
                    contentDescription = item.name,
                    imageLoader = svgImageLoader,
                    contentScale = ContentScale.Fit,
                    colorFilter = null,
                    modifier = imageModifier
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Used on $usageCount job${if (usageCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FrameStyleSectionHeader(
    modifier: Modifier = Modifier,
    group: FrameStyleGroup,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit
) {
    val rotation by animateFloatAsState(targetValue = if (collapsed) -90f else 0f, label = "chevron")
    // Themed like the sliders: two-color themes get a primary-color bar with a secondary-color
    // count pill; single-color themes keep the neutral bar with a primary-tinted count pill.
    val pillStyle = rememberKKCPillStyle()
    val filled = pillStyle.filledContainer
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (filled) pillStyle.container else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (filled) pillStyle.containerBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onToggle() }
            .themeEffectsLedge(RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (collapsed) "Expand ${group.label}" else "Collapse ${group.label}",
                    tint = if (filled) pillStyle.unselectedText else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(rotation)
                )
                Text(
                    text = group.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (filled) pillStyle.unselectedText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = pillStyle.fillColor,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = pillStyle.selectedText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}
