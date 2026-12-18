package com.kkc.sheettracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurDefaults
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** Preserve the original glass tint and reuse the style across recompositions. */
@Composable
internal fun Modifier.frostedBlur(
    state: HazeState,
    backgroundColor: Color,
    blurRadius: Dp,
    tint: Color = backgroundColor.copy(alpha = backgroundColor.alpha * 0.7f),
    noiseFactor: Float = HazeBlurDefaults.noiseFactor,
): Modifier {
    val style = remember(backgroundColor, blurRadius, tint, noiseFactor) {
        HazeBlurStyle {
            backgroundColor(backgroundColor)
            blurRadius(blurRadius)
            colorEffects(listOf(HazeColorEffect.tint(tint)))
            noiseFactor(noiseFactor)
        }
    }
    return hazeBlur(HazeInput.Sources(state), style)
}
