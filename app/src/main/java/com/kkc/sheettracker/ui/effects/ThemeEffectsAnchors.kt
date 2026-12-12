package com.kkc.sheettracker.ui.effects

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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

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
