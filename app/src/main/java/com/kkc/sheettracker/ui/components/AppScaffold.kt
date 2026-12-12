package com.kkc.sheettracker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.ui.theme.KKCSpacing
import com.kkc.sheettracker.ui.theme.contentColorFor
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.boldGradientBrush
import com.kkc.sheettracker.ui.theme.kkcFrostedBaseColor
import com.kkc.sheettracker.ui.theme.kkcFrostedContentColor
import com.kkc.sheettracker.ui.timecard.BgPickerSheet
import com.kkc.sheettracker.ui.components.icons.*
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import com.kkc.sheettracker.ui.effects.themeEffectsNavBarAnchor

// ── Shared animation specs ─────────────────────────────────────────────────────
private val NavEasing    = FastOutSlowInEasing
private val NavAnimDp    = tween<Dp>(440,    easing = NavEasing)
private val NavAnimFloat = tween<Float>(440, easing = NavEasing)
private val NavAnimEnter = tween<Float>(340, delayMillis = 90, easing = NavEasing)
private val NavAnimExit  = tween<Float>(280, easing = NavEasing)

// Horizontal decoration-tab slide duration (search ↔ pen ↔ cnc …).
private const val NAV_SLIDE_MS = 440

private val ShopKeypadRows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("0", "A", "B"),
    listOf("C", "D", "E"),
    listOf("F", "G", "\b")
)

// Size/shape morphs use a softly-tuned spring so the bar grows and SETTLES
// organically (enlarge/shrink) instead of the mechanical linear-feel of a tween.
// Slight underdamping (0.82) gives a barely-perceptible settle at the end — premium,
// not bouncy. StiffnessLow keeps the morph slow and deliberate.
internal val NavSpringDp   = spring<Dp>(
    dampingRatio = 0.82f,
    stiffness    = Spring.StiffnessLow
)
// Drives expandVertically/shrinkVertically and AnimatedContent's SizeTransform for the
// decoration/extended panels. Same overshoot problem as the corner radius: underdamping on a
// size animation reads as the whole bar growing past its final height then settling back down
// ("gets bigger then gets smaller"). Critically damped removes that without slowing the morph.
internal val NavSpringSize = spring<IntSize>(
    dampingRatio        = 1f,
    stiffness           = Spring.StiffnessLow,
    visibilityThreshold = IntSize(1, 1)
)

enum class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", NavDashboardSelected, NavDashboardUnselected),
    JOBS("jobs", "Jobs", NavJobsSelected, NavJobsUnselected),
    SEARCH("search", "Search", NavSearchSelected, NavSearchUnselected),
    HOURS("hours", "Hours", NavHoursSelected, NavHoursUnselected),
    TIMECARD("timecard", "Timeclock", NavTimeclockSelected, NavTimeclockUnselected),
    SUPPLY("supply", "Supply", NavSupplySelected, NavSupplyUnselected),
    SETTINGS("settings", "Settings", NavSettingsSelected, NavSettingsUnselected),
    STANDARDS("standards", "Library", NavLibrarySelected, NavLibraryUnselected)
}

@Composable
fun AppBottomNavBar(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    onCalculatorClick: () -> Unit,
    isCalculatorOpen: Boolean,
    minimized: Boolean,
    modifier: Modifier = Modifier,
    destinations: List<NavDestination> = NavDestination.entries,
    supplyNotificationCount: Int = 0,
    safetyNotificationCount: Int = 0,
    hazeState: HazeState? = null,
    searchDecoration: NavBarSearchDecoration? = null,
    cncDecoration: NavBarCncDecoration? = null,
    specialtyDecoration: NavBarSpecialtyDecoration? = null,
    penDecoration: NavBarPenDecoration? = null,
    extendedControls: (@Composable RowScope.() -> Unit)? = null
) {
    var showBgPicker by remember { mutableStateOf(false) }
    if (showBgPicker) {
        BgPickerSheet(onDismiss = { showBgPicker = false })
    }

    if (LocalLandscapeChrome.current) {
        // Landscape: a rail on the right; decorations live in a tool card docked beside it.
        // Separate composable — the portrait bar below is untouched (Hours Tracker mirrors it).
        LandscapeNavRail(
            currentDestination = currentDestination,
            onNavigate = onNavigate,
            onCalculatorClick = onCalculatorClick,
            isCalculatorOpen = isCalculatorOpen,
            destinations = destinations,
            supplyNotificationCount = supplyNotificationCount,
            safetyNotificationCount = safetyNotificationCount,
            hazeState = hazeState,
            searchDecoration = searchDecoration,
            cncDecoration = cncDecoration,
            specialtyDecoration = specialtyDecoration,
            penDecoration = penDecoration,
            extendedControls = extendedControls,
            onTimeclockBgEdit = { showBgPicker = true },
            modifier = modifier
        )
        return
    }

    // Single always-mounted bar. Full ↔ minimized ↔ extended is one morphing
    // surface — height, corner radius, icon size and labels all settle on the
    // shared spring instead of two surfaces sliding past each other.
    Box(modifier = modifier.fillMaxWidth()) {
        MorphingNavBar(
            currentDestination = currentDestination,
            onNavigate = onNavigate,
            onCalculatorClick = onCalculatorClick,
            isCalculatorOpen = isCalculatorOpen,
            minimized = minimized,
            destinations = destinations,
            supplyNotificationCount = supplyNotificationCount,
            safetyNotificationCount = safetyNotificationCount,
            hazeState = hazeState,
            searchDecoration = searchDecoration,
            cncDecoration = cncDecoration,
            specialtyDecoration = specialtyDecoration,
            penDecoration = penDecoration,
            extendedControls = extendedControls,
            onTimeclockBgEdit = { showBgPicker = true }
        )
    }
}

