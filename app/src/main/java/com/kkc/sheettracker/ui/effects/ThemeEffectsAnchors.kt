package com.kkc.sheettracker.ui.effects

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/**
 * Where the top header and the bottom navbar are on screen, for the theme effects overlay: string
 * lights hang from the header's bottom edge and snow piles up on the navbar's top edge.
 *
 * Only provided while the active theme has effects (see [LocalThemeEffectsAnchors]); otherwise the
 * anchor modifiers are no-ops and add no layout callbacks.
 */
class ThemeEffectsAnchors {
    /** Bottom edge of the portrait top header, in root pixels: (left, right, y). */
    var header by mutableStateOf<EffectsRect?>(null)
        private set

    /** The portrait bottom navbar's bounds in root pixels, or null when none is showing. */
    var navBar: EffectsRect? = null
        private set

    /** Identifies the screen the navbar is showing; a change tumbles the snow pile off. */
    var navKey: Any? = null
        private set

    /**
     * Areas the snow falls behind (PDF pages, cutlists, sheet and assembly viewers), in root
     * pixels, keyed by the composable that reported each one. Snow, clumps and sparkles are not
     * drawn inside them; the header lights, the sleigh and the navbar pile are unaffected.
     */
    private val shieldMap = mutableStateMapOf<Any, EffectsRect>()

    /** Current shielded areas; reading this inside a draw block redraws when one moves. */
    val shields: Collection<EffectsRect> get() = shieldMap.values

    /**
     * True while a rain theme, or a theme with snow caps or sky stars, is running: cards
     * ([themeEffectsLedge]) then report where they are so water can gather on them, snow can cap
     * them and the stars stay off them. Off for every other theme, so cards add no layout callbacks.
     */
    var collectLedges by mutableStateOf(false)
        internal set

    /** True while the user is dragging/flinging a scrollable page; rain stops and hides until settled. */
    private val scrollGuard = RainScrollGuard()
    var scrolling by mutableStateOf(false)
        private set

    internal fun setPointerDragging(dragging: Boolean, nowMs: Long = SystemClock.uptimeMillis()) {
        val next = scrollGuard.setDragging(dragging, nowMs)
        if (scrolling != next) scrolling = next
    }

    internal fun pollScrollSettle(nowMs: Long = SystemClock.uptimeMillis()): Long {
        val rem = scrollGuard.remainingSettleMs(nowMs)
        val next = scrollGuard.isScrolling
        if (scrolling != next) scrolling = next
        return rem
    }

    internal fun resetScroll() {
        scrollGuard.reset()
        if (scrolling) scrolling = false
    }

    /**
     * Cards the rain lands on, in root pixels (not clipped by scrolling lists), keyed by the card.
     * Read by the overlay's frame loop and draw; both run on the main thread, like the reports.
     */
    private val ledgeMap = HashMap<Any, EffectsLedge>()

    val ledges: Map<Any, EffectsLedge> get() = ledgeMap

    internal fun reportLedge(owner: Any, ledge: EffectsLedge) {
        if (ledge.rect.width <= 0f || ledge.rect.height <= 0f) {
            ledgeMap.remove(owner)
            return
        }
        val prev = ledgeMap[owner]
        if (prev != null) {
            val next = scrollGuard.onLedgeMoved(
                oldLeft = prev.rect.left,
                oldTop = prev.rect.top,
                oldWidth = prev.rect.width,
                oldHeight = prev.rect.height,
                newLeft = ledge.rect.left,
                newTop = ledge.rect.top,
                newWidth = ledge.rect.width,
                newHeight = ledge.rect.height,
                minShift = 2f,
                sizeTolerance = 1.5f,
                nowMs = SystemClock.uptimeMillis()
            )
            if (scrolling != next) scrolling = next
        }
        ledgeMap[owner] = ledge
    }

    internal fun clearLedge(owner: Any) {
        ledgeMap.remove(owner)
    }

    /** The landscape side header strip's bounds in root pixels; icicles hang beside its top. */
    var sideHeader by mutableStateOf<EffectsRect?>(null)
        private set

    /** Where the guiding star sits (centre, root pixels), beside the header badge. */
    var guidingStar by mutableStateOf<EffectsRect?>(null)
        private set

    private var sideHeaderOwner: Any? = null
    private var guidingStarOwner: Any? = null

    internal fun reportSideHeader(owner: Any, rect: EffectsRect) {
        sideHeaderOwner = owner
        if (sideHeader != rect) sideHeader = rect
    }

    internal fun clearSideHeader(owner: Any) {
        if (sideHeaderOwner === owner) {
            sideHeaderOwner = null
            sideHeader = null
        }
    }

    internal fun reportGuidingStar(owner: Any, rect: EffectsRect) {
        guidingStarOwner = owner
        if (guidingStar != rect) guidingStar = rect
    }

    internal fun clearGuidingStar(owner: Any) {
        if (guidingStarOwner === owner) {
            guidingStarOwner = null
            guidingStar = null
        }
    }

    private var headerOwner: Any? = null
    private var navOwner: Any? = null

    internal fun reportShield(owner: Any, rect: EffectsRect) {
        if (rect.width <= 0f || rect.height <= 0f) {
            shieldMap.remove(owner)
        } else if (shieldMap[owner] != rect) {
            shieldMap[owner] = rect
        }
    }

    internal fun clearShield(owner: Any) {
        shieldMap.remove(owner)
    }

    internal fun reportHeader(owner: Any, rect: EffectsRect) {
        headerOwner = owner
        if (header != rect) header = rect
    }

    internal fun clearHeader(owner: Any) {
        if (headerOwner === owner) {
            headerOwner = null
            header = null
        }
    }

