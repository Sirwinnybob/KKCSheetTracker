package com.kkc.sheettracker.ui.components

import com.kkc.sheettracker.ui.effects.themeEffectsLedge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.ui.components.icons.NavCalculatorSelected
import com.kkc.sheettracker.ui.components.icons.NavCalculatorUnselected
import com.kkc.sheettracker.ui.components.icons.NavSettingsSelected
import com.kkc.sheettracker.ui.components.icons.SupplyScanIcon
import com.kkc.sheettracker.ui.components.icons.ViewerDoneOffIcon
import com.kkc.sheettracker.ui.components.icons.ViewerDoneOnIcon
import com.kkc.sheettracker.ui.components.icons.ViewerReNestedIcon
import com.kkc.sheettracker.ui.components.icons.ViewerSkipIcon
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.boldGradientBrush
import com.kkc.sheettracker.ui.theme.contentColorFor
import com.kkc.sheettracker.ui.theme.kkcFrostedBaseColor
import com.kkc.sheettracker.ui.theme.kkcFrostedContentColor
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/** Height of one destination slot in the rail. Fixed, so icons never move. */
private val RailSlotHeight = 62.dp
private val RailCornerRadius = 20.dp
private const val TOOL_SLIDE_MS = 320

/** Positions a popup (shop keypad) on the content side of the rail, clamped to the visible window. */
internal class SideNavPopupPositionProvider(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset(
        (anchorBounds.left - popupContentSize.width - gapPx)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
        (anchorBounds.center.y - popupContentSize.height / 2)
            .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
    )
}

/** One rail slot: a destination, or the calculator toggle (always directly before Hours). */
internal sealed interface RailSlot {
    data class Destination(val destination: NavDestination) : RailSlot
    data object Calculator : RailSlot
}

/** Same order as the portrait bar: Calc sits right before Hours. */
internal fun railSlots(destinations: List<NavDestination>): List<RailSlot> = buildList {
    destinations.forEach { dest ->
        if (dest == NavDestination.HOURS) add(RailSlot.Calculator)
        add(RailSlot.Destination(dest))
    }
}

/** Which tool card the rail shows; extended controls win over decorations, as in portrait. */
internal fun railToolCardKind(
    hasExtended: Boolean,
    hasPen: Boolean,
    hasSearch: Boolean,
    hasCnc: Boolean,
    hasSpecialty: Boolean
): String = when {
    hasExtended -> "extended"
    hasPen -> "pen"
    hasSearch -> "search"
    hasCnc -> "cnc"
    hasSpecialty -> "specialty"
    else -> "none"
}

/**
 * Landscape navbar: ONE thin frosted rail on the right edge. Destinations sit in fixed 62dp slots
 * (labels always shown). When the screen has a navbar decoration, a second 76dp column slides in
 * inside the same glass, left of the icons, holding that decoration's controls stacked
 * vertically: long flat portrait buttons (Re-Nested, Skip, Done) become tall buttons with an icon
 * over a short horizontal label, so the rail uses the tall edge instead of eating the content's width.
 *
 * Redraw rules: icon slots never move or resize; selecting a destination only slides one highlight
 * behind them in the draw phase. Decoration controls keep a fixed layout; unavailable actions grey
 * out in place.
 *
 * Glass follows the CLAUDE.md frosted rule: external shadow, clip, then hazeEffect (full-opacity
 * fill), never a translucent Surface with shadowElevation.
 */