@Composable
internal fun NavEditBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.TopEnd
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = "Edit background",
                modifier = Modifier.size(10.dp),
                tint = Color.White
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════
// KEEP IN SYNC — HOURS TRACKER MIRRORS THIS NAVBAR
// When KKC opens Hours Tracker (com.example.timecard) it sends this bar's resolved look as
// intent extras and Hours Tracker draws a copy of the FULL (labels shown) state of this bar.
// Mirror lives in C:\Scripts\Hours Tracker\AndroidApp\app\src\main\java\com\example\timecard\kkcnav\
//   KkcNavBar.kt          ← MorphingNavBar + MorphingNavIconRow (full state)
//   KkcNavBarModel.kt     ← labels, Calc-before-Hours slot order, badge rules, tint rules, alpha clamp
//   KkcNavIcons.kt        ← NavIcons.kt (verbatim copy, package changed)
//   KkcIconDsl.kt         ← IconDsl.kt (verbatim copy, package changed)
//   KkcNavTypography.kt   ← Type.kt InterFontFamily + labelSmall
//   KkcNavBarContract.kt  ← navigation/KkcNavBarContract.kt
// Values that MUST match: side margin 24dp, bottom gap 12dp, bar corner 20dp, row min height
// 44dp + padding 24x4dp, SpaceEvenly + weight(1f) slots, item padding 14x8dp, spacedBy 3dp,
// icon 22dp, Calc slot before Hours, tints (bold: frosted content / @0.8; else primary /
// onSurfaceVariant), selection bg (bold: gradient @0.55; else surfaceVariant; shape
// shapes.medium), badges (Supply = supply count, Library = safety count), glass fill
// (Haze @ alpha.coerceIn(0.5,0.95), else solid frosted base), external shadow 3dp (0 when
// shadows disabled or WebView blur suppressed), Haze style (blur coerceAtLeast 1dp), label
// style Inter Medium 11sp/16sp/0.5sp (Bold when selected), label maxLines 1 + ellipsis only
// when animations are on (none in low-end and for Calc), animation specs (NavSpringDp,
// snap() when low-end animations are off).
// Change any of these here → change the mirror in the SAME session. A new value the mirror
// needs goes through KkcNavBarContract and bumps VERSION in BOTH repos.
// Full rules: KKCSheetTracker CLAUDE.md "KKC navbar mirror (Hours Tracker)".
// ═══════════════════════════════════════════════════════════════════════════════════════════
/**
 * Unified nav icon row used in both full and minimized bars.
 * Icons animate size via [iconSize]; labels animate in/out via [showLabels].
 * No composable is swapped — everything morphs in place.
 */
