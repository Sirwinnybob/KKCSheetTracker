package com.kkc.sheettracker.ui.viewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Parts picked for a re-nest in Code view. The sheet preview and the part list share one instance,
 * so a part picked in either is highlighted in both.
 */
internal class XilogPartPicks {
    var parts by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** Most recently added part, so the list can scroll to one picked on the preview. */
    var latest by mutableStateOf<Int?>(null)
        private set

    /** Parts that can be picked now; the preview empties it while the assistant is working on a remake. */
    var pickable by mutableStateOf<Set<Int>>(emptySet())

    /** A plain tap changes the picks once at least one part has been held. */
    fun tapPicks(number: Int) = parts.isNotEmpty() && number in pickable

    fun toggle(number: Int) {
        if (number !in pickable) return
        val adding = number !in parts
        parts = if (adding) parts + number else parts - number
        latest = number.takeIf { adding }
    }

    fun clear() {
        parts = emptySet()
        latest = null
    }
}
