package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.rememberAsyncImagePainter
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.kkc.sheettracker.ui.components.icons.NavSettingsSelected
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Landscape header: a thin strip on the left edge ([SideHeaderWidth], 72dp) so the content keeps
 * nearly the whole width. Same slots as [KKCTopAppBar], stacked down the strip:
 *
 *  settings, clock, battery (always at the top)
 *  back button
 *  title (turned 90 degrees when it is wider than the strip, like a book spine)
 *  actions, one under another; wide ones (text buttons, chip rows) turned 90 degrees too
 *
 * The strip has a fixed width and fills the height, so it never changes shape when an action
 * comes or goes.
 *
 * [containerColor] null = the theme header art / tint ([sideHeaderBackground]); a screen with its own
 * colored header (e.g. the sheet viewer's status color) passes it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KKCSideHeader(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    showSystemItems: Boolean = true
) {
    val onOpenSettings = LocalOnOpenSettings.current
    val hasPendingUpdates = LocalHasPendingUpdates.current
    // Same shared-transition layers as the top bar, so route changes keep the column pinned.
    val backgroundShared = kkcTopBarShared("kkc-side-header-background", zIndex = 0f, crossfade = false)
    val contentShared = kkcTopBarShared("kkc-side-header-content", zIndex = 1f, crossfade = true)
    Box(modifier = modifier.fillMaxHeight().width(SideHeaderWidth)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(backgroundShared)
                .shadow(elevation = 3.dp, clip = false)
                .then(if (containerColor != null) Modifier.background(containerColor) else Modifier.sideHeaderBackground())
        )
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalInKKCTopBar provides true,
            LocalKKCSideHeader provides true
        ) {
            Column(
                modifier = Modifier
                    .then(contentShared)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // System items lead the strip (owner's order: settings, clock, battery).
                if (showSystemItems) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp).kkcTopBarItem("settings")) {
                        if (hasPendingUpdates) {
                            BadgedBox(badge = { Badge {} }) {
                                Icon(NavSettingsSelected, contentDescription = "Settings")
                            }
                        } else {
                            Icon(NavSettingsSelected, contentDescription = "Settings")
                        }
                    }
                    SideHeaderClock(color = contentColor)
                    BatteryIndicator(
                        modifier = Modifier.padding(top = 4.dp).kkcTopBarItem("battery"),
                        contentColor = contentColor
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        color = contentColor.copy(alpha = 0.15f)
                    )
                }
                navigationIcon()
                // Title + actions share the middle. Anything wider than the strip (a text title, a
                // "Manage code" button, a chip row) is turned 90 degrees and runs down the strip.
                // When the actions are taller than the strip (a job with many documents), the stack
                // scrolls instead of cutting off the last buttons.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp)) {
                    val viewport = constraints.maxHeight
                    SideStripStack(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        viewportHeight = viewport,
                        title = {
                            ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)) {
                                title()
                            }
                        },
                        actions = { with(StripRowScope) { actions() } }
                    )
                }
            }
        }
    }
}

/**
 * Drop-in for a screen's own material [TopAppBar] (viewers that don't use [KKCTopAppBar] because they
 * hide battery/settings or color the bar): portrait is exactly that TopAppBar; landscape renders the
 * same title/actions in a [KKCSideHeader] with the bar's colors.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KKCAdaptiveTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    centered: Boolean = false
) {
    if (LocalKKCSideHeader.current) {
        KKCSideHeader(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            containerColor = colors.containerColor.takeIf { it.alpha > 0f },
            contentColor = colors.titleContentColor
        )
    } else if (centered) {
        CenterAlignedTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = windowInsets,
            colors = colors
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = windowInsets,
            colors = colors
        )
    }
}

/** Width of a full-width item inside the header strip (strip minus its 4dp side padding). */
internal val SideStripItemWidth = SideHeaderWidth - 8.dp

/**
 * A button sized for the landscape header strip: full strip width, at least 48dp tall, an optional
 * icon over a short horizontal label (and an optional second line). Use it instead of a text button
 * that would otherwise be turned 90 degrees; pass an abbreviated [label] ("Code", "Clock in").
 */
