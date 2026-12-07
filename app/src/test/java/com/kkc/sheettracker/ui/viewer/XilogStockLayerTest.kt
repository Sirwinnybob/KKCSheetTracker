package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogShape
import com.kkc.sheettracker.data.mixservice.XilogStock
import com.kkc.sheettracker.data.mixservice.XilogStockPalette
import com.kkc.sheettracker.data.mixservice.XilogTopView
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogStockLayerTest {
    @Test fun pendingProgramRetainsSheetSizeWithoutThePreviousProgramsCuts() {
        val previous = XilogTopView(
            width = 96f,
            height = 48f,
            unit = "in",
            geometry = listOf(XilogShape.Bore(XilogPoint(3f, 4f), .25f, null)),
            warningCount = 1,
        )
        val frame = previous.withoutMachining()
        assertEquals(previous.width, frame.width)
        assertEquals(previous.height, frame.height)
        assertEquals(previous.unit, frame.unit)
        assertTrue(frame.geometry.isEmpty())
        assertEquals(0, frame.warningCount)
        assertNull(frame.stock)
    }

    @Test fun machiningOnlyReplacesTheSurfaceInCutsAndCoversEvenShallowCuts() {
        val floor = 0x926644
        assertEquals(0, xilogMachiningOverlay(floor, isCut = false, shade = .5f))
        assertEquals(0xff926644.toInt(), xilogMachiningOverlay(floor, isCut = true, shade = 1f))
        assertEquals(0xff493322.toInt(), xilogMachiningOverlay(floor, isCut = true, shade = .5f))
    }

    @Test fun exposedPlywoodUsesTheHigherContrastToneForTheMaterialFace() {
        val paleCut = xilogContrastingCutFloor(.9f)
        val darkCut = xilogContrastingCutFloor(.025f)
        assertTrue(xilogLuminance(paleCut) < .1f)
        assertTrue(xilogLuminance(darkCut) > .5f)
    }

    @Test fun onlyThroughCutsEraseTheVeneerAndRevealTheCanvas() = runBlocking {
        val palette = XilogStockPalette(0xffeeee, 0xa47842, 0x73563e24)
        val stock = XilogStock(3, 1, 1f, 1f, byteArrayOf(0, 0, 0, 32, -1, -1),
            listOf(palette, palette), emptyList(), 0)

        val veneer = stock.materialPixels(dark = false, cutFloor = 0x51341e, revealCanvas = true)
        assertArrayEquals(intArrayOf(0, 255, 0), veneer.colors.map { it ushr 24 }.toIntArray())
        assertArrayEquals(intArrayOf(0, 0, -1), veneer.cutouts)

        val plain = stock.materialPixels(dark = false, cutFloor = null, revealCanvas = true)
        assertArrayEquals(intArrayOf(255, 255, 0), plain.colors.map { it ushr 24 }.toIntArray())
        assertNull(plain.cutouts)

        val dashboard = stock.materialPixels(dark = false, cutFloor = null, revealCanvas = false)
        assertEquals(palette.through, dashboard.colors[2])
    }
}