@Composable
internal fun LandscapeNavRail(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    onCalculatorClick: () -> Unit,
    isCalculatorOpen: Boolean,
    destinations: List<NavDestination>,
    supplyNotificationCount: Int,
    safetyNotificationCount: Int,
    hazeState: HazeState?,
    searchDecoration: NavBarSearchDecoration?,
    cncDecoration: NavBarCncDecoration?,
    specialtyDecoration: NavBarSpecialtyDecoration?,
    penDecoration: NavBarPenDecoration?,
    extendedControls: (@Composable RowScope.() -> Unit)?,
    onTimeclockBgEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowEnd = LocalLowEndMode.current
    // Keep the last value of each decoration so its column can finish sliding out after the
    // screen clears it (same as the portrait bar).
    var lastSearch by remember { mutableStateOf(searchDecoration) }
    var lastCnc by remember { mutableStateOf(cncDecoration) }
    var lastSpecialty by remember { mutableStateOf(specialtyDecoration) }
    var lastPen by remember { mutableStateOf(penDecoration) }
    var lastExtended by remember { mutableStateOf(extendedControls) }
    if (searchDecoration != null) lastSearch = searchDecoration
    if (cncDecoration != null) lastCnc = cncDecoration
    if (specialtyDecoration != null) lastSpecialty = specialtyDecoration
    if (penDecoration != null) lastPen = penDecoration
    if (extendedControls != null) lastExtended = extendedControls

    val toolKind = railToolCardKind(
        hasExtended = extendedControls != null,
        hasPen = penDecoration != null,
        hasSearch = searchDecoration != null,
        hasCnc = cncDecoration != null,
        hasSpecialty = specialtyDecoration != null
    )
    val shape = remember { RoundedCornerShape(RailCornerRadius) }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
            .padding(top = RailEdgeMargin, bottom = RailEdgeMargin, end = RailEdgeMargin)
            .railGlass(hazeState, shape)
    ) {
        AnimatedContent(
            targetState = toolKind,
            contentAlignment = Alignment.CenterEnd,
            transitionSpec = {
                if (lowEnd.animationsDisabled) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    val slide = tween<IntOffset>(TOOL_SLIDE_MS, easing = FastOutSlowInEasing)
                    ContentTransform(
                        targetContentEnter = slideInVertically(slide) { it / 6 } + fadeIn(tween(TOOL_SLIDE_MS)),
                        initialContentExit = slideOutVertically(slide) { it / 6 } + fadeOut(tween(TOOL_SLIDE_MS / 2)),
                        sizeTransform = SizeTransform(clip = true) { _, _ -> NavSpringSize }
                    )
                }
            },
            label = "railToolColumn"
        ) { kind ->
            if (kind != "none") {
                Row(Modifier.fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .width(RailToolColumnWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                    ) {
                        CompositionLocalProvider(LocalInNavRail provides true) {
                            when (kind) {
                                "search" -> lastSearch?.let { RailSearchColumn(it, hazeState) }
                                "cnc" -> lastCnc?.let { RailCncColumn(it) }
                                "specialty" -> lastSpecialty?.let { RailSpecialtyColumn(it) }
                                "pen" -> lastPen?.let { RailStackColumn(it.content) }
                                "extended" -> lastExtended?.let { RailStackColumn(it) }
                            }
                        }
                    }
                    VerticalDivider(
                        modifier = Modifier.padding(vertical = 18.dp),
                        color = kkcFrostedContentColor().copy(alpha = 0.15f)
                    )
                }
            }
        }
        RailIconColumn(
            currentDestination = currentDestination,
            onNavigate = onNavigate,
            onCalculatorClick = onCalculatorClick,
            isCalculatorOpen = isCalculatorOpen,
            destinations = destinations,
            supplyNotificationCount = supplyNotificationCount,
            safetyNotificationCount = safetyNotificationCount,
            onTimeclockBgEdit = onTimeclockBgEdit
        )
    }
}

/** Frosted glass: external shadow, clip, full-opacity Haze fill (CLAUDE.md frosted rule). */
@Composable
private fun Modifier.railGlass(hazeState: HazeState?, shape: Shape): Modifier {
    val lowEnd = LocalLowEndMode.current
    val surface = kkcFrostedBaseColor()
    val frostedTokens = LocalKKCThemeTokens.current.frosted
    val fill = remember(hazeState, surface, frostedTokens, lowEnd.blurDisabled) {
        if (hazeState != null && !lowEnd.blurDisabled) {
            Modifier.hazeEffect(
                hazeState,
                style = HazeDefaults.style(
                    backgroundColor = surface.copy(alpha = frostedTokens.backgroundAlpha.coerceIn(0.5f, 0.95f)),
                    blurRadius = frostedTokens.blurDp.coerceAtLeast(1f).dp
                )
            )
        } else {
            Modifier.background(surface)
        }
    }
    return this
        // Invisible: a rain theme's water gathers on the rail's top edge (HT's rail: rainLedge).
        .themeEffectsLedge(shape)
        .shadow(if (lowEnd.shadowsDisabled || lowEnd.webViewBlurSuppressed) 0.dp else 3.dp, shape, clip = false)
        .clip(shape)
        .then(fill)
        // Swallow taps on the glass's own gaps so they never fall through to the content.
        .clickable(interactionSource = null, indication = null, onClick = {})
}

