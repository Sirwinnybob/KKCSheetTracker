package com.kkc.sheettracker.ui.components

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Landscape app shell ("landscape chrome"): the screen header moves into a column on the LEFT
 * ([KKCSideHeader], laid out by [AppContentScaffold]) and the bottom navbar becomes a rail on the
 * RIGHT ([LandscapeNavRail]) with its decorations (search, CNC actions, pen tools, Add Item) in a
 * tool card docked beside it. Portrait never reads any of this and stays exactly as it was.
 *
 * Chrome follows the window, never an individual pane or the keyboard's height.
 */
internal fun useLandscapeChrome(widthDp: Float, heightDp: Float): Boolean =
    widthDp.isFinite() && heightDp.isFinite() && widthDp > 0 && heightDp > 0 && widthDp > heightDp

/** True while the app shell is in its landscape layout (provided once by `AppNavigation`). */
val LocalLandscapeChrome = compositionLocalOf { false }

/**
 * True inside the left header column. [KKCTopAppBar] and header items ([TopBarClock],
 * [ModeSwitcherRow]) read it to stack vertically instead of sitting in a top bar row.
 */
val LocalKKCSideHeader = staticCompositionLocalOf { false }

/** True inside the rail's tool card, so toolbars (pen markup) can switch to a stacked layout. */
val LocalInNavRail = staticCompositionLocalOf { false }

/** Width of the left header column. */
internal val SideHeaderWidth = 224.dp

/** Width of the rail's icon column (inside the glass). */
internal val RailIconColumnWidth = 84.dp

/** Gap between the rail glass and the screen's right edge / top / bottom. */
internal val RailEdgeMargin = 10.dp

/** Width of the tool card docked left of the rail when the screen has a navbar decoration. */
internal val RailToolCardWidth = 240.dp

/** Gap between the tool card and the rail. */
internal val RailToolCardGap = 8.dp

/** Space the content reserves on its right for the bare rail (icon column + margins + breathing room). */
internal val LandscapeRailClearance: Dp = RailIconColumnWidth + RailEdgeMargin + 12.dp

/** Extra space reserved while the rail shows a tool card. */
internal val LandscapeToolCardClearance: Dp = RailToolCardWidth + RailToolCardGap

@Composable
internal fun rememberLandscapeChrome(): Boolean {
    val orientation = LocalConfiguration.current.orientation
    val size = LocalWindowInfo.current.containerSize
    return orientation == Configuration.ORIENTATION_LANDSCAPE &&
        useLandscapeChrome(size.width.toFloat(), size.height.toFloat())
}

/** Portrait keeps existing bottom clearance; landscape clears the rail structurally (side padding). */
@Composable
fun appNavBottomPadding(portrait: Dp, landscape: Dp = 16.dp): Dp =
    if (LocalLandscapeChrome.current) landscape else portrait