@Composable
private fun MorphingNavIconRow(
    destinations: List<NavDestination>,
    currentDestination: NavDestination,
    isCalculatorOpen: Boolean,
    supplyNotificationCount: Int,
    safetyNotificationCount: Int = 0,
    onNavigate: (NavDestination) -> Unit,
    onCalculatorClick: () -> Unit,
    onTimeclockBgEdit: () -> Unit = {},
    iconSize: Dp,
    showLabels: Boolean
) {
    val lowEnd = LocalLowEndMode.current
    val navPadSpec = if (!lowEnd.animationsDisabled) NavSpringDp else snap()
    val hPad by animateDpAsState(if (showLabels) 14.dp else 8.dp, navPadSpec, label = "navItemHPad")
    val vPad by animateDpAsState(if (showLabels) 8.dp else 6.dp, navPadSpec, label = "navItemVPad")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = KKCSpacing.navBarHorizontal, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val indicatorShape = MaterialTheme.shapes.medium
        val indicatorColor = MaterialTheme.colorScheme.surfaceVariant
        val navBoldTokens = LocalKKCThemeTokens.current
        val navBoldPalette = navBoldTokens.palette(LocalKKCIsDarkTheme.current)
        // Bold mode tints the glass with the theme glow; primary/onSurfaceVariant can land
        // right on that tint (e.g. green on green in dark mode), so use a contrast-picked color.
        val onGlass = kkcFrostedContentColor()
        val selectedTint = if (navBoldTokens.boldMode) onGlass else MaterialTheme.colorScheme.primary
        val unselectedTint = if (navBoldTokens.boldMode) onGlass.copy(alpha = 0.8f)
                             else MaterialTheme.colorScheme.onSurfaceVariant
        fun Modifier.navSelectionBackground(active: Boolean): Modifier {
            if (!active) return this
            return if (navBoldTokens.boldMode) {
                background(brush = boldGradientBrush(navBoldPalette), shape = indicatorShape, alpha = 0.55f)
            } else {
                background(color = indicatorColor, shape = indicatorShape)
            }
        }

        destinations.forEach { dest ->
            // Calculator slot before HOURS destination
            if (dest == NavDestination.HOURS) {
                // Fixed-width slot (not sized from content) so the icon's horizontal center
                // stays put as its size/padding/label animate — see the per-destination Box
                // below for why content-driven widths under SpaceEvenly cause a post-shrink
                // horizontal shift.
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .clip(indicatorShape)
                            .navSelectionBackground(isCalculatorOpen)
                            .clickable { onCalculatorClick() }
                            .padding(horizontal = hPad, vertical = vPad),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            if (isCalculatorOpen) NavCalculatorSelected else NavCalculatorUnselected,
                            contentDescription = "Calculator",
                            tint = if (isCalculatorOpen) selectedTint else unselectedTint,
                            modifier = Modifier.size(iconSize)
                        )
                        if (!lowEnd.animationsDisabled) {
                            AnimatedVisibility(
                                visible = showLabels,
                                enter = expandVertically(NavSpringSize) + fadeIn(NavAnimEnter),
                                exit  = shrinkVertically(NavSpringSize) + fadeOut(NavAnimExit)
                            ) {
                                Text(
                                    text = "Calc",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isCalculatorOpen) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCalculatorOpen) selectedTint else unselectedTint
                                )
                            }
                        } else if (showLabels) {
                            Text(
                                text = "Calc",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCalculatorOpen) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCalculatorOpen) selectedTint else unselectedTint
                            )
                        }
                    }
                }
            }

            val selected    = dest == currentDestination
            val iconContent = @Composable {
                Icon(
                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                    tint = if (selected) selectedTint else unselectedTint,
                    modifier = Modifier.size(iconSize)
                )
            }

            // Fixed-width slot: under Arrangement.SpaceEvenly, each item's width was driven by
            // its own content (icon + optional label), which changes size during the morph.
            // The label's exit transition (shrinkVertically) only animates height, not width —
            // so the item keeps reporting the wider label-included width for the whole fade,
            // then snaps to the narrower icon-only width the instant the label finishes
            // leaving composition. SpaceEvenly recomputes gaps off that width, so every icon in
            // the row jumps sideways at that instant. A fixed weight(1f) slot removes the
            // feedback loop: the icon's center is pinned regardless of how its content resizes.
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                // Inner wrap-content box keeps the edit badge anchored to the icon/label
                // column's own corner rather than the fixed slot's (wider) corner.
                Box {
                    Column(
                        modifier = Modifier
                            .clip(indicatorShape)
                            .navSelectionBackground(selected)
                            .clickable { onNavigate(dest) }
                            .padding(horizontal = hPad, vertical = vPad),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val badgeCount = when (dest) {
                            NavDestination.SUPPLY -> supplyNotificationCount
                            NavDestination.STANDARDS -> safetyNotificationCount
                            else -> 0
                        }
                        if (badgeCount > 0) {
                            BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                iconContent()
                            }
                        } else {
                            iconContent()
                        }
                        if (!lowEnd.animationsDisabled) {
                            AnimatedVisibility(
                                visible = showLabels,
                                enter = expandVertically(NavSpringSize) + fadeIn(NavAnimEnter),
                                exit  = shrinkVertically(NavSpringSize) + fadeOut(NavAnimExit)
                            ) {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) selectedTint else unselectedTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else if (showLabels) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) selectedTint else unselectedTint
                            )
                        }
                    }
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

