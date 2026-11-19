package com.kkc.sheettracker.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.zIndex
import com.kkc.sheettracker.ui.theme.KKCStatusColors
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.KKCThemePalette
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.boldChipTextColor
import com.kkc.sheettracker.ui.theme.boldGradientBrush

/** Which theme color family a sliding pill (and its matching tab labels) draws from. */
enum class KKCPillAccent {
    /** The theme's brand color — bold-mode gradient, or a primary tint otherwise. */
    PRIMARY,

    /** Attention state (e.g. the hardwoods CHANGED tab) — themed status "skip" color. */
    ATTENTION
}

/** Resolved colors for one sliding-pill state. Build with [kkcPillStyle] / [rememberKKCPillStyle]. */
@Immutable
data class KKCPillStyle(
    /** Track behind the pill (the segmented control's own background). */
    val container: Color,
    val containerBorder: Color,
    /** True when [container] is a theme color rather than the plain surface — bare strips then need their own track. */
    val filledContainer: Boolean,
    val fill: Brush,
    /** Solid stand-in for [fill] for surfaces that can't take a Brush (e.g. the 3D web viewer). */
    val fillColor: Color,
    val border: Color,
    /** Label color while the pill sits under the label. */
    val selectedText: Color,
    /** Label color while the label is not selected. */
    val unselectedText: Color
)

/** Black or white, whichever has the higher WCAG contrast on [color] (crossover at relative luminance ~0.18). */
internal fun contrastOn(color: Color): Color = if (color.luminance() > 0.179f) Color.Black else Color.White

/**
 * Pure color resolution for the sliding pill so it stays unit-testable.
 *
 * Themes with a secondary color use two solid theme colors: **primary is the track, secondary is
 * the sliding pill**, with black/white labels chosen for contrast on each. Single-color themes keep
 * the neutral surface track with a translucent primary pill (selected text stays `onSurface` so it
 * remains legible on light-primary themes).
 */
fun kkcPillStyle(
    palette: KKCThemePalette,
    boldMode: Boolean,
    status: KKCStatusColors,
    onSurface: Color,
    surface: Color,
    outlineVariant: Color,
    accent: KKCPillAccent = KKCPillAccent.PRIMARY
): KKCPillStyle {
    val secondary = palette.secondary
    if (secondary != null) {
        val pillColor = if (accent == KKCPillAccent.ATTENTION) status.skip else secondary
        return KKCPillStyle(
            container = palette.primary,
            // Same color as the fill: solid two-color layouts read cleaner with no outline ring
            // (a translucent light/dark outline showed up as a stray halo on the edges).
            containerBorder = palette.primary,
            filledContainer = true,
            fill = SolidColor(pillColor),
            fillColor = pillColor,
            border = pillColor,
            selectedText = contrastOn(pillColor),
            unselectedText = contrastOn(palette.primary)
        )
    }
    val container = surface
    val containerBorder = outlineVariant.copy(alpha = 0.75f)
    return when (accent) {
        KKCPillAccent.PRIMARY -> if (boldMode) {
            KKCPillStyle(
                container = container,
                containerBorder = containerBorder,
                filledContainer = false,
                fill = boldGradientBrush(palette),
                fillColor = palette.primary,
                border = palette.primary.copy(alpha = 0.6f),
                selectedText = boldChipTextColor(palette),
                unselectedText = onSurface
            )
        } else {
            KKCPillStyle(
                container = container,
                containerBorder = containerBorder,
                filledContainer = false,
                fill = SolidColor(palette.primary.copy(alpha = 0.18f)),
                fillColor = palette.primary.copy(alpha = 0.18f),
                border = palette.primary.copy(alpha = 0.5f),
                selectedText = onSurface,
                unselectedText = onSurface
            )
        }

        KKCPillAccent.ATTENTION -> if (boldMode) {
            KKCPillStyle(
                container = container,
                containerBorder = containerBorder,
                filledContainer = false,
                fill = SolidColor(status.skip),
                fillColor = status.skip,
                border = status.skip.copy(alpha = 0.6f),
                selectedText = contrastOn(status.skip),
                unselectedText = status.skip
            )
        } else {
            KKCPillStyle(
                container = container,
                containerBorder = containerBorder,
                filledContainer = false,
                fill = SolidColor(status.skip.copy(alpha = 0.2f)),
                fillColor = status.skip.copy(alpha = 0.2f),
                border = status.skip.copy(alpha = 0.55f),
                selectedText = onSurface,
                unselectedText = status.skip
            )
        }
    }
}

@Composable
fun rememberKKCPillStyle(accent: KKCPillAccent = KKCPillAccent.PRIMARY): KKCPillStyle {
    val tokens = LocalKKCThemeTokens.current
    val dark = LocalKKCIsDarkTheme.current
    val status = KKCThemeColors.statusColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    return remember(tokens, dark, status, onSurface, surface, outlineVariant, accent) {
        kkcPillStyle(tokens.palette(dark), tokens.boldMode, status, onSurface, surface, outlineVariant, accent)
    }
}

