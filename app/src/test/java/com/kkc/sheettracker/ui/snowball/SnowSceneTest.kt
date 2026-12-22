package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.*
import org.junit.Test

class SnowSceneTest {
    @Test
    fun nativeFlightsUseTheLiveOverlayWithoutFramePacks() {
        val overlay = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballOverlay.kt")
        val source = overlay.readText()
        assertTrue(source.contains("if (reduceMotion) null else SnowScene.forLook(hit.lookAt(0))"))
        assertTrue(source.contains("drawSceneFlight(scene, shape, t, pictures?.scene)"))
        assertTrue(source.contains("drawSceneMotif(scene, shapes.first(), grow, slidePx, sinceImpact)"))
        val main = generateSequence(overlay.parentFile) { it.parentFile }.first { it.name == "main" }
        assertFalse(main.resolve("assets/snow").walkTopDown().any { it.extension == "frames" })
    }

    private val scenes =
        mapOf(
            "orange" to "sunrise",
            "sunset" to "sunset",
            "purple" to "twilight",
            "midnight" to "midnight",
            "teal" to "isle",
            "ocean" to "ocean",
            "gold" to "daybreak",
            "red" to "red",
            "hacker" to "hacker",
            "lcars" to "lcars",
            "retro" to "retro",
            "silentnight" to "silent_night",
            "sweater" to "sweater",
            "oregonrain" to "oregon_rain",
        )

    @Test
    fun senderLookSurvivesTheWireWithoutChangingLegacyIcons() {
        for ((key, expected) in scenes) {
            val look = SnowballIconCode.forHoursTracker(key, true, 0xFF56789AL)
            val decoded = SnowballIconCode.decode(look.encode())
            assertEquals(look, decoded)
            assertEquals(expected, SnowScene.forLook(decoded)?.key)
            val legacy = SnowballIconCode.decode(look.encode().split('|').take(4).joinToString("|"))
            assertEquals(look.copy(variant = null), legacy)
        }
        assertNull(SnowScene.forLook(SnowballIconCode.Classic))
        assertNull(SnowScene.forLook(SnowballIconCode(SnowballIconCode.HOLOGRAM)))
        assertEquals(
            SnowScene.Peppermint,
            SnowScene.forLook(SnowballIconCode(SnowballIconCode.PEPPERMINT)),
        )
        assertEquals(
            SnowScene.Ocean,
            SnowScene.forLook(SnowballIconCode.decode("ocean|008877|ffffff|l|midnight")),
        )
    }

    @Test
    fun retroChangesColorAtEachWallAndFiresOnlyAtTheCorner() {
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

    @Test
    fun everySceneFiresOnceAndLandsOnTheSeededTarget() {
        assertEquals(scenes.values.toSet() + "peppermint", SnowScene.entries.map { it.key }.toSet())
        val start = Offset(47f, -86f)
        val target = Offset(-55f, 63f)
        for (scene in SnowScene.entries) {
            assertEquals(0f, scene.flight(scene.releaseMs.toLong()), 0f)
            assertEquals(1f, scene.flight(3800L), 0f)
            assertEquals(start, shotPosition(start, target, scene.flight(0), scene.arc))
            var last = 0f
            for (ms in scene.releaseMs.toLong()..3800L) {
                val u = scene.flight(ms)
                assertTrue(u >= last && u in 0f..1f)
                last = u
            }
            assertTrue(
                (shotPosition(start, target, last, scene.arc) - target).getDistance() < .001f
            )
        }
        assertEquals(3420, SnowScene.Retro.releaseMs)
        assertEquals(3260, SnowScene.Sweater.releaseMs)
        assertEquals(43.46f, mittenRelease.x, .01f)
        assertEquals(-40.64f, mittenRelease.y, .01f)
    }
}