// ═══════════════════════════════════════════════════════════════════════════════════════════
// KEEP IN SYNC — HOURS TRACKER MIRRORS THIS NAVBAR
// When KKC opens Hours Tracker (com.example.timecard) it sends this bar's resolved look as
// intent extras and Hours Tracker draws a copy of the FULL (labels shown) state of this bar.
// Mirror lives in C:\Scripts\Hours Tracker\AndroidApp\app\src\main\java\com\example\timecard\kkcnav\
//   KkcNavBar.kt          ← MorphingNavBar + MorphingNavIconRow (full state)
//   KkcNavBarModel.kt     ← labels, Calc-before-Hours slot order, badge rules, tint rules, alpha clamp
//   KkcNavIcons.kt        ← NavIcons.kt (verbatim copy, package changed)
//   KkcIconDsl.kt         ← IconDsl.kt (verbatim copy, package changed)
//   KkcNavTypography.kt   ← Type.kt InterFontFamily + labelSmall
//   KkcNavBarContract.kt  ← navigation/KkcNavBarContract.kt
// Values that MUST match: side margin 24dp, bottom gap 12dp, bar corner 20dp, row min height
// 44dp + padding 24x4dp, SpaceEvenly + weight(1f) slots, item padding 14x8dp, spacedBy 3dp,
// icon 22dp, Calc slot before Hours, tints (bold: frosted content / @0.8; else primary /
// onSurfaceVariant), selection bg (bold: gradient @0.55; else surfaceVariant; shape
// shapes.medium), badges (Supply = supply count, Library = safety count), glass fill
// (Haze @ alpha.coerceIn(0.5,0.95), else solid frosted base), external shadow 3dp (0 when
// shadows disabled or WebView blur suppressed), Haze style (blur coerceAtLeast 1dp), label
// style Inter Medium 11sp/16sp/0.5sp (Bold when selected), label maxLines 1 + ellipsis only
// when animations are on (none in low-end and for Calc), animation specs (NavSpringDp,
// snap() when low-end animations are off).
// Change any of these here → change the mirror in the SAME session. A new value the mirror
// needs goes through KkcNavBarContract and bumps VERSION in BOTH repos.
// Full rules: KKCSheetTracker CLAUDE.md "KKC navbar mirror (Hours Tracker)".
// ═══════════════════════════════════════════════════════════════════════════════════════════
@Composable
private fun MorphingNavBar(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    onCalculatorClick: () -> Unit,
    isCalculatorOpen: Boolean,
    minimized: Boolean,
    destinations: List<NavDestination>,
    supplyNotificationCount: Int,
    safetyNotificationCount: Int = 0,
    hazeState: HazeState? = null,
    searchDecoration: NavBarSearchDecoration? = null,
    cncDecoration: NavBarCncDecoration? = null,
    specialtyDecoration: NavBarSpecialtyDecoration? = null,
    penDecoration: NavBarPenDecoration? = null,
    extendedControls: (@Composable RowScope.() -> Unit)? = null,
    onTimeclockBgEdit: () -> Unit = {}
) {
    val lowEnd = LocalLowEndMode.current
    var isShopKeypadVisible by remember { mutableStateOf(false) }
    var useAndroidKeyboardForShopSearch by remember { mutableStateOf(false) }
    val shopSearchFocusRequester = remember { FocusRequester() }
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    // Cache last non-null values so exit animations can still render content
    // when the parent clears decorations before the slide completes.
    var lastSearch    by remember { mutableStateOf(searchDecoration) }
    var lastCnc       by remember { mutableStateOf(cncDecoration) }
    var lastSpecialty by remember { mutableStateOf(specialtyDecoration) }
    var lastPen       by remember { mutableStateOf(penDecoration) }
    if (searchDecoration != null)    lastSearch    = searchDecoration
    if (cncDecoration != null)       lastCnc       = cncDecoration
    if (specialtyDecoration != null) lastSpecialty = specialtyDecoration
    if (penDecoration != null)       lastPen       = penDecoration

    val showExtended    = extendedControls != null
    val hasDecoration   = searchDecoration != null || cncDecoration != null ||
                          specialtyDecoration != null || penDecoration != null
    // Decorations belong to the non-extended bar (can be minimized or full size).
    val showDecorations = !showExtended && hasDecoration
    // Labels only in the roomy full bar (not minimized, not showing extended controls).
    val showLabels      = !minimized && !showExtended

    // Icons morph: 22 (full+labels) → 20 (minimized pill) → 18 (decoration/extended when minimized).
    val iconSizeSpec = if (!lowEnd.animationsDisabled) NavSpringDp else snap()
    val minIconSize by animateDpAsState(
        targetValue   = when {
            showExtended    -> 18.dp
            showDecorations && minimized -> 18.dp
            minimized       -> 20.dp
            else            -> 22.dp
        },
        animationSpec = iconSizeSpec,
        label         = "navIconSize"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start  = KKCSpacing.floatingNavMinSideMargin,
                end    = KKCSpacing.floatingNavMinSideMargin,
                bottom = KKCSpacing.floatingNavBottomGap
            )
    ) {
        // Fixed, not state-dependent: RoundedCornerShape already clamps its radius to half of
        // the bar's current (animated) height every frame, so a single constant here still
        // renders as a full pill whenever the bar is short (minimized icon row, or this radius
        // exceeding half-height) and eases into a softly-rounded rect with flat sides once the
        // bar grows taller than 2x this value (expanded panel). Previously this swapped between
        // 20dp and 999dp ("always full pill") depending on state, which raced against the
        // height animation from both directions — animating it caused a mid-transition snap,
        // and even a plain instant swap popped on collapse (999 wins the clamp immediately
        // while the bar is still tall from being expanded, before the shrink has caught down).
        // One constant removes the race entirely: only the height moves.
        val cornerRadius = 20.dp
        val minNavShape = remember { RoundedCornerShape(cornerRadius) }
        val minHazeSurface = kkcFrostedBaseColor()
        val frostedTokens = LocalKKCThemeTokens.current.frosted
        val minHazeModifier = remember(hazeState, minHazeSurface, frostedTokens, lowEnd.blurDisabled) {
            if (hazeState != null && !lowEnd.blurDisabled)
                Modifier.hazeEffect(
                    hazeState,
                    style = HazeDefaults.style(
                        backgroundColor = minHazeSurface.copy(alpha = frostedTokens.backgroundAlpha.coerceIn(0.5f, 0.95f)),
                        blurRadius = frostedTokens.blurDp.coerceAtLeast(1f).dp
                    )
                )
            else Modifier.background(minHazeSurface)
        }
        // Keep the shadow outside the clipped Haze layer (AGENTS.md frosted-glass pattern).
        // A transparent Surface with shadowElevation lets its shadow bleed into the glass.
        // themeEffectsNavBarAnchor: invisible (no layout or drawing change), so nothing to mirror in
        // Hours Tracker's kkcnav; it only tells a theme's snow where to pile up.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .themeEffectsNavBarAnchor(currentDestination)
                .shadow(if (lowEnd.shadowsDisabled || lowEnd.webViewBlurSuppressed) 0.dp else 3.dp, minNavShape, clip = false)
                .clip(minNavShape)
                .then(minHazeModifier)
                // Swallow taps on the bar's own gaps (between/around buttons) so they never
                // fall through to the sheet/content underneath. Child buttons still get their
                // taps first; this only catches what they don't.
                .clickable(interactionSource = null, indication = null, onClick = {})
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ── Extended controls (Hardwoods cut list, etc.) — full-bar path
                    if (!lowEnd.animationsDisabled) {
                        AnimatedVisibility(
                            visible = showExtended,
                            enter   = expandVertically(NavSpringSize) + fadeIn(NavAnimEnter),
                            exit    = shrinkVertically(NavSpringSize) + fadeOut(NavAnimExit)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                content = extendedControls ?: {}
                            )
                        }
                    } else if (showExtended) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = extendedControls ?: {}
                        )
                    }

                    // ── Decoration tabs — slide horizontally between types ─────
                    val activeDecor = when {
                        !showDecorations            -> "none"
                        penDecoration != null       -> "pen"
                        searchDecoration != null    -> "search"
                        cncDecoration != null       -> "cnc"
                        specialtyDecoration != null -> "specialty"
                        else                        -> "none"
                    }

                    val decorOrder = listOf("none", "search", "cnc", "specialty", "pen")
                    AnimatedContent(
                        targetState = activeDecor,
                        transitionSpec = {
                            if (!lowEnd.animationsDisabled) {
                                val forward = decorOrder.indexOf(targetState) > decorOrder.indexOf(initialState)
                                val inOffset: (Int) -> Int  = { if (forward) it else -it }
                                val outOffset: (Int) -> Int = { if (forward) -it else it }
                                // Horizontal slide for the tab swap; height grows/shrinks on
                                // the shared spring so the bar settles organically as content
                                // of different heights (search vs pen vs cnc) slides through.
                                ContentTransform(
                                    targetContentEnter = slideInHorizontally(tween(NAV_SLIDE_MS, easing = NavEasing), inOffset),
                                    initialContentExit = slideOutHorizontally(tween(NAV_SLIDE_MS, easing = NavEasing), outOffset),
                                    sizeTransform      = SizeTransform(clip = true) { _, _ -> NavSpringSize }
                                )
                            } else {
                                fadeIn(animationSpec = snap()) togetherWith fadeOut(animationSpec = snap())
                            }
                        },
                        label = "decorationTabs"
                    ) { decor ->
                        if (decor != "none") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 0.dp)
                            ) {
                                when (decor) {
                                    "search" -> lastSearch?.let { dec ->
                                        LaunchedEffect(dec.shopKeypadEnabled, dec.placeholder) {
                                            isShopKeypadVisible = false
                                            useAndroidKeyboardForShopSearch = false
                                        }
                                        LaunchedEffect(dec.shopKeypadEnabled, useAndroidKeyboardForShopSearch) {
                                            if (dec.shopKeypadEnabled && useAndroidKeyboardForShopSearch) {
                                                shopSearchFocusRequester.requestFocus()
                                                softwareKeyboardController?.show()
                                            }
                                        }
                                        val searchBold = LocalKKCThemeTokens.current.boldMode
                                        val searchOnGlass = kkcFrostedContentColor()
                                        val searchHint = if (searchBold) searchOnGlass.copy(alpha = 0.75f)
                                                         else MaterialTheme.colorScheme.onSurfaceVariant
                                        // Bold glass: default primary buttons can vanish into the tint,
                                        // so use a translucent chip of the contrast color instead.
                                        val searchButtonColors = if (searchBold) ButtonDefaults.buttonColors(
                                            containerColor = searchOnGlass.copy(alpha = 0.22f),
                                            contentColor = searchOnGlass,
                                            disabledContainerColor = searchOnGlass.copy(alpha = 0.08f),
                                            disabledContentColor = searchOnGlass.copy(alpha = 0.45f)
                                        ) else ButtonDefaults.buttonColors()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (dec.shopKeypadEnabled && !useAndroidKeyboardForShopSearch) {
                                                ShopKeypadSearchField(
                                                    text = dec.searchTextValue.text,
                                                    placeholder = dec.placeholder,
                                                    modifier = Modifier.weight(1f),
                                                    textStyle = MaterialTheme.typography.bodyMedium,
                                                    textColor = searchOnGlass,
                                                    placeholderColor = searchHint,
                                                    onClick = { isShopKeypadVisible = true }
                                                )
                                            } else {
                                                BasicTextField(
                                                    value = dec.searchTextValue,
                                                    onValueChange = dec.onSearchTextChange,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .focusRequester(shopSearchFocusRequester),
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                        color = searchOnGlass
                                                    ),
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                                    keyboardActions = KeyboardActions(onGo = { dec.onGo() }),
                                                    decorationBox = { innerTextField ->
                                                        Box(contentAlignment = Alignment.CenterStart) {
                                                            if (dec.searchTextValue.text.isEmpty()) {
                                                                Text(
                                                                    dec.placeholder,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = searchHint
                                                                )
                                                            }
                                                            innerTextField()
                                                        }
                                                    }
                                                )
                                            }
                                            Button(
                                                onClick = { dec.onGo() },
                                                shape = MaterialTheme.shapes.extraLarge,
                                                colors = searchButtonColors,
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                            ) {
                                                Text("Go", style = MaterialTheme.typography.labelMedium)
                                            }
                                            if (dec.showParts) {
                                                Button(
                                                    onClick = { dec.onParts() },
                                                    enabled = dec.isPartsEnabled,
                                                    shape = MaterialTheme.shapes.extraLarge,
                                                    colors = searchButtonColors,
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                                ) {
                                                    Text("Parts", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            dec.onScan?.let { onScan ->
                                                FilledTonalIconButton(
                                                    onClick = onScan,
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(
                                                        SupplyScanIcon,
                                                        contentDescription = "Scan barcode",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (dec.contextLine.isNotBlank()) {
                                            Text(
                                                text = dec.contextLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = searchHint,
                                                modifier = Modifier.padding(top = 3.dp, start = 2.dp)
                                            )
                                        }
                                    }
                                    "cnc" -> lastCnc?.let { dec ->
                                        val isRenested = dec.isRenested
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            // ── Left: navigation + search ──────────────────
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                                            ) {
                                                FilledTonalIconButton(
                                                    onClick  = dec.onPrevPage,
                                                    enabled  = dec.currentPage > 1,
                                                    modifier = Modifier.size(44.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Previous sheet",
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                                TextButton(
                                                    onClick = dec.onOpenToc,
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        "Sheet ${dec.currentPage} of ${dec.totalPages}",
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                    Spacer(Modifier.width(2.dp))
                                                    Icon(
                                                        Icons.Default.UnfoldMore,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                FilledTonalIconButton(
                                                    onClick  = dec.onNextPage,
                                                    enabled  = dec.currentPage < dec.totalPages,
                                                    modifier = Modifier.size(44.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Next sheet",
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick  = dec.onOpenSearch,
                                                    enabled  = !isRenested,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Search,
                                                        contentDescription = "Search parts",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            // ── Right: action buttons ───────────────────────
                                            val isSkipped  = dec.sheetStatus == SheetStatus.SKIPPED
                                            val isComplete = dec.sheetStatus == SheetStatus.COMPLETE ||
                                                             dec.sheetStatus == SheetStatus.HAS_BAD_PARTS
                                            // Bold glass is palette-tinted: outlined buttons take the glass
                                            // contrast color, and Done becomes a solid chip of it so it can't
                                            // sink into a tint that matches primary (as search does above).
                                            val actionBold = LocalKKCThemeTokens.current.boldMode
                                            val actionOnGlass = kkcFrostedContentColor()
                                            val outlinedContent = if (actionBold) actionOnGlass else MaterialTheme.colorScheme.onSurface
                                            val doneIdleFill = if (actionBold) actionOnGlass else MaterialTheme.colorScheme.primary
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                // Red / Blue CNC file switch: stays composed here across machine
                                                // jumps, so a switch only slides its highlight.
                                                dec.cncSwitch?.let {
                                                    CncFileSwitch(spec = it, onGlass = actionOnGlass, enabled = !isRenested)
                                                }
                                                // Secondary actions: outlined until active, same height as Done.
                                                Button(
                                                    onClick = dec.onToggleRenested,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (isRenested) KKCThemeColors.statusColors.remakeBg
                                                                         else Color.Transparent,
                                                        contentColor   = if (isRenested) Color.White
                                                                         else outlinedContent
                                                    ),
                                                    border = if (isRenested) null
                                                             else androidx.compose.foundation.BorderStroke(
                                                                 1.5.dp,
                                                                 if (actionBold) actionOnGlass.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                                                             ),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    shape = MaterialTheme.shapes.extraLarge,
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(
                                                        ViewerReNestedIcon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        "Re-Nested",
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                                Button(
                                                    onClick = dec.onToggleSkip,
                                                    enabled = !isRenested,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (isSkipped) KKCThemeColors.statusColors.skipBg
                                                                         else Color.Transparent,
                                                        contentColor   = if (isSkipped) Color.White
                                                                         else outlinedContent
                                                    ),
                                                    border = if (isSkipped || isRenested) null
                                                             else androidx.compose.foundation.BorderStroke(1.5.dp, KKCThemeColors.statusColors.skipBorder),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    shape = MaterialTheme.shapes.extraLarge,
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(
                                                        ViewerSkipIcon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        if (isSkipped) "Unskip" else "Skip",
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                                // The one primary action on the sheet: biggest, filled, bold.
                                                Button(
                                                    onClick = dec.onToggleComplete,
                                                    enabled = !isRenested,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (isComplete) KKCThemeColors.statusColors.complete
                                                                         else doneIdleFill,
                                                        contentColor = if (isComplete) MaterialTheme.colorScheme.onPrimary
                                                                       else if (actionBold) contentColorFor(doneIdleFill)
                                                                       else MaterialTheme.colorScheme.onPrimary
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                                    shape = MaterialTheme.shapes.extraLarge,
                                                    modifier = Modifier
                                                        .height(52.dp)
                                                        .widthIn(min = 124.dp)
                                                ) {
                                                    Icon(
                                                        if (isComplete) ViewerDoneOnIcon
                                                        else ViewerDoneOffIcon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        "Done",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    "specialty" -> lastSpecialty?.let { dec ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Button(
                                                onClick = dec.onAddItem,
                                                shape = MaterialTheme.shapes.extraLarge,
                                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Add Item", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    "pen" -> lastPen?.let { dec ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            content = dec.content
                                        )
                                    }
                                    else -> {}
                                }
                            }
                        }
                    }

                    // ── Divider — visible when extended controls or a decoration shows.
                    // Needs the same expand/shrinkVertically as the content above it — fade
                    // alone doesn't animate this row's own height, so without it the divider's
                    // ~15dp (line + padding) footprint would pop in/out in a single frame
                    // instead of shrinking together with the rest of the panel, leaving the
                    // bar looking like it collapses in two uneven steps.
                    if (!lowEnd.animationsDisabled) {
                        AnimatedVisibility(
                            visible = showExtended || showDecorations,
                            enter   = expandVertically(NavSpringSize) + fadeIn(NavAnimEnter),
                            exit    = shrinkVertically(NavSpringSize) + fadeOut(NavAnimExit)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                color    = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    } else if (showExtended || showDecorations) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            color    = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }

                    // ── Icon row — always present; labels + size morph in place ─
                    // Stays static while decoration tabs slide above it.
                    MorphingNavIconRow(
                        destinations            = destinations,
                        currentDestination      = currentDestination,
                        isCalculatorOpen        = isCalculatorOpen,
                        supplyNotificationCount = supplyNotificationCount,
                        safetyNotificationCount = safetyNotificationCount,
                        onNavigate              = onNavigate,
                        onCalculatorClick       = onCalculatorClick,
                        onTimeclockBgEdit       = onTimeclockBgEdit,
                        iconSize                = minIconSize,
                        showLabels              = showLabels
                    )
                }
            }
            lastSearch
                ?.takeIf { it.shopKeypadEnabled && isShopKeypadVisible }
                ?.let { dec ->
                    ShopKeypadPopup(
                        hazeState = hazeState,
                        blurEnabled = !lowEnd.blurDisabled,
                        shadowsEnabled = !lowEnd.shadowsDisabled && !lowEnd.webViewBlurSuppressed,
                        onDismiss = { isShopKeypadVisible = false },
                        onKey = { key ->
                            dec.onSearchTextChange(applyShopKeypadKey(dec.searchTextValue, key))
                        },
                        onUseAndroidKeyboard = {
                            isShopKeypadVisible = false
                            useAndroidKeyboardForShopSearch = true
                        }
                    )
                }
        }
    }
}

@Composable
internal fun ShopKeypadSearchField(
    text: String,
    placeholder: String,
    modifier: Modifier,
    textStyle: TextStyle,
    textColor: Color,
    placeholderColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text.ifEmpty { placeholder },
            style = textStyle,
            color = if (text.isEmpty()) placeholderColor else textColor
        )
    }
}

private class AboveNavPopupPositionProvider(
    private val verticalGapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset(
        x = (anchorBounds.right - popupContentSize.width).coerceIn(
            0,
            (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        ),
        y = (anchorBounds.top - popupContentSize.height - verticalGapPx).coerceAtLeast(0)
    )
}

@Composable
internal fun ShopKeypadPopup(
    hazeState: HazeState?,
    blurEnabled: Boolean,
    shadowsEnabled: Boolean,
    onDismiss: () -> Unit,
    onKey: (String) -> Unit,
    onUseAndroidKeyboard: () -> Unit,
    /** True in the landscape rail: open to the LEFT of the tool card instead of above the bar. */
    besideRail: Boolean = false
) {
    val popupGapPx = with(LocalDensity.current) { 8.dp.roundToPx() }
    val popupPosition = remember(popupGapPx, besideRail) {
        if (besideRail) SideNavPopupPositionProvider(popupGapPx) else AboveNavPopupPositionProvider(popupGapPx)
    }
    val shape = remember { RoundedCornerShape(20.dp) }
    val frostedSurface = kkcFrostedBaseColor()
    val frostedTokens = LocalKKCThemeTokens.current.frosted
    val frostedModifier = if (hazeState != null && blurEnabled) {
        Modifier.hazeEffect(
            hazeState,
            style = HazeDefaults.style(
                backgroundColor = frostedSurface.copy(alpha = frostedTokens.backgroundAlpha.coerceIn(0.5f, 0.82f)),
                blurRadius = frostedTokens.blurDp.coerceAtLeast(14f).dp
            )
        )
    } else {
        Modifier.background(frostedSurface)
    }
    Popup(
        popupPositionProvider = popupPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = false
        )
    ) {
        Box(
            modifier = Modifier
                .shadow(if (shadowsEnabled) 6.dp else 0.dp, shape, clip = false)
                .clip(shape)
                .then(frostedModifier)
        ) {
            ShopKeypad(
                onKey = onKey,
                onUseAndroidKeyboard = onUseAndroidKeyboard
            )
        }
    }
}

@Composable
private fun ShopKeypad(
    onKey: (String) -> Unit,
    onUseAndroidKeyboard: () -> Unit
) {
    Column(
        modifier = Modifier.padding(8.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShopKeypadRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Button(
                        onClick = { onKey(key) },
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(if (key == "\b") "Del" else key)
                    }
                }
            }
        }
        Button(
            onClick = onUseAndroidKeyboard,
            modifier = Modifier.size(width = 160.dp, height = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Keyboard,
                contentDescription = "Open Android keyboard",
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text("Keyboard")
        }
    }
}

/**
 * Inline clock shown inside the nav bar, directly left of the Settings icon.
 * [compact] = true for the minimized/compact icon-only bar; false for the full label bar.
 * Updates every 30 seconds.
 */
@Composable
private fun NavClockItem(compact: Boolean) {
    val fmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    var timeText by remember { mutableStateOf(fmt.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            timeText = fmt.format(Date())
        }
    }
    Box(
        modifier = Modifier.padding(horizontal = if (compact) 6.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = timeText,
            style = if (compact) MaterialTheme.typography.labelMedium
                    else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Kept for compatibility — no longer used as an overlay but available if needed. */
@Composable
fun AppStatusClock(modifier: Modifier = Modifier) {
    NavClockItem(compact = false)
}

@Composable
fun TopBarClock(modifier: Modifier = Modifier) {
    // Landscape side header always shows its own big clock at the bottom of the column.
    if (LocalKKCSideHeader.current) return
    val fmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    var timeText by remember { mutableStateOf(fmt.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            timeText = fmt.format(Date())
        }
    }
    Box(
        modifier = modifier.kkcTopBarItem("clock").padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