@Composable
fun KKCStripButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    secondLine: String? = null,
    containerColor: Color = Color.Transparent,
    contentColor: Color = LocalContentColor.current,
    border: BorderStroke? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .width(SideStripItemWidth)
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(containerColor, shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        leading?.invoke()
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            style = labelStyle,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
        if (secondLine != null) {
            Text(
                text = secondLine,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/** Header text button: a plain [TextButton] in the top bar, a [KKCStripButton] in the side strip. */
@Composable
fun KKCHeaderTextButton(text: String, onClick: () -> Unit, shortText: String = text) {
    if (LocalKKCSideHeader.current) {
        KKCStripButton(label = shortText, onClick = onClick)
    } else {
        TextButton(onClick = onClick) { Text(text) }
    }
}

/** Compact clock in the strip: "1:35" over "PM". Ticks every 30 s. */
@Composable
private fun SideHeaderClock(color: Color) {
    val timeFmt = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
    val amPmFmt = remember { SimpleDateFormat("a", Locale.getDefault()) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = Date()
        }
    }
    Column(Modifier.kkcTopBarItem("clock"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = timeFmt.format(now),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
        Text(
            text = amPmFmt.format(now),
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.7f),
            maxLines = 1
        )
    }
}

/**
 * RowScope for header actions laid out by [SideStripStack] (which is not a Row): row-only
 * modifiers (weight, align) do nothing there.
 */
internal object StripRowScope : RowScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier = this
    override fun Modifier.align(alignment: Alignment.Vertical): Modifier = this
    override fun Modifier.alignBy(alignmentLine: HorizontalAlignmentLine): Modifier = this
    override fun Modifier.alignByBaseline(): Modifier = this
    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier = this
}

/**
 * Stacks the title, then each action, down the header strip. Every item is measured once at its
 * natural size; one that is wider than the strip is drawn turned 90 degrees (reads top to bottom)
 * so it runs down the strip instead of widening it. Actions get their room first; the title gets
 * what is left and ellipsizes inside that length.
 */
@Composable
internal fun SideStripStack(
    modifier: Modifier,
    title: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    /** False: report only the height used (so a parent can bottom-align the stack). */
    fillHeight: Boolean = true,
    /**
     * Visible height when the stack sits in a vertical scroller (whose constraints are unbounded):
     * items are sized against it and the stack grows past it instead of dropping items.
     */
    viewportHeight: Int? = null
) {
    Layout(contents = listOf(title, actions), modifier = modifier) { (titleMeasurables, actionMeasurables), constraints ->
        val stripW = constraints.maxWidth
        val scrolls = viewportHeight != null
        val totalH = viewportHeight ?: constraints.maxHeight
        val gap = 6.dp.roundToPx()
        // dp-to-px rounding can make an item sized for the strip a pixel wider than it.
        val tolerance = 2.dp.roundToPx()

        class Item(val placeable: Placeable, val rotated: Boolean) {
            val thickness get() = if (rotated) placeable.height else placeable.width
            val length get() = if (rotated) placeable.width else placeable.height
        }
        fun measure(m: Measurable, maxLength: Int): Item {
            val p = m.measure(Constraints(maxWidth = maxLength.coerceAtLeast(0), maxHeight = maxLength.coerceAtLeast(0)))
            // Turn only items that are wide and flat; a tall column (already vertical) never turns.
            return Item(p, rotated = p.width > stripW + tolerance && p.width > p.height)
        }

        val actionItems = actionMeasurables.map { measure(it, totalH) }.filter { it.placeable.width > 0 && it.placeable.height > 0 }
        val actionsLength = actionItems.sumOf { it.length } + gap * actionItems.size
        val titleRoom = (totalH - actionsLength).coerceAtLeast(0)
        val titleItems = titleMeasurables.map { measure(it, titleRoom) }

        val contentH = (titleItems + actionItems).sumOf { it.length + gap }.minus(gap).coerceAtLeast(0)
        val usedH = if (scrolls) contentH else contentH.coerceAtMost(totalH)
        val height = when {
            scrolls -> maxOf(contentH, if (fillHeight) totalH else 0)
            fillHeight && totalH != Constraints.Infinity -> totalH
            else -> usedH
        }
        layout(stripW, height) {
            var y = 0
            (titleItems + actionItems).forEach { item ->
                if (!scrolls && y >= totalH) return@forEach
                val x = (stripW - item.thickness) / 2
                if (item.rotated) {
                    val p = item.placeable
                    // Turn clockwise about the item's center, landing in a (height x width) slot.
                    p.placeWithLayer(
                        x = x + (p.height - p.width) / 2,
                        y = y + (p.width - p.height) / 2
                    ) { rotationZ = 90f }
                } else {
                    item.placeable.place(x, y)
                }
                y += item.length + gap
            }
        }
    }
}

/**
 * Side-column version of [headerBackground]: the theme's header art drawn "cover" (scaled to fill,
 * centered, never stretched — the art is drawn for a wide bar), else the header tint as a vertical
 * wash (tint at the top fading to surface).
 */
@Composable
fun Modifier.sideHeaderBackground(): Modifier {
    val tokens = LocalKKCThemeTokens.current
    val surface = MaterialTheme.colorScheme.surface
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = tokens.surface.headerTintAlpha).compositeOver(surface)
    val backgroundPath = tokens.header.backgroundPath
    if (backgroundPath.isNullOrBlank()) {
        return background(Brush.verticalGradient(listOf(tint, surface, tint)))
    }
    val context = LocalContext.current
    val imageLoader = remember(context) {
        ImageLoader.Builder(context).components { add(SvgDecoder.Factory()) }.build()
    }
    val painter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(context).data(File(backgroundPath)).crossfade(false).build(),
        imageLoader = imageLoader
    )
    return background(Brush.verticalGradient(listOf(tint, surface, tint)))
        .clipToBounds()
        .drawWithContent {
            val alpha = tokens.header.alpha.coerceIn(0f, 1f)
            val intrinsic = painter.intrinsicSize
            if (intrinsic.isSpecified() && intrinsic.width > 0f && intrinsic.height > 0f) {
                val wideBarArt = intrinsic.width / intrinsic.height > 2.5f
                if (wideBarArt) {
                    // Art drawn for a wide top bar: keep it a band across the top of the column
                    // (where the top bar's art used to be), width-fit, never blown up.
                    val scale = size.width / intrinsic.width * 2f
                    val drawn = Size(intrinsic.width * scale, intrinsic.height * scale)
                    translate((size.width - drawn.width) / 2f, 0f) {
                        with(painter) { draw(size = drawn, alpha = alpha) }
                    }
                } else {
                    val scale = maxOf(size.width / intrinsic.width, size.height / intrinsic.height)
                    val drawn = Size(intrinsic.width * scale, intrinsic.height * scale)
                    translate((size.width - drawn.width) / 2f, (size.height - drawn.height) / 2f) {
                        with(painter) { draw(size = drawn, alpha = alpha) }
                    }
                }
            }
            drawContent()
        }
}

private fun Size.isSpecified(): Boolean = this != Size.Unspecified && !width.isNaN() && !height.isNaN()