/**
 * Low-emphasis pill colors for controls repeated down a list (one action row per item), where the
 * two-color theme's solid track/pill would turn every row into the loudest thing on screen. Same
 * shapes as [kkcPillStyle], but a neutral track and a translucent primary pill on every theme.
 */
@Composable
fun rememberKKCQuietPillStyle(): KKCPillStyle {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    return remember(primary, onSurface, surface, outlineVariant) {
        KKCPillStyle(
            container = surface,
            containerBorder = outlineVariant.copy(alpha = 0.75f),
            filledContainer = false,
            fill = SolidColor(primary.copy(alpha = 0.18f)),
            fillColor = primary.copy(alpha = 0.18f),
            border = primary.copy(alpha = 0.5f),
            selectedText = onSurface,
            unselectedText = onSurface
        )
    }
}

/** The track a sliding pill rides on. */
@Composable
fun KKCPillContainer(
    style: KKCPillStyle,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = style.container,
        border = BorderStroke(1.dp, style.containerBorder),
        shadowElevation = 3.5.dp,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Whole control bar hosting sliding tabs plus other controls (page count, fullscreen, ...). With a
 * two-color theme the entire bar becomes the primary-color track and its icons/text switch to a
 * contrasting color; otherwise it is the usual neutral surface. Tabs inside should be bare
 * ([KKCSlidingTabRow] without a track) so the bar itself is the track.
 */
@Composable
fun KKCPillBarSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 2.dp,
    neutralBorder: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable () -> Unit
) {
    val style = rememberKKCPillStyle()
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (style.filledContainer) style.container else MaterialTheme.colorScheme.surface,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, if (style.filledContainer) style.containerBorder else neutralBorder)
    ) {
        if (style.filledContainer) {
            CompositionLocalProvider(LocalContentColor provides style.unselectedText, content = content)
        } else {
            content()
        }
    }
}

/**
 * Track for a strip that already sits inside another container: themes with a filled (primary)
 * track get one, single-color themes render the strip bare on the host's own surface.
 */
@Composable
fun KKCPillTrack(
    style: KKCPillStyle,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (style.filledContainer) {
        KKCPillContainer(style = style, modifier = modifier, content = content)
    } else {
        content()
    }
}

/** Single toggle styled like the sliding control: track plus a pill that is filled while [selected]. */
@Composable
fun KKCPillToggleButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: (@Composable (Color) -> Unit)? = null,
    /** Leading icon, sized like the header pill rows so the toggle matches them. */
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val style = rememberKKCPillStyle()
    val textColor = when {
        !enabled -> style.unselectedText.copy(alpha = 0.38f)
        selected -> style.selectedText
        else -> style.unselectedText
    }
    KKCPillContainer(style = style, modifier = modifier.height(HeaderPillHeight + 4.dp)) {
        Box(modifier = Modifier.padding(2.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(HeaderPillHeight)
                    .then(if (selected && enabled) Modifier.kkcPillIndicator(style) else Modifier)
                    .clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                    .padding(horizontal = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(HeaderPillIconSize)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        maxLines = 1
                    )
                    trailingIcon?.invoke(textColor)
                }
            }
        }
    }
}

/** Pill height for the header-style rows ([KKCSlidingPillRow], [KKCPillActionRow]). */
private val HeaderPillHeight = 40.dp

/** Icon size in the header-style rows; tall enough for the station icons to read at a glance. */
private val HeaderPillIconSize = 24.dp

/** Icon size the label padding was originally tuned for. */
private val BaseIconSize = 16.dp

/**
 * Horizontal label padding for an item that shows an icon of [iconSize]: trimmed by the icon's
 * growth over [BaseIconSize] so a bigger icon never widens the item.
 */
private fun iconItemPadding(itemPadding: Dp, iconSize: Dp): Dp =
    (itemPadding - (iconSize - BaseIconSize) / 2).coerceAtLeast(0.dp)

/** The sliding pill itself — fill + outline in the resolved [style]. */
fun Modifier.kkcPillIndicator(style: KKCPillStyle): Modifier {
    val shape = RoundedCornerShape(6.dp)
    return this
        .background(brush = style.fill, shape = shape)
        .border(1.dp, style.border, shape)
}

/**
 * Last pill position (fractional item index) per sliding-row `persistKey`. Lets a pill that is
 * disposed and recreated on a selection change (a screen swapped by a `when`, like the
 * flexible-mode Dashboard) still slide from where it was instead of appearing at the new option.
 */
private val lastPillIndex = mutableMapOf<String, Float>()

data class KKCPillOption(
    val label: String,
    val isSelected: Boolean,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val icon: ImageVector? = null,
    /** Spoken description for icon-only options (empty [label]). */
    val iconDescription: String? = null
)

