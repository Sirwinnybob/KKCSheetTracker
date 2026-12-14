package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.models.SheetStatus
import com.kkc.sheettracker.ui.theme.KKCThemeColors
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.CLEAN_GLASS_THEME_IDS

private data class StatusCardColors(
    val borderColor: Color,
    val topGradientColor: Color?
)

@Composable
fun StatusBorderedCard(
    status: SheetStatus,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    useBounceClick: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    tonalElevation: Dp = 3.dp,
    leftBorderWidth: Dp = 3.dp,
    // Overrides the status-derived left border (e.g. remake/custom materials keep their own color).
    borderColorOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = KKCThemeColors.statusColors
    val baseStatusCardColors = when (status) {
        SheetStatus.NOT_STARTED -> StatusCardColors(
            borderColor = Color.Transparent,
            topGradientColor = null
        )
        SheetStatus.IN_PROGRESS -> StatusCardColors(
            borderColor = colors.inProgressBorder,
            topGradientColor = colors.inProgressBorder.copy(alpha = 0.08f)
        )
        SheetStatus.COMPLETE -> StatusCardColors(
            borderColor = colors.completeBorder.copy(alpha = 0.45f),
            topGradientColor = colors.completeBorder.copy(alpha = 0.12f)
        )
        SheetStatus.SKIPPED -> StatusCardColors(
            borderColor = colors.skipBorder,
            topGradientColor = colors.skipBorder.copy(alpha = 0.10f)
        )
        SheetStatus.HAS_BAD_PARTS -> StatusCardColors(
            borderColor = colors.bad,
            topGradientColor = colors.bad.copy(alpha = 0.12f)
        )
        SheetStatus.RE_NESTED -> StatusCardColors(
            borderColor = colors.completeBorder.copy(alpha = 0.35f),
            topGradientColor = colors.completeBorder.copy(alpha = 0.08f)
        )
    }
    val statusCardColors = if (borderColorOverride != null) {
        baseStatusCardColors.copy(borderColor = borderColorOverride)
    } else {
        baseStatusCardColors
    }

    val clickableModifier = if (onClick != null) {
        if (useBounceClick) {
            Modifier.bounceClick(onClick = onClick)
        } else {
            Modifier.clickable(onClick = onClick)
        }
    } else {
        Modifier
    }

    // Where low-end mode turns shadows off, cards get a hairline edge instead (as kkcCardDepth does).
    val shadowsDisabled = LocalLowEndMode.current.shadowsDisabled
    // Oregon Rain's and Silent Night's outer glass layer already carries the tile shadow. An inner shadow can
    // bleed into its translucent content independently of the blur's own noise layer.
    val overRainGlass = containerColor.alpha < 1f &&
        LocalKKCThemeTokens.current.id in CLEAN_GLASS_THEME_IDS && activeKKCGlass() != null
    // A cold launch may show an opaque card before the synced theme and purchase load.
    // Recreate its rendering layers when it switches to glass to discard the old elevation.
    key(overRainGlass) { Card(
        modifier = modifier
            .fillMaxWidth()
            .then(clickableModifier),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = if (shadowsDisabled || overRainGlass) {
            CardDefaults.cardElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
        } else {
            CardDefaults.cardElevation(
                defaultElevation = tonalElevation + 2.dp,
                pressedElevation = tonalElevation + 4.dp
            )
        },
        border = if (shadowsDisabled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (statusCardColors.topGradientColor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    statusCardColors.topGradientColor,
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (leftBorderWidth > 0.dp && statusCardColors.borderColor != Color.Transparent) {
                            drawRect(
                                color = statusCardColors.borderColor,
                                size = size.copy(width = leftBorderWidth.toPx())
                            )
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(),
                    content = content
                )
            }
        }
    } }
}

@Composable
fun StatusBorderedCard(
    state: ProgressState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    useBounceClick: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    tonalElevation: Dp = 3.dp,
    leftBorderWidth: Dp = 3.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val status = when (state) {
        ProgressState.NOT_STARTED -> SheetStatus.NOT_STARTED
        ProgressState.IN_PROGRESS -> SheetStatus.IN_PROGRESS
        ProgressState.COMPLETE -> SheetStatus.COMPLETE
        ProgressState.SKIPPED -> SheetStatus.SKIPPED
    }
    StatusBorderedCard(
        status = status,
        modifier = modifier,
        onClick = onClick,
        useBounceClick = useBounceClick,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = tonalElevation,
        leftBorderWidth = leftBorderWidth,
        content = content
    )
}
