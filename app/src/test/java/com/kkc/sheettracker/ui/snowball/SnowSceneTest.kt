package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.data.snowball.SnowballIconCode
import com.kkc.sheettracker.testutil.SourceFiles
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class SnowSceneTest {
    private val scenes = mapOf(
        "orange" to "sunrise", "sunset" to "sunset", "purple" to "twilight",
        "midnight" to "midnight", "teal" to "isle", "ocean" to "ocean",
        "gold" to "daybreak", "red" to "red", "hacker" to "hacker",
        "lcars" to "lcars", "retro" to "retro", "silentnight" to "silent_night",
        "sweater" to "sweater", "oregonrain" to "oregon_rain"
    )
    private val assets = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowScene.kt")
        .ancestorsMain().resolve("assets/snow")

    private fun File.ancestorsMain() = generateSequence(parentFile) { it.parentFile }.first { it.name == "main" }

    @Test fun senderLookSurvivesTheWireWithoutChangingLegacyIcons() {
        for ((key, expected) in scenes) {
            val look = SnowballIconCode.forHoursTracker(key, true, 0xFF56789AL)
            val decoded = SnowballIconCode.decode(look.encode())
            assertEquals(look, decoded)
            assertEquals(expected, SnowScene.name(decoded))
            val legacy = SnowballIconCode.decode(look.encode().split('|').take(4).joinToString("|"))
            assertEquals(look.copy(variant = null), legacy)
        }
        assertNull(SnowScene.name(SnowballIconCode.Classic))
        assertNull(SnowScene.name(SnowballIconCode(SnowballIconCode.HOLOGRAM)))
        assertEquals("peppermint", SnowScene.name(SnowballIconCode(SnowballIconCode.PEPPERMINT)))
        assertEquals("ocean", SnowScene.name(SnowballIconCode.decode("ocean|008877|ffffff|l|midnight")))
    }

    @Test fun everySceneHasAnImpactAndExactlyOneCompleteFlight() {
        val expected = scenes.values.toSet() + "peppermint"
        assertEquals(expected, assets.listFiles()!!.map { it.nameWithoutExtension }.toSet())
        for (style in expected) {
            DataInputStream(assets.resolve("$style.frames").inputStream().buffered()).use { input ->
                val frames = SnowSceneReader(input)
                for (index in -1 until SnowScene.COUNT) {
                    val bytes = frames.read(index)
                    assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
                    assertEquals("WEBP", String(bytes, 8, 4, Charsets.US_ASCII))
                    assertEquals(bytes.size - 8, java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt(4))
                }
                assertEquals(-1, input.read())
            }
        }
    }

    @Test fun retroChangesColorAtEachWallAndFiresOnlyAtTheCorner() {
        val path = (0L..3420L).map(::retroBounce)
        assertEquals(listOf(0, 1, 2, 3, 4), path.map { it.color }.distinct())
        assertTrue(path.dropLast(1).none { it.x == 1f && it.y == 0f })
        val contacts = path.zipWithNext().filter { (a, b) -> a.color != b.color }.map { it.second }
        assertEquals(4, contacts.size)
        assertEquals(1f, contacts[0].x, .001f)
        assertEquals(1f, contacts[1].y, .001f)
        assertEquals(0f, contacts[2].x, .001f)
        assertEquals(RetroBounce(1f, 0f, 4), contacts.last())
    }

    @Test fun lateFramesSkipAheadAndStopAtImpact() {
        assertEquals(0, SnowScene.frameAt(0))
        assertEquals(68, SnowScene.frameAt(3420))
        assertEquals(75, SnowScene.frameAt(3799))
        assertEquals(SnowScene.COUNT, SnowScene.frameAt(3800))
        val bytes = assets.resolve("retro.frames").readBytes()
        fun reader() = SnowSceneReader(DataInputStream(ByteArrayInputStream(bytes)))
        val all = reader()
        repeat(76) { all.read(it - 1) }
        assertArrayEquals(all.read(75), reader().read(75))
        assertThrows(IOException::class.java) {
            SnowSceneReader(DataInputStream(ByteArrayInputStream(bytes.copyOf(12)))).read(2)
        }
    }
}