@Composable
private fun RailIconColumn(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    onCalculatorClick: () -> Unit,
    isCalculatorOpen: Boolean,
    destinations: List<NavDestination>,
    supplyNotificationCount: Int,
    safetyNotificationCount: Int,
    onTimeclockBgEdit: () -> Unit
) {
    val lowEnd = LocalLowEndMode.current
    val slots = remember(destinations) { railSlots(destinations) }
    val selectedIndex = slots.indexOfFirst { it is RailSlot.Destination && it.destination == currentDestination }
    val slotPx = with(LocalDensity.current) { RailSlotHeight.toPx() }
    // The highlight's position is only read in graphicsLayer: a selection change slides it in the
    // draw phase without recomposing or re-laying out the slots.
    val highlightY by animateFloatAsState(
        targetValue = selectedIndex.coerceAtLeast(0) * slotPx,
        animationSpec = if (lowEnd.animationsDisabled) snap() else spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "railHighlightY"
    )

    val tokens = LocalKKCThemeTokens.current
    val palette = tokens.palette(LocalKKCIsDarkTheme.current)
    val onGlass = kkcFrostedContentColor()
    val selectedTint = if (tokens.boldMode) onGlass else MaterialTheme.colorScheme.primary
    val unselectedTint = if (tokens.boldMode) onGlass.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val indicatorShape = MaterialTheme.shapes.medium
    val indicatorColor = MaterialTheme.colorScheme.surfaceVariant
    fun Modifier.selectionFill(): Modifier =
        if (tokens.boldMode) background(boldGradientBrush(palette), indicatorShape, alpha = 0.55f)
        else background(indicatorColor, indicatorShape)

    val onOpenSettings = LocalOnOpenSettings.current
    val hasPendingUpdates = LocalHasPendingUpdates.current
    // System items live on the rail in landscape (owner): clock and battery on top, settings at the
    // bottom, destinations centered between them. Fixed slots, so nothing moves on navigation.
    Column(
        modifier = Modifier
            .width(RailIconColumnWidth)
            .fillMaxHeight()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SideHeaderClock(color = onGlass)
        BatteryIndicator(
            modifier = Modifier.padding(top = 4.dp),
            contentColor = onGlass
        )
    Box(
        modifier = Modifier
            .width(RailIconColumnWidth)
            .weight(1f),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            Box {
                if (selectedIndex >= 0) {
                    Box(
                        Modifier
                            .graphicsLayer { translationY = highlightY }
                            .padding(horizontal = 5.dp, vertical = 3.dp)
                            .width(RailIconColumnWidth - 10.dp)
                            .height(RailSlotHeight - 6.dp)
                            .selectionFill()
                    )
                }
                Column {
                    slots.forEach { slot ->
                        when (slot) {
                            RailSlot.Calculator -> RailItem(
                                icon = { tint ->
                                    Icon(
                                        if (isCalculatorOpen) NavCalculatorSelected else NavCalculatorUnselected,
                                        contentDescription = "Calculator",
                                        tint = tint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = "Calc",
                                tint = if (isCalculatorOpen) selectedTint else unselectedTint,
                                // The calculator is an overlay toggle, not a destination: its own
                                // static fill while open, the sliding highlight stays on the screen.
                                fill = if (isCalculatorOpen) Modifier.selectionFill() else Modifier,
                                onClick = onCalculatorClick
                            )
                            is RailSlot.Destination -> {
                                val dest = slot.destination
                                val selected = dest == currentDestination
                                val badge = when (dest) {
                                    NavDestination.SUPPLY -> supplyNotificationCount
                                    NavDestination.STANDARDS -> safetyNotificationCount
                                    else -> 0
                                }
                                Box {
                                    RailItem(
                                        icon = { tint ->
                                            val icon = @Composable {
                                                Icon(
                                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label,
                                                    tint = tint,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            if (badge > 0) BadgedBox(badge = { Badge { Text(badge.toString()) } }) { icon() } else icon()
                                        },
                                        label = dest.label,
                                        tint = if (selected) selectedTint else unselectedTint,
                                        fill = Modifier,
                                        onClick = { onNavigate(dest) }
                                    )
                                    if (dest == NavDestination.TIMECARD && selected) {
                                        NavEditBadge(
                                            onClick = onTimeclockBgEdit,
                                            modifier = Modifier.align(Alignment.TopEnd)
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
        RailItem(
            icon = { tint ->
                if (hasPendingUpdates) {
                    BadgedBox(badge = { Badge {} }) {
                        Icon(NavSettingsSelected, contentDescription = "Settings", tint = tint, modifier = Modifier.size(24.dp))
                    }
                } else {
                    Icon(NavSettingsSelected, contentDescription = "Settings", tint = tint, modifier = Modifier.size(24.dp))
                }
            },
            label = "Settings",
            tint = unselectedTint,
            fill = Modifier,
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun RailItem(
    icon: @Composable (tint: Color) -> Unit,
    label: String,
    tint: Color,
    fill: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(RailIconColumnWidth)
            .height(RailSlotHeight)
            .padding(horizontal = 5.dp, vertical = 3.dp)
            .clip(MaterialTheme.shapes.medium)
            .then(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            icon(tint)
            // Constant weight: selection only changes color, never a label's width.
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Colors for transparent/outlined controls on the glass (bold glass uses its contrast color). */
private data class RailGlassColors(val onGlass: Color, val text: Color, val hint: Color, val outline: Color, val bold: Boolean)

@Composable
private fun railGlassColors(): RailGlassColors {
    val bold = LocalKKCThemeTokens.current.boldMode
    val onGlass = kkcFrostedContentColor()
    return RailGlassColors(
        onGlass = onGlass,
        text = if (bold) onGlass else MaterialTheme.colorScheme.onSurface,
        hint = if (bold) onGlass.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
        outline = if (bold) onGlass.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
        bold = bold
    )
}

/**
 * A portrait-wide button made tall: full column width, [height] tall, icon on top and a short
 * horizontal label under it (never turned).
 */
@Composable
private fun RailTallButton(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    height: Dp,
    colors: ButtonColors,
    border: BorderStroke?,
    shape: Shape = RoundedCornerShape(18.dp),
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    fontWeight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        border = border,
        shape = shape,
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth().height(height)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Spacer(Modifier.height(8.dp))
            // Short horizontal label (owner: strip/rail text never runs turned).
            Text(
                label,
                style = textStyle,
                fontWeight = fontWeight,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

/**
 * Search, stacked in the 76dp column and bottom-aligned (thumb reach; stays above the keyboard):
 * hint running down the column, a tall field, then Go, Parts and Scan as square-ish buttons.
 * Parts keeps its place and greys out when there's nothing to show.
 */
@Composable
private fun RailSearchColumn(dec: NavBarSearchDecoration, hazeState: HazeState?) {
    val lowEnd = LocalLowEndMode.current
    val colors = railGlassColors()
    var isShopKeypadVisible by remember { mutableStateOf(false) }
    var useAndroidKeyboard by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(dec.shopKeypadEnabled, dec.placeholder) {
        isShopKeypadVisible = false
        useAndroidKeyboard = false
    }
    LaunchedEffect(dec.shopKeypadEnabled, useAndroidKeyboard) {
        if (dec.shopKeypadEnabled && useAndroidKeyboard) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val buttonColors = if (colors.bold) ButtonDefaults.buttonColors(
        containerColor = colors.onGlass.copy(alpha = 0.22f),
        contentColor = colors.onGlass,
        disabledContainerColor = colors.onGlass.copy(alpha = 0.08f),
        disabledContentColor = colors.onGlass.copy(alpha = 0.45f)
    ) else ButtonDefaults.buttonColors()
    val fieldShape = remember { RoundedCornerShape(14.dp) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (dec.contextLine.isNotBlank()) {
            Text(
                text = dec.contextLine,
                style = MaterialTheme.typography.labelMedium,
                color = colors.hint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).rotatedVertical()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(fieldShape)
                .background(colors.onGlass.copy(alpha = 0.08f))
                .border(1.dp, colors.onGlass.copy(alpha = 0.25f), fieldShape)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val empty = dec.searchTextValue.text.isEmpty()
            if (dec.shopKeypadEnabled && !useAndroidKeyboard) {
                Box(
                    modifier = Modifier.fillMaxSize().clickable { isShopKeypadVisible = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (empty) {
                        Icon(Icons.Default.Search, contentDescription = dec.placeholder, tint = colors.hint)
                    } else {
                        Text(dec.searchTextValue.text, style = MaterialTheme.typography.titleMedium, color = colors.text, maxLines = 1)
                    }
                }
            } else {
                BasicTextField(
                    value = dec.searchTextValue,
                    onValueChange = dec.onSearchTextChange,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.text, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { dec.onGo() }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (empty) {
                                Icon(Icons.Default.Search, contentDescription = dec.placeholder, tint = colors.hint)
                            }
                            inner()
                        }
                    }
                )
            }
        }
        Button(
            onClick = { dec.onGo() },
            shape = RoundedCornerShape(16.dp),
            colors = buttonColors,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Go", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        if (dec.showParts) {
            Button(
                onClick = { dec.onParts() },
                enabled = dec.isPartsEnabled,
                shape = RoundedCornerShape(16.dp),
                colors = buttonColors,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Parts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
        dec.onScan?.let { onScan ->
            FilledTonalIconButton(
                onClick = onScan,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(SupplyScanIcon, contentDescription = "Scan barcode", modifier = Modifier.size(22.dp))
            }
        }
    }
    if (dec.shopKeypadEnabled && isShopKeypadVisible) {
        ShopKeypadPopup(
            hazeState = hazeState,
            blurEnabled = !lowEnd.blurDisabled,
            shadowsEnabled = !lowEnd.shadowsDisabled && !lowEnd.webViewBlurSuppressed,
            onDismiss = { isShopKeypadVisible = false },
            onKey = { key -> dec.onSearchTextChange(applyShopKeypadKey(dec.searchTextValue, key)) },
            onUseAndroidKeyboard = {
                isShopKeypadVisible = false
                useAndroidKeyboard = true
            },
            besideRail = true
        )
    }
}

/**
 * Sheet viewer CNC actions in the 76dp column. Paging at the top, actions at the bottom:
 *
 *   [<]  Sheet 3/12  [>]  [Parts]        paging + part search, top
 *   [Red / Blue]                         file switch, highlight slides up/down
 *   [ReNest]  [Skip]  [ DONE ]           icon over a short horizontal label; Done is the tallest, filled
 *
 * Every control is always present; prev/next grey out at the ends.
 */
@Composable
private fun RailCncColumn(dec: NavBarCncDecoration) {
    val colors = railGlassColors()
    val isRenested = dec.isRenested
    val isSkipped = dec.sheetStatus == SheetStatus.SKIPPED
    val isComplete = dec.sheetStatus == SheetStatus.COMPLETE || dec.sheetStatus == SheetStatus.HAS_BAD_PARTS
    val doneIdleFill = if (colors.bold) colors.onGlass else MaterialTheme.colorScheme.primary

    // Sheet paging + part search live at the bottom of the left strip (SideStripSheetPager),
    // owner's call; the rail keeps only the sheet's actions, bottom-aligned.
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (dec.pendingBadPartCount > 0) {
                val bad = KKCThemeColors.statusColors.bad
                Button(
                    onClick = dec.onReportBadParts,
                    enabled = !isRenested,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = bad, contentColor = contentColorFor(bad)),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth().height(72.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("Report", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Text("${dec.pendingBadPartCount} bad", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
            }
            dec.cncSwitch?.let {
                CncFileSwitchVertical(
                    spec = it,
                    onGlass = colors.onGlass,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isRenested
                )
            }
            RailTallButton(
                label = "ReNest",
                icon = { Icon(ViewerReNestedIcon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = dec.onToggleRenested,
                height = 84.dp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRenested) KKCThemeColors.statusColors.remakeBg else Color.Transparent,
                    contentColor = if (isRenested) Color.White else colors.text
                ),
                // Border always drawn (transparent when active) so the button never changes shape.
                border = BorderStroke(1.5.dp, if (isRenested) Color.Transparent else colors.outline)
            )
            RailTallButton(
                label = if (isSkipped) "Unskip" else "Skip",
                icon = { Icon(ViewerSkipIcon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = dec.onToggleSkip,
                enabled = !isRenested,
                height = 76.dp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSkipped) KKCThemeColors.statusColors.skipBg else Color.Transparent,
                    contentColor = if (isSkipped) Color.White else colors.text
                ),
                border = if (isSkipped || isRenested) null else BorderStroke(1.5.dp, KKCThemeColors.statusColors.skipBorder)
            )
            // The one primary action on the sheet: tallest, filled, bold.
            RailTallButton(
                label = "Done",
                icon = {
                    Icon(
                        if (isComplete) ViewerDoneOnIcon else ViewerDoneOffIcon,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                },
                onClick = dec.onToggleComplete,
                enabled = !isRenested,
                height = 120.dp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isComplete) KKCThemeColors.statusColors.complete else doneIdleFill,
                    contentColor = if (isComplete) MaterialTheme.colorScheme.onPrimary
                                   else if (colors.bold) contentColorFor(doneIdleFill)
                                   else MaterialTheme.colorScheme.onPrimary
                ),
                border = null,
                textStyle = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/**
 * Landscape sheet viewer: sheet paging at the bottom of the left header strip (owner's call):
 * up arrow, "Sheet 3/12" (opens the sheet list), down arrow, then part search.
 * Fixed layout; prev/next grey out at the ends.
 */
@Composable
fun SideStripSheetPager(dec: NavBarCncDecoration, modifier: Modifier = Modifier) {
    val tonal = IconButtonDefaults.filledTonalIconButtonColors()
    val content = androidx.compose.material3.LocalContentColor.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FilledTonalIconButton(
            onClick = dec.onPrevPage,
            enabled = dec.currentPage > 1,
            colors = tonal,
            modifier = Modifier.size(52.dp)
        ) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous sheet", modifier = Modifier.size(30.dp))
        }
        Column(
            modifier = Modifier
                .width(SideStripItemWidth)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = dec.onOpenToc),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Sheet", style = MaterialTheme.typography.labelSmall, color = content.copy(alpha = 0.75f))
            Text(
                "${dec.currentPage}/${dec.totalPages}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1
            )
        }
        FilledTonalIconButton(
            onClick = dec.onNextPage,
            enabled = dec.currentPage < dec.totalPages,
            colors = tonal,
            modifier = Modifier.size(52.dp)
        ) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next sheet", modifier = Modifier.size(30.dp))
        }
        KKCStripButton(label = "Parts", icon = Icons.Default.Search, onClick = dec.onOpenSearch,
            enabled = !dec.isRenested,
            border = BorderStroke(1.dp, content.copy(alpha = 0.35f)))
    }
}

/** Specialty: one filled square "+" (Add Item) button, bottom of the column. */
@Composable
private fun RailSpecialtyColumn(dec: NavBarSpecialtyDecoration) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
        Button(
            onClick = dec.onAddItem,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Item", modifier = Modifier.size(32.dp))
        }
    }
}

/**
 * Row-built toolbars (pen markup, extended controls) stacked down the column, bottom-aligned.
 * Items wider than the column are turned 90 degrees ([SideStripStack]). Toolbars that know the
 * rail ([LocalInNavRail], e.g. [com.kkc.sheettracker.ui.markup.PdfMarkupToolbar]) emit their own
 * narrow vertical layout.
 */
@Composable
private fun RailStackColumn(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
        SideStripStack(
            modifier = Modifier.fillMaxWidth(),
            title = {},
            actions = { with(StripRowScope) { content() } },
            fillHeight = false
        )
    }
}
