package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.data.snowball.SnowballIconCode
import java.io.DataInputStream
import java.io.IOException

/** Frames exported by Hours-Tracker-App/tools/snow-scenes. Entry zero decorates the landed snow. */
internal object SnowScene {
    const val FRAME_MS = 50
    const val COUNT = 76
    const val DURATION = COUNT * FRAME_MS.toLong()

    fun name(look: SnowballIconCode): String? = when (look.style) {
        SnowballIconCode.TWILIGHT -> if (look.variant == "midnight") "midnight" else look.style
        SnowballIconCode.OCEAN -> if (look.variant == "isle") "isle" else look.style
        SnowballIconCode.SUNRISE, SnowballIconCode.SUNSET, SnowballIconCode.DAYBREAK,
        SnowballIconCode.RED, SnowballIconCode.HACKER, SnowballIconCode.LCARS,
        SnowballIconCode.RETRO, SnowballIconCode.SILENT_NIGHT, SnowballIconCode.SWEATER,
        SnowballIconCode.OREGON_RAIN, SnowballIconCode.PEPPERMINT -> look.style
        else -> null
    }

    fun frameAt(ms: Long): Int = (ms.coerceIn(0L, DURATION) / FRAME_MS).toInt()
}

/** A forward-only stream so a late frame skips work without caching a whole animation. */
internal class SnowSceneReader(private val input: DataInputStream) {
    private var next = -1

    fun read(index: Int): ByteArray {
        require(index in next until SnowScene.COUNT)
        while (true) {
            val length = input.readInt()
            if (length !in 1..512_000) throw IOException("Invalid scene frame length $length")
            if (next++ == index) return ByteArray(length).also { input.readFully(it) }
            var remaining = length
            while (remaining > 0) {
                val skipped = input.skipBytes(remaining)
                if (skipped == 0) throw IOException("Truncated scene")
                remaining -= skipped
            }
        }
    }
}
