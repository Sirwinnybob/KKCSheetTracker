package com.kkc.sheettracker.ui.components

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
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

// Chrome stays minimal: the content is what matters. In landscape the header and the navbar move
// to the edges as thin strips and use the tall edge (vertical space) instead of width. Controls
// that are long and flat in portrait turn 90 degrees ([rotatedVertical]) and become tall.

/** Width of the left header strip. */
internal val SideHeaderWidth = 72.dp

/** Width of the rail's icon column (inside the glass). */
internal val RailIconColumnWidth = 76.dp

/** Width of the decoration column added inside the rail glass (left of the icons). */
internal val RailToolColumnWidth = 76.dp

/** Gap between the rail glass and the screen's right edge / top / bottom. */
internal val RailEdgeMargin = 6.dp

/** Space the content reserves on its right for the bare rail (icon column + margin + breathing room). */
internal val LandscapeRailClearance: Dp = RailIconColumnWidth + RailEdgeMargin + 6.dp

/** Extra space reserved while the rail shows a decoration column (column + divider). */
internal val LandscapeToolCardClearance: Dp = RailToolColumnWidth + 1.dp

/**
 * Lays its content out turned 90 degrees clockwise (reads top to bottom, like a book spine): a
 * long, flat control becomes narrow and tall. Its length is capped by the incoming max height.
 */
fun Modifier.rotatedVertical(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth
        )
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2
        ) { rotationZ = 90f }
    }
}

@Composable
internal fun rememberLandscapeChrome(): Boolean {
    val orientation = LocalConfiguration.current.orientation
    val size = LocalWindowInfo.current.containerSize
    return orientation == Configuration.ORIENTATION_LANDSCAPE &&
        useLandscapeChrome(size.width.toFloat(), size.height.toFloat())
}

/** True inside a view that hid the floating navbar, so nothing has to stay clear of it. */
internal val LocalAppNavHidden = compositionLocalOf { false }

/** Portrait keeps existing bottom clearance; landscape clears the rail structurally (side padding). */
@Composable
fun appNavBottomPadding(portrait: Dp, landscape: Dp = 16.dp): Dp =
    if (LocalLandscapeChrome.current || LocalAppNavHidden.current) landscape else portrait
