package com.kkc.sheettracker.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.kkc.sheettracker.ui.components.CalculatorOverlayHost
import com.kkc.sheettracker.ui.components.CalculatorOverlayState
import com.kkc.sheettracker.ui.components.rememberCalculatorOverlayState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

internal val LocalCalculatorState = staticCompositionLocalOf<CalculatorOverlayState> {
    error("CalculatorRoot must wrap navigation")
}

// Capture the finished screen, including decorations drawn above the navigation glass.
@Composable
internal fun CalculatorRoot(content: @Composable () -> Unit) {
    val state = rememberCalculatorOverlayState()
    val open = remember(state) { derivedStateOf { state.snapshot.isOpen } }
    val haze = remember { HazeState() }
    Box(Modifier.fillMaxSize(), propagateMinConstraints = true) {
        val source = if (open.value) Modifier.hazeSource(haze) else Modifier
        Box(source, propagateMinConstraints = true) {
            CompositionLocalProvider(LocalCalculatorState provides state, content = content)
        }
        CalculatorOverlayHost(
            state = state,
            compactWidth = rememberCompactWidthClass(),
            hazeState = haze
        )
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun rememberCompactWidthClass(): Boolean {
    val activity = LocalActivity.current ?: return false
    val windowSizeClass = calculateWindowSizeClass(activity)
    return windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
}
