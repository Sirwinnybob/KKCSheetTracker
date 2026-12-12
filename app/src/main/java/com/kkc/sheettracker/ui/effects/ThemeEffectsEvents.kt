package com.kkc.sheettracker.ui.effects

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Moments in the app a theme's effects can celebrate. */
enum class ThemeEffectsEvent {
    /** A sheet was just marked complete (not on un-complete, skip or re-nest). */
    SHEET_COMPLETED
}

/**
 * App-wide, fire-and-forget hooks for theme effects. Screens call these and move on: nothing waits,
 * nothing fails, and with no Christmas theme active (or effects switched off) the overlay simply
 * isn't listening, so the event is dropped.
 */
object ThemeEffectsEvents {
    private val _events = MutableSharedFlow<ThemeEffectsEvent>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<ThemeEffectsEvent> = _events.asSharedFlow()

    fun sheetCompleted() {
        _events.tryEmit(ThemeEffectsEvent.SHEET_COMPLETED)
    }
}
