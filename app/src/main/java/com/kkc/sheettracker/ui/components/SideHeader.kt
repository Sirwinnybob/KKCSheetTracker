package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.background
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
 * Landscape header column (left side of the screen). Same slots as [KKCTopAppBar], stacked:
 *
 *  back button
 *  title (branding / screen name)
 *  actions, wrapping onto as many rows as they need (a mode switcher takes its own full-width row)
 *  ── flexible space ──
 *  clock + date, battery, settings (always at the bottom, where a glance finds them)
 *
 * The column has a fixed width ([SideHeaderWidth]) and fills the height, so a screen's header never
 * changes shape when an action comes or goes; it only re-flows the action rows.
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
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)
            ) {
                // Takes all the height above the footer (so the footer sits at the bottom); scrolls
                // only if a screen packs more actions than the column can hold.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // IconButton has its own 12dp inner padding: pull it to the text edge.
                    Box(Modifier.offset(x = (-12).dp)) { navigationIcon() }
                    Box(Modifier.padding(top = 4.dp, bottom = 16.dp)) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)) {
                            title()
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        actions()
                    }
                }
                if (showSystemItems) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
                        color = contentColor.copy(alpha = 0.15f)
                    )
                    SideHeaderClock(color = contentColor)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BatteryIndicator(
                            modifier = Modifier.offset(x = (-6).dp).kkcTopBarItem("battery"),
                            contentColor = contentColor
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp).kkcTopBarItem("settings")) {
                            if (hasPendingUpdates) {
                                BadgedBox(badge = { Badge {} }) {
                                    Icon(NavSettingsSelected, contentDescription = "Settings")
                                }
                            } else {
                                Icon(NavSettingsSelected, contentDescription = "Settings")
                            }
                        }
                    }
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

/** Big clock + date at the foot of the side header. Ticks every 30 s; only its own Text redraws. */
@Composable
private fun SideHeaderClock(color: Color) {
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = Date()
        }
    }
    Column(Modifier.kkcTopBarItem("clock")) {
        Text(
            text = timeFmt.format(now),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1
        )
        Text(
            text = dateFmt.format(now),
            style = MaterialTheme.typography.labelMedium,
            color = color.copy(alpha = 0.7f),
            maxLines = 1
        )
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