/**
 * Segmented control whose selection pill slides between options. This is the hardwoods doc-controls
 * (Assembly / Plans & Elevs. / View 3D) look, shared so header buttons match it and both follow the
 * active theme.
 *
 * Just the track around [KKCSlidingTabRow]: all sliding behavior (pill motion, per-letter label
 * color, stable label widths) lives there, so every slider in the app improves together.
 */
@Composable
fun KKCSlidingPillRow(
    options: List<KKCPillOption>,
    modifier: Modifier = Modifier,
    accent: KKCPillAccent = KKCPillAccent.PRIMARY,
    persistKey: String? = null,
    /** Stretch to the parent's width with equally wide segments (instead of hugging the labels). */
    fillWidth: Boolean = false
) {
    if (options.isEmpty()) return
    val style = rememberKKCPillStyle(accent)
    val widthMod = if (fillWidth) Modifier.fillMaxWidth() else Modifier.wrapContentWidth()
    val trackHeight = HeaderPillHeight + 4.dp
    KKCPillContainer(
        style = style,
        modifier = modifier.height(trackHeight).then(widthMod)
    ) {
        KKCSlidingTabRow(
            items = options.map { opt ->
                KKCTabItem(
                    label = opt.label,
                    isSelected = opt.isSelected,
                    onClick = opt.onClick,
                    accent = accent,
                    enabled = opt.enabled,
                    icon = opt.icon,
                    iconDescription = opt.iconDescription
                )
            },
            modifier = widthMod,
            scrollable = false,
            height = trackHeight,
            pillHeight = HeaderPillHeight,
            iconSize = HeaderPillIconSize,
            edgePadding = 2.dp,
            itemPadding = 10.dp,
            fillWidth = fillWidth,
            persistKey = persistKey
        )
    }
}

data class KKCTabItem(
    val label: String,
    val isSelected: Boolean,
    val onClick: () -> Unit,
    val accent: KKCPillAccent = KKCPillAccent.PRIMARY,
    val alwaysBold: Boolean = false,
    /** Red count badge after the label (0 = none). */
    val badgeCount: Int = 0,
    /**
     * Always reserve room for a two-digit badge, so the tab (and every tab after it) doesn't
     * shift when a count appears or changes.
     */
    val reserveBadge: Boolean = false,
    /** Small bell after the label (e.g. a subscribed supply category). */
    val showBell: Boolean = false,
    val enabled: Boolean = true,
    /** Fixed item width (e.g. a table column); null sizes the item to its label. */
    val width: Dp? = null,
    /** Share of the leftover strip width (e.g. a stretchy table column); overrides [width]. */
    val weight: Float? = null,
    /**
     * Content drawn flush before the label, inside the item (so the pill covers it too); gets the
     * label's current color. E.g. a table's marker-column header folded into the next column.
     */
    val prefix: (@Composable (color: Color) -> Unit)? = null,
    /** Small icon before the label, drawn in the label's current color. */
    val icon: ImageVector? = null,
    /** Spoken description for the icon; set it for icon-only items (empty [label]). */
    val iconDescription: String? = null,
    /**
     * Small second line under the label (e.g. a list's "4/10" progress). Give the strip a taller
     * `height`/`pillHeight` when used.
     */
    val sublabel: String? = null
)

/**
 * The app's one horizontal sliding-pill engine: tab strips (supply, hardwoods cutlist, ...) use it
 * directly with their own container, and [KKCSlidingPillRow] wraps it in a track. Improve sliding
 * behavior here and every slider gets it.
 *
 * - The pill glides (spring) between items, moved in layout/draw only -- no per-frame recomposition.
 * - Labels change color letter by letter as the pill's edge crosses them.
 * - Labels never shift: selection doesn't change a label's width, and a scrollable strip scrolls
 *   in proportion to the pill instead of re-centering on each selection.
 *
 * Pill and labels share one centerline, so the pill stays centered on its label at any position.
 * The pill takes the selected item's [KKCTabItem.accent].
 */
