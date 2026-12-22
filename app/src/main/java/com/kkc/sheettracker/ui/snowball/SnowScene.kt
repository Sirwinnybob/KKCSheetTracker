package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.graphics.Color
import com.kkc.sheettracker.data.snowball.SnowballIconCode

/** Release instants and flight arcs in the same timebase as the Galaxy station. */
internal enum class SnowScene(
    val key: String,
    val tint: Color,
    val releaseMs: Int,
    val arc: Float = 0f,
) {
    Ocean("ocean", Color(0xFF54ecff), 3420),
    Hacker("hacker", Color(0xFF63ffac), 3420),
    Peppermint("peppermint", Color(0xFFff677e), 3420),
    Oregon("oregon_rain", Color(0xFFa9c9e0), 3420),
    Cruiser("lcars", Color(0xFFffcc66), 3420),
    Retro("retro", Color(0xFFc0c0ff), 3420),
    Sweater("sweater", Color(0xFFffe0d6), 3260, 20f),
    Village("silent_night", Color(0xFF98eaff), 3220),
    Moon("midnight", Color(0xFFacbaff), 3220, 47f),
    Volcano("sunset", Color(0xFFff854d), 3220, 107f),
    Sun("sunrise", Color(0xFFffd362), 3220, 10f),
    Butterfly("twilight", Color(0xFFe5a2ff), 3220, 20f),
    Palm("isle", Color(0xFF65fadc), 3220, 70f),
    Clock("daybreak", Color(0xFFffcb59), 3220),
    Plunger("red", Color(0xFFff6461), 3220, 46f);

    fun flight(ms: Long) = unit((ms - releaseMs).toFloat() / (STATION_APPROACH_MS - releaseMs))

    companion object {
        private val byKey = entries.associateBy { it.key }

        fun forLook(look: SnowballIconCode): SnowScene? =
            when {
                look.style == SnowballIconCode.TWILIGHT && look.variant == "midnight" -> Moon
                look.style == SnowballIconCode.OCEAN && look.variant == "isle" -> Palm
                else -> byKey[look.style]
            }
    }
}