    internal fun reportNavBar(owner: Any, rect: EffectsRect, key: Any?) {
        navOwner = owner
        navBar = rect
        navKey = key
    }

    /** The destination can change without the bar moving, so the key is also updated on recomposition. */
    internal fun updateNavKey(owner: Any, key: Any?) {
        if (navOwner === owner) navKey = key
    }

    internal fun clearNavBar(owner: Any) {
        if (navOwner === owner) {
            navOwner = null
            navBar = null
            navKey = null
        }
    }
}

/** A card the rain lands on: its bounds and corner radius, in root pixels. */
data class EffectsLedge(val rect: EffectsRect, val cornerPx: Float)

/** Null unless the active theme has effects and they may run. */
val LocalThemeEffectsAnchors = staticCompositionLocalOf<ThemeEffectsAnchors?> { null }

/** Reports this header's bounds so string lights can hang from its bottom edge. Invisible. */
@Composable
fun Modifier.themeEffectsHeaderAnchor(): Modifier {
    val anchors = LocalThemeEffectsAnchors.current ?: return this
    val owner = remember { Any() }
    DisposableEffect(anchors) { onDispose { anchors.clearHeader(owner) } }
    return this.onGloballyPositioned { coords ->
        val b = coords.boundsInRoot()
        anchors.reportHeader(owner, EffectsRect(b.left, b.top, b.right, b.bottom))
    }
}

/** Reports the landscape side header strip's bounds so icicles can hang beside it. Invisible. */
@Composable
fun Modifier.themeEffectsSideHeaderAnchor(): Modifier {
    val anchors = LocalThemeEffectsAnchors.current ?: return this
    val owner = remember { Any() }
    DisposableEffect(anchors) { onDispose { anchors.clearSideHeader(owner) } }
    return this.onGloballyPositioned { coords ->
        val b = coords.boundsInRoot()
        anchors.reportSideHeader(owner, EffectsRect(b.left, b.top, b.right, b.bottom))
    }
}

/**
 * Reports where the guiding star sits beside the header badge, so the overlay can make it glow
 * and twinkle over the small still star drawn there. Invisible.
 */
@Composable
fun Modifier.themeEffectsGuidingStarAnchor(): Modifier {
    val anchors = LocalThemeEffectsAnchors.current ?: return this
    val owner = remember { Any() }
    DisposableEffect(anchors) { onDispose { anchors.clearGuidingStar(owner) } }
    return this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            anchors.clearGuidingStar(owner)
            return@onGloballyPositioned
        }
        val b = coords.boundsInRoot()
        anchors.reportGuidingStar(owner, EffectsRect(b.left, b.top, b.right, b.bottom))
    }
}

/**
 * Reports this navbar's bounds so snow can pile up on it; [screenKey] is the current destination,
 * so switching screens knocks the pile off. Invisible: no layout or drawing change to the bar.
 */
@Composable
fun Modifier.themeEffectsNavBarAnchor(screenKey: Any?): Modifier {
    val anchors = LocalThemeEffectsAnchors.current ?: return this
    val owner = remember { Any() }
    val currentKey by rememberUpdatedState(screenKey)
    DisposableEffect(anchors) { onDispose { anchors.clearNavBar(owner) } }
    SideEffect { anchors.updateNavKey(owner, screenKey) }
    return this.onGloballyPositioned { coords ->
        val b = coords.boundsInRoot()
        anchors.reportNavBar(owner, EffectsRect(b.left, b.top, b.right, b.bottom), currentKey)
    }
}

/**
 * Marks this element as something the snow falls behind: PDFs, cutlists, sheet viewers and other
 * content people read. Invisible and takes no touches; a no-op unless theme effects are running.
 */
@Composable
fun Modifier.themeEffectsShield(): Modifier {
    val anchors = LocalThemeEffectsAnchors.current ?: return this
    val owner = remember { Any() }
    DisposableEffect(anchors) { onDispose { anchors.clearShield(owner) } }
    return this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            anchors.clearShield(owner)
            return@onGloballyPositioned
        }
        val b = coords.boundsInRoot()
        anchors.reportShield(owner, EffectsRect(b.left, b.top, b.right, b.bottom))
    }
}

/**
 * Lets a rain theme's water gather on this card's top edge, run down its sides and drip off its
 * bottom corners, and a snow theme cap it with snow. Invisible; a no-op (no layout callback)
 * unless a theme that needs the cards ([KKCThemeEffects.needsLedges]) is running.
 * [shape] gives the corner radius the water rounds.
 */
@Composable
fun Modifier.themeEffectsLedge(shape: Shape): Modifier {
    val anchors = LocalThemeEffectsAnchors.current?.takeIf { it.collectLedges } ?: return this
    val owner = remember { Any() }
    val last = remember { FloatArray(5) { Float.NaN } }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    DisposableEffect(anchors) { onDispose { anchors.clearLedge(owner) } }
    return this.onGloballyPositioned { coords ->
        if (!coords.isAttached) {
            anchors.clearLedge(owner)
            return@onGloballyPositioned
        }
        val p = coords.positionInRoot()
        val w = coords.size.width.toFloat()
        val h = coords.size.height.toFloat()
        val corner = if (w == last[2] && h == last[3] && !last[4].isNaN()) {
            last[4]
        } else {
            val outline = shape.createOutline(Size(w, h), direction, density)
            ((outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f).also { last[4] = it }
        }
        if (abs(p.x - last[0]) < 0.5f && abs(p.y - last[1]) < 0.5f && w == last[2] && h == last[3]) {
            return@onGloballyPositioned
        }
        last[0] = p.x; last[1] = p.y; last[2] = w; last[3] = h
        anchors.reportLedge(owner, EffectsLedge(EffectsRect(p.x, p.y, p.x + w, p.y + h), corner))
    }
}