@Composable
fun KKCSlidingTabRow(
    items: List<KKCTabItem>,
    modifier: Modifier = Modifier,
    /** False when the host already scrolls horizontally (nesting two scrollers crashes). */
    scrollable: Boolean = true,
    /**
     * Live fractional tab index while the host content is being scrolled (e.g. a swiped board),
     * or null when it is at rest. While non-null the pill tracks it exactly; once it returns to
     * null the pill springs onto the selected tab.
     */
    trackingPosition: (() -> Float?)? = null,
    /** Strip height; the pill is [pillHeight] tall, centered in it. */
    height: Dp = 40.dp,
    pillHeight: Dp = 32.dp,
    /** Item icon size; label padding shrinks as it grows, so items keep their width. */
    iconSize: Dp = BaseIconSize,
    /** Space before the first and after the last item. */
    edgePadding: Dp = 4.dp,
    /** Horizontal padding inside each item, around its label. */
    itemPadding: Dp = 8.dp,
    /** Equal-width items filling the strip's width (not scrollable). */
    fillWidth: Boolean = false,
    /** Remember the pill position under this key so a recreated strip slides from where it was. */
    persistKey: String? = null,
    /** Where each label sits inside its item (start-aligned for table headers). */
    itemAlignment: Alignment = Alignment.Center,
    /** Non-selectable content before the first item (e.g. a table's marker column). */
    leading: (@Composable () -> Unit)? = null,
    /** Content after item `index` (e.g. a column resize handle). */
    separator: (@Composable (index: Int) -> Unit)? = null,
    /** Non-selectable content after the last item. */
    trailing: (@Composable () -> Unit)? = null,
    /**
     * How far the pill extends past each side of its item -- room around labels that fill their
     * item edge to edge (table columns), reaching into the gap between items.
     */
    pillOutset: Dp = 0.dp
) {
    if (items.isEmpty()) return
    val primaryStyle = rememberKKCPillStyle(KKCPillAccent.PRIMARY)
    val attentionStyle = rememberKKCPillStyle(KKCPillAccent.ATTENTION)
    fun styleFor(item: KKCTabItem) = if (item.accent == KKCPillAccent.ATTENTION) attentionStyle else primaryStyle
    val lowEnd = LocalLowEndMode.current
    val density = LocalDensity.current
    val selectedIndex = remember(items) { items.indexOfFirst { it.isSelected } }
    // Each tab's left edge and width in px, relative to the label row.
    var itemBounds by remember { mutableStateOf(mapOf<Int, Pair<Float, Float>>()) }
    val scrollState = rememberScrollState()
    var viewportPx by remember { mutableIntStateOf(0) }
    // Weighted items need a bounded width, so they rule out scrolling (like fillWidth).
    val stretches = fillWidth || items.any { it.weight != null }
    val canScroll = scrollable && !stretches
    val outsetPx = with(density) { pillOutset.toPx() }

    // The pill's position is one animated fractional tab index; its CENTER follows the tab
    // centers interpolated between the neighbouring tabs, and a spring keeps its velocity when the
    // target moves again mid-flight -- e.g. while the selection follows a scrolling board -- so it
    // stays smooth instead of restarting a fixed-length tween.
    //
    // The pill keeps its size while it travels and only grows/shrinks to the new tab's width once
    // it has settled -- i.e. once the user stops scrolling the board or tapping around.
    val position = remember { Animatable(0f) }
    val pillWidth = remember { Animatable(0f) } // px
    var seeded by remember { mutableStateOf(false) }
    // True while the host drives the pill through [trackingPosition].
    var tracking by remember { mutableStateOf(false) }
    val currentTrackingPosition by rememberUpdatedState(trackingPosition)
    val currentItemCount by rememberUpdatedState(items.size)
    if (trackingPosition != null && !lowEnd.animationsDisabled) {
        LaunchedEffect(Unit) {
            snapshotFlow { currentTrackingPosition?.invoke() }.collect { raw ->
                if (raw == null || !seeded) {
                    tracking = false
                    return@collect
                }
                val lastIndex = (currentItemCount - 1).coerceAtLeast(0)
                val p = raw.coerceIn(0f, lastIndex.toFloat())
                val lower = p.toInt().coerceIn(0, lastIndex)
                val upper = (lower + 1).coerceAtMost(lastIndex)
                val a = itemBounds[lower]?.second
                val b = itemBounds[upper]?.second
                tracking = true
                position.snapTo(p)
                // Width morphs between neighbouring tabs while following a drag.
                if (a != null && b != null) pillWidth.snapTo(a + (b - a) * (p - lower))
            }
        }
    }
    val targetWidth = if (selectedIndex >= 0) itemBounds[selectedIndex]?.second else null
    LaunchedEffect(selectedIndex, targetWidth, tracking) {
        val target = targetWidth ?: return@LaunchedEffect
        if (tracking && seeded) return@LaunchedEffect
        if (!seeded) {
            // A recreated strip starts where its predecessor's pill was and slides from there.
            val start = persistKey?.let { lastPillIndex[it] }
                ?.coerceIn(0f, items.lastIndex.toFloat())
                ?: selectedIndex.toFloat()
            position.snapTo(start)
            pillWidth.snapTo(target)
            seeded = true
        }
        persistKey?.let { lastPillIndex[it] = selectedIndex.toFloat() }
        if (lowEnd.animationsDisabled) {
            position.snapTo(selectedIndex.toFloat())
            pillWidth.snapTo(target)
        } else {
            position.animateTo(
                selectedIndex.toFloat(),
                spring(dampingRatio = 1f, stiffness = 260f)
            )
            // Only reached when this animation was not superseded by a newer selection.
            pillWidth.animateTo(target, tween(260, easing = FastOutSlowInEasing))
        }
    }

    // Pill left edge and width (px, label-row coordinates) right now, or null while hidden. Only
    // read from layout/draw/snapshotFlow lambdas: the animation then re-lays-out and redraws the
    // strip each frame without recomposing every tab, which is what made the slide stutter.
    fun pillSpan(): Pair<Float, Float>? {
        if (!seeded || selectedIndex < 0) return null
        val lastIndex = items.lastIndex
        val p = position.value.coerceIn(0f, lastIndex.toFloat())
        val lower = p.toInt().coerceIn(0, lastIndex)
        val upper = (lower + 1).coerceAtMost(lastIndex)
        val a = itemBounds[lower] ?: return null
        val b = itemBounds[upper] ?: return null
        val fraction = p - lower
        val aCenter = a.first + a.second / 2
        val center = aCenter + ((b.first + b.second / 2) - aCenter) * fraction
        val width = pillWidth.value + outsetPx * 2
        return (center - width / 2) to width
    }

    // The strip scrolls in proportion to the pill's position along it: pill at the start -> strip
    // at the start, pill at the end -> strip at the end, gliding continuously in between as the pill
    // moves (so it moves with a panned board rather than only when the pill nears an edge). The
    // pill always stays in view, and a pill that barely moves only nudges the labels.
    if (canScroll) {
        LaunchedEffect(selectedIndex, items.size) {
            snapshotFlow {
                val span = pillSpan()
                val max = scrollState.maxValue
                val first = itemBounds[0]
                val last = itemBounds[items.lastIndex]
                if (span == null || viewportPx <= 0 || max <= 0 || first == null || last == null) {
                    null
                } else {
                    // Measured from the first tab's center to the last tab's, so the end tabs
                    // are fully in view (not clipped) when the pill sits on them.
                    val firstCenter = first.first + first.second / 2
                    val lastCenter = last.first + last.second / 2
                    val center = span.first + span.second / 2
                    val t = if (lastCenter > firstCenter) (center - firstCenter) / (lastCenter - firstCenter) else 0f
                    (t.coerceIn(0f, 1f) * max).roundToInt()
                }
            }.collect { target -> if (target != null && target != scrollState.value) scrollState.scrollTo(target) }
        }
    }

    Box(
        modifier = modifier
            .height(height)
            .onSizeChanged { viewportPx = it.width }
            .then(if (canScroll) Modifier.horizontalScroll(scrollState) else Modifier)
            .padding(horizontal = edgePadding)
    ) {
        if (selectedIndex >= 0) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .layout { measurable, _ ->
                        val span = pillSpan()
                        val h = pillHeight.roundToPx()
                        val w = span?.second?.roundToInt()?.coerceAtLeast(0) ?: 0
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        // Zero width so the pill never affects the strip's own size.
                        layout(0, h) {
                            if (span != null) placeable.place(span.first.roundToInt(), 0)
                        }
                    }
                    .kkcPillIndicator(styleFor(items[selectedIndex]))
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(height)
                .then(if (stretches) Modifier.fillMaxWidth() else Modifier)
        ) {
            leading?.invoke()
            items.forEachIndexed { idx, item ->
                val style = styleFor(item)
                val onPill = if (selectedIndex >= 0) styleFor(items[selectedIndex]).selectedText else style.selectedText
                val baseColor = if (item.enabled) style.unselectedText else style.unselectedText.copy(alpha = 0.38f)
                val sizeModifier = when {
                    item.weight != null -> Modifier.weight(item.weight)
                    item.width != null -> Modifier.width(item.width)
                    fillWidth -> Modifier.weight(1f)
                    else -> Modifier
                }
                val labelPadding = Modifier.padding(
                    horizontal = if (item.icon != null) iconItemPadding(itemPadding, iconSize) else itemPadding
                )
                Box(
                    contentAlignment = itemAlignment,
                    modifier = Modifier
                        .then(sizeModifier)
                        .height(pillHeight)
                        .zIndex(1f)
                        .onGloballyPositioned { coordinates ->
                            val left = coordinates.positionInParent().x
                            val width = coordinates.size.width.toFloat()
                            itemBounds = itemBounds + (idx to (left to width))
                        }
                        .clickable(
                            enabled = item.enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { item.onClick() }
                ) {
                    KKCTabLabel(item, baseColor, iconSize, labelPadding)
                    // The same label in the on-pill color, clipped to wherever the pill is right
                    // now: each letter flips color the moment the pill's edge crosses it. The clip
                    // layer matches the item's bounds exactly (whatever the label's alignment),
                    // so item coordinates line up with the pill's.
                    Box(
                        contentAlignment = itemAlignment,
                        modifier = Modifier
                            .matchParentSize()
                            .clearAndSetSemantics { }
                            .drawWithContent {
                                val span = pillSpan() ?: return@drawWithContent
                                val bounds = itemBounds[idx] ?: return@drawWithContent
                                val left = span.first - bounds.first
                                clipRect(left = left, right = left + span.second) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    ) {
                        KKCTabLabel(item, onPill, iconSize, labelPadding)
                    }
                }
                separator?.invoke(idx)
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun KKCTabLabel(item: KKCTabItem, color: Color, iconSize: Dp, modifier: Modifier) {
    if (item.prefix != null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
            item.prefix.invoke(color)
            KKCTabLabel(item.copy(prefix = null), color, iconSize, Modifier)
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        if (item.icon != null) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.iconDescription,
                tint = color,
                modifier = Modifier.size(iconSize)
            )
        }
        if (item.label.isEmpty()) {
            // Icon-only item: no text, so no trailing gap after the icon.
        } else if (item.sublabel != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Just the label text; badge and bell still follow the column below.
                KKCTabLabel(
                    item.copy(sublabel = null, icon = null, badgeCount = 0, reserveBadge = false, showBell = false),
                    color, iconSize, Modifier
                )
                Text(
                    text = item.sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = color.copy(alpha = color.alpha * 0.8f),
                    maxLines = 1
                )
            }
        } else if (item.alwaysBold) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        } else {
            // The selected label is semibold; an invisible semibold copy holds that width for
            // every state, so selecting a tab never widens it and shifts the labels after it.
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.alpha(0f)
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = color,
                    maxLines = 1
                )
            }
        }
        if (item.reserveBadge) {
            Box(contentAlignment = Alignment.Center) {
                // Invisible two-digit badge sets the reserved width; the real one centers in it.
                androidx.compose.material3.Badge(modifier = Modifier.alpha(0f)) { Text("88") }
                if (item.badgeCount > 0) {
                    androidx.compose.material3.Badge { Text(item.badgeCount.toString()) }
                }
            }
        } else if (item.badgeCount > 0) {
            androidx.compose.material3.Badge { Text(item.badgeCount.toString()) }
        }
        if (item.showBell) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = "Subscribed",
                tint = color,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

data class KKCPillAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    /** One-word label for narrow places (landscape header strip); null = first word of [label]. */
    val shortLabel: String? = null,
    val enabled: Boolean = true
)

