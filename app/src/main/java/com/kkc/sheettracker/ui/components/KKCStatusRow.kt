package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.effects.themeEffectsLedge

/**
 * Compact (64dp) status row from the layout refresh (kkc-layout-direction skill): leading mark,
 * title with optional chips, a subtitle, a status bar, the done/total count, bad/skip chips and a
 * chevron. [done] rows go quiet (muted fill, no shadow, thinner bar) but keep their spot.
 * Used by CNC Job detail (materials) and Hardwoods job detail (cut lists).
 */
@Composable
fun KKCStatusRow(
    title: String,
    subtitle: String?,
    countText: String,
    done: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleMaxLines: Int = 1,
    bad: Int = 0,
    skipped: Int = 0,
    tintColor: Color? = null,
    leading: @Composable () -> Unit = {},
    titleChips: @Composable RowScope.() -> Unit = {},
    bar: @Composable (Modifier) -> Unit,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = KKCThemeColors.statusColors
    val surface = MaterialTheme.colorScheme.surface
    // Always opaque (composited over surface): a translucent fill under a shadow bleeds (CLAUDE.md).
    val container = when {
        tintColor != null && !done -> tintColor.copy(alpha = 0.22f).compositeOver(surface)
        done -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f).compositeOver(surface)
        else -> surface
    }
    val shape = RoundedCornerShape(14.dp)
    val shadowsOff = LocalLowEndMode.current.shadowsDisabled
    Surface(
        shape = shape,
        color = container,
        shadowElevation = if (done || shadowsOff) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (done || shadowsOff) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
                else Modifier
            )
            .themeEffectsLedge(shape)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                leading()
                Column(
                    modifier = Modifier.weight(0.46f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (done) FontWeight.SemiBold else FontWeight.Bold,
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        titleChips()
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = subtitleMaxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                bar(
                    Modifier
                        .weight(0.38f)
                        .height(if (done) 6.dp else 10.dp)
                )
                Text(
                    countText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.width(64.dp)
                )
                if (bad > 0) CountStatusChip("Bad", bad, colors.bad)
                if (skipped > 0) CountStatusChip("Skip", skipped, colors.skipBorder)
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            footer()
        }
    }
}

/**
 * One-line job summary from the layout refresh: "9 / 38 sheets complete · 29 left · 7 materials",
 * plus Bad / Skip / Renested chips only when non-zero.
 */
@Composable
fun KKCSummaryLine(
    done: Int,
    total: Int,
    unit: String,
    left: Int,
    itemsLabel: String,
    modifier: Modifier = Modifier,
    bad: Int = 0,
    skipped: Int = 0,
    renested: Int = 0,
) {
    val colors = KKCThemeColors.statusColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$done / $total", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Text(
            "$unit complete ·",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            if (left > 0) "$left left" else "all done",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "· $itemsLabel",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (bad > 0) CountStatusChip("Bad", bad, colors.bad)
        if (skipped > 0) CountStatusChip("Skip", skipped, colors.skipBorder)
        if (renested > 0) CountStatusChip("Renested", renested, colors.completeBg)
    }
}
