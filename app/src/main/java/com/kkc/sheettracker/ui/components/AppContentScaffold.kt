package com.kkc.sheettracker.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.kkc.sheettracker.ui.effects.themeEffectsShield
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** True when the shared navbar currently shows a decoration (tool card in the landscape rail). */
@Composable
internal fun navBarHasToolCard(): Boolean {
    val deco = LocalNavBarDecoration.current
    return deco.searchDecoration != null || deco.cncDecoration != null ||
        deco.specialtyDecoration != null || deco.penDecoration != null || deco.extendedControls != null
}

/**
 * Space a screen body reserves on its right for the landscape rail (plus its tool card when the
 * screen has a navbar decoration). Always 0 in portrait.
 */
@Composable
fun appNavSidePadding(navBarVisible: Boolean = true): Dp {
    if (!LocalLandscapeChrome.current || !navBarVisible) return 0.dp
    return LandscapeRailClearance + if (navBarHasToolCard()) LandscapeToolCardClearance else 0.dp
}

/**
 * Drop-in [Scaffold] for app screens.
 *
 * Portrait: exactly a [Scaffold] with [topBar] across the top.
 *
 * Landscape: [topBar] is drawn in a full-height column on the LEFT ([LocalKKCSideHeader] = true, so
 * [KKCTopAppBar] stacks title / actions / clock-battery-settings vertically) and the body reserves
 * room on the RIGHT for the nav rail. The [Scaffold] node and the body stay in the same place in
 * the composition in both orientations, so rotating re-lays out the body but never re-creates it;
 * only the header is re-composed into its new slot.
 */
@Composable
fun AppContentScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    navBarVisible: Boolean = true,
    /** True for screens people read (sheet and assembly viewers): theme snow falls behind the body. */
    shieldThemeEffects: Boolean = false,
    content: @Composable (PaddingValues) -> Unit
) {
    val landscape = LocalLandscapeChrome.current
    val lowEnd = LocalLowEndMode.current
    val glassOn = activeKKCGlass() != null
    val sidePad by animateDpAsState(
        targetValue = appNavSidePadding(navBarVisible),
        animationSpec = if (lowEnd.animationsDisabled) snap() else spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow),
        label = "railSidePadding"
    )
    Row(modifier) {
        if (landscape) {
            // Header column: its own width (KKCTopAppBar uses SideHeaderWidth), capped so a plain
            // TopAppBar that fills width can't take the whole screen. Drawn above the body so its
            // edge shadow falls on the content.
            Box(Modifier.fillMaxHeight().widthIn(max = SideHeaderWidth).zIndex(1f)) {
                CompositionLocalProvider(LocalKKCSideHeader provides true) { topBar() }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            topBar = if (landscape) EmptyTopBar else topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            // Glass themes: the plain screen background is the glass backdrop (KKCGlassBackdrop,
            // drawn behind every screen), so it isn't painted over here.
            containerColor = if (glassOn && containerColor == MaterialTheme.colorScheme.background) Color.Transparent else containerColor,
            contentColor = contentColor,
            contentWindowInsets = contentWindowInsets
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(end = sidePad)) {
                // Empty and drawn first, so it only marks the body (below the header) for the
                // snow to fall behind; it takes no touches and draws nothing.
                if (shieldThemeEffects) Box(Modifier.fillMaxSize().padding(padding).themeEffectsShield())
                content(padding)
            }
        }
    }
}

private val EmptyTopBar: @Composable () -> Unit = {}

/**
 * For screens that stack a [KKCTopAppBar] on top of their body in a plain Column (Library, Safety,
 * Molding). Portrait: header, then [content], exactly like that Column. Landscape: the header moves
 * into the left column. [content] keeps the same place in the composition in both orientations,
 * so rotating never re-creates the body.
 */
@Composable
fun AppHeaderColumn(
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val landscape = LocalLandscapeChrome.current
    Row(modifier) {
        if (landscape) {
            Box(Modifier.fillMaxHeight().widthIn(max = SideHeaderWidth).zIndex(1f)) {
                CompositionLocalProvider(LocalKKCSideHeader provides true) { header() }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (!landscape) header()
            if (landscape) Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            content()
        }
    }
}