/**
 * [KKCPillActionRow] for the landscape header strip: the same pills stacked one per row, each an
 * icon over a one-word label, filling the strip's width. [trailingActions] follow after a gap.
 */
@Composable
fun KKCPillActionColumn(
    actions: List<KKCPillAction>,
    modifier: Modifier = Modifier,
    trailingActions: List<KKCPillAction> = emptyList(),
    style: KKCPillStyle = rememberKKCPillStyle()
) {
    if (actions.isEmpty() && trailingActions.isEmpty()) return
    val gap = 4.dp
    KKCPillContainer(style = style, modifier = modifier.width(SideHeaderWidth - 8.dp)) {
        Column(
            modifier = Modifier.padding(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            actions.forEach { KKCPillActionTile(it, style) }
            if (actions.isNotEmpty() && trailingActions.isNotEmpty()) Spacer(Modifier.height(8.dp))
            trailingActions.forEach { KKCPillActionTile(it, style) }
        }
    }
}

@Composable
private fun KKCPillActionTile(action: KKCPillAction, style: KKCPillStyle) {
    val textColor = if (action.enabled) style.selectedText else style.unselectedText.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (action.enabled) Modifier.kkcPillIndicator(style) else Modifier)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = action.enabled, onClickLabel = action.label, onClick = action.onClick)
    ) {
        if (action.icon != null) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = action.shortLabel ?: action.label.substringBefore(' '),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * A row of action buttons (open a PDF, print, ...) styled like the sliding control but with every
 * button showing the pill — nothing slides because none of them is "selected". Same theme rules as
 * the sliders: primary-colored track and secondary-colored pills on two-color themes.
 *
 * With [trailingActions] (or [fillWidth]) the row spans its full width: by default [actions] stay
 * on the left and [trailingActions] are pinned to the right. Otherwise it is only as wide as its
 * pills. By default, overflow scrolls sideways and fades at the edges. Set [wrap] to wrap each
 * group independently at its assigned edge, keeping every action visible without horizontal
 * scrolling.
 */
@Composable
fun KKCPillActionRow(
    actions: List<KKCPillAction>,
    modifier: Modifier = Modifier,
    /** A second group pushed to the right end; see the row's description. */
    trailingActions: List<KKCPillAction> = emptyList(),
    /**
     * Span the full width even while [trailingActions] is empty. Set it when the trailing group
     * loads in later (or may never appear), so the row's width and layout don't jump.
     */
    fillWidth: Boolean = false,
    style: KKCPillStyle = rememberKKCPillStyle(),
    /** Arrange action groups in a natural-height flow instead of a fixed-height scrolling strip. */
    wrap: Boolean = false
) {
    if (actions.isEmpty() && trailingActions.isEmpty()) return
    // Outer padding equals the gap between buttons so the track border reads as an even frame.
    val gap = 4.dp
    val spanWidth = fillWidth || trailingActions.isNotEmpty()
    val containerModifier = if (spanWidth) modifier.fillMaxWidth() else modifier
    if (wrap) {
        KKCPillContainer(style = style, modifier = containerModifier) {
            GroupedActionFlowRows(
                leadingActions = actions,
                trailingActions = trailingActions,
                style = style,
                gap = gap
            )
        }
    } else {
        val scroll = rememberScrollState()
        KKCPillContainer(style = style, modifier = containerModifier.height(HeaderPillHeight + gap * 2)) {
            // The container (a Surface) passes its width down as the Row's minimum width, and
            // horizontalScroll keeps that minimum, so SpaceBetween pins the two groups to the ends of
            // a full-width row; wider content scrolls instead.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .scrollEdgeFade(scroll, fade = 24.dp)
                    .horizontalScroll(scroll)
                    .padding(gap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    actions.forEach { KKCPillActionButton(it, style) }
                }
                if (trailingActions.isNotEmpty()) {
                    Spacer(Modifier.width(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        trailingActions.forEach { KKCPillActionButton(it, style) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedActionFlowRows(
    leadingActions: List<KKCPillAction>,
    trailingActions: List<KKCPillAction>,
    style: KKCPillStyle,
    gap: Dp
) {
    val groupGap = 16.dp
    Layout(
        content = {
            if (leadingActions.isNotEmpty()) {
                ActionFlowRow(leadingActions, style, gap, Alignment.Start)
            }
            if (trailingActions.isNotEmpty()) {
                ActionFlowRow(trailingActions, style, gap, Alignment.End)
            }
        },
        modifier = Modifier.padding(gap)
    ) { measurables, constraints ->
        var measurableIndex = 0
        val leadingMeasurable = if (leadingActions.isNotEmpty()) measurables[measurableIndex++] else null
        val trailingMeasurable = if (trailingActions.isNotEmpty()) measurables[measurableIndex] else null
        val leadingNaturalWidth = leadingMeasurable?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val leadingMinWidth = leadingMeasurable?.minIntrinsicWidth(Constraints.Infinity) ?: 0
        val trailingNaturalWidth = trailingMeasurable?.maxIntrinsicWidth(Constraints.Infinity) ?: 0
        val trailingMinWidth = trailingMeasurable?.minIntrinsicWidth(Constraints.Infinity) ?: 0
        val naturalWidth = leadingNaturalWidth.toLong() + trailingNaturalWidth +
            if (leadingMeasurable != null && trailingMeasurable != null) groupGap.roundToPx() else 0
        val availableWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            naturalWidth.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        val allocation = allocateActionGroupWidths(
            leadingNaturalWidth = leadingNaturalWidth,
            leadingMinWidth = leadingMinWidth,
            trailingNaturalWidth = trailingNaturalWidth,
            trailingMinWidth = trailingMinWidth,
            availableWidth = availableWidth,
            groupGap = groupGap.roundToPx()
        )
        fun measureAtWidth(measurable: androidx.compose.ui.layout.Measurable?, width: Int) =
            measurable?.measure(Constraints.fixedWidth(width).copy(maxHeight = constraints.maxHeight))

        val leading = measureAtWidth(leadingMeasurable, allocation.leadingWidth)
        val trailing = measureAtWidth(trailingMeasurable, allocation.trailingWidth)
        val contentWidth = if (allocation.stackVertically) {
            availableWidth
        } else {
            allocation.leadingWidth + allocation.trailingWidth +
                if (leadingMeasurable != null && trailingMeasurable != null) groupGap.roundToPx() else 0
        }
        val width = constraints.constrainWidth(contentWidth)
        val naturalHeight = if (allocation.stackVertically && leading != null && trailing != null) {
            leading.height + groupGap.roundToPx() + trailing.height
        } else {
            maxOf(leading?.height ?: 0, trailing?.height ?: 0)
        }
        val height = constraints.constrainHeight(naturalHeight)
        layout(width, height) {
            if (allocation.stackVertically && leading != null && trailing != null) {
                leading.placeRelative(0, 0)
                trailing.placeRelative(0, leading.height + groupGap.roundToPx())
            } else {
                leading?.placeRelative(0, 0)
                trailing?.placeRelative(width - trailing.width, 0)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionFlowRow(
    actions: List<KKCPillAction>,
    style: KKCPillStyle,
    gap: Dp,
    horizontalAlignment: Alignment.Horizontal
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(gap, horizontalAlignment),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        actions.forEach { KKCPillActionButton(it, style, preserveNaturalWidth = true) }
    }
}

/**
 * Fades a horizontally scrolling row's edges while there is more content past them, so pills
 * scrolled off-screen are hinted at. Read in the draw phase, so scrolling only redraws.
 */
private fun Modifier.scrollEdgeFade(scroll: ScrollState, fade: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val width = fade.toPx().coerceAtMost(size.width / 2f)
            if (scroll.canScrollBackward) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = 0f, endX = width),
                    topLeft = Offset.Zero,
                    size = Size(width, size.height),
                    blendMode = BlendMode.DstOut
                )
            }
            if (scroll.canScrollForward) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = size.width - width, endX = size.width),
                    topLeft = Offset(size.width - width, 0f),
                    size = Size(width, size.height),
                    blendMode = BlendMode.DstOut
                )
            }
        }

@Composable
private fun KKCPillActionButton(
    action: KKCPillAction,
    style: KKCPillStyle,
    preserveNaturalWidth: Boolean = false
) {
    val textColor = if (action.enabled) style.selectedText else style.unselectedText.copy(alpha = 0.38f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .then(if (preserveNaturalWidth) Modifier.width(IntrinsicSize.Max) else Modifier)
            .height(HeaderPillHeight)
            .then(if (action.enabled) Modifier.kkcPillIndicator(style) else Modifier)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .padding(
                horizontal = if (action.icon != null) iconItemPadding(10.dp, HeaderPillIconSize) else 10.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (action.icon != null) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(HeaderPillIconSize)
                )
            }
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Vertical variant of the sliding selector: options stacked top to bottom (text left-aligned), one
 * pill sliding up and down behind them. Rows have a fixed height, so the pill position is pure
 * arithmetic (index * pitch) and animates with Compose -- used natively over the 3D web view,
 * where animating a DOM pill inside the WebView made the whole overlay flicker.
 */
@Composable
fun KKCVerticalSlidingPillColumn(
    options: List<KKCPillOption>,
    modifier: Modifier = Modifier,
    /** Row (and pill) height; 48dp for touch-first places like the landscape side header. */
    rowHeight: Dp = 30.dp,
    /** Stretch to the parent's width instead of hugging the widest label. */
    fillWidth: Boolean = false,
    /** Draw each option's [KKCPillOption.icon] before its label. */
    showIcons: Boolean = false,
    /** Icon above a small centered label (narrow places like the landscape header strip). */
    stacked: Boolean = false
) {
    if (options.isEmpty()) return
    val style = rememberKKCPillStyle()
    val lowEnd = LocalLowEndMode.current
    val selectedIndex = remember(options) { options.indexOfFirst { it.isSelected } }
    val rowGap = 4.dp
    val labelPad = if (stacked) 2.dp else 12.dp
    // Read only inside layout/draw lambdas, so the slide doesn't recompose the column each frame
    // (same approach as [KKCSlidingTabRow]).
    val pillTop = animateDpAsState(
        targetValue = (rowHeight + rowGap) * selectedIndex.coerceAtLeast(0),
        animationSpec = if (lowEnd.animationsDisabled) snap() else spring(dampingRatio = 1f, stiffness = 260f),
        label = "verticalPillTop"
    )
    val largeRows = rowHeight >= 44.dp
    KKCPillContainer(style = style, modifier = modifier) {
        Box(modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max)).padding(4.dp)) {
            if (selectedIndex >= 0) {
                Box(
                    Modifier
                        .offset { IntOffset(0, pillTop.value.roundToPx()) }
                        .fillMaxWidth()
                        .height(rowHeight)
                        .kkcPillIndicator(style)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
                options.forEachIndexed { idx, opt ->
                    val baseColor = if (opt.enabled) style.unselectedText else style.unselectedText.copy(alpha = 0.38f)
                    Box(
                        contentAlignment = if (stacked) Alignment.Center else Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .clickable(
                                enabled = opt.enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = opt.onClick
                            )
                    ) {
                        // Constant weight: a bolder active label would widen the widest row and
                        // make the whole column (and pill) jump on every switch.
                        VerticalPillLabel(
                            opt = opt,
                            color = baseColor,
                            large = largeRows,
                            showIcon = showIcons,
                            stacked = stacked,
                            modifier = Modifier.padding(horizontal = labelPad)
                        )
                        // On-pill copy clipped to the pill: the label changes color line by line
                        // as the pill slides over it.
                        VerticalPillLabel(
                            opt = opt,
                            color = style.selectedText,
                            large = largeRows,
                            showIcon = showIcons,
                            stacked = stacked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearAndSetSemantics { }
                                .drawWithContent {
                                    if (selectedIndex < 0) return@drawWithContent
                                    val rowTop = ((rowHeight + rowGap) * idx).toPx()
                                    // This text is vertically centered in its row.
                                    val textTop = rowTop + (rowHeight.toPx() - size.height) / 2
                                    val top = pillTop.value.toPx() - textTop
                                    clipRect(top = top, bottom = top + rowHeight.toPx()) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                                .padding(horizontal = labelPad)
                        )
                    }
                }
            }
        }
    }
}

/** One vertical-pill label (optional icon + text) in [color]; same size in every state. */
@Composable
private fun VerticalPillLabel(
    opt: KKCPillOption,
    color: Color,
    large: Boolean,
    showIcon: Boolean,
    stacked: Boolean = false,
    modifier: Modifier
) {
    if (stacked) {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            opt.icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) }
            Text(
                text = opt.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
        return
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val icon = opt.icon
        if (showIcon && icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(if (large) 20.dp else 16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = opt.label,
            style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}
