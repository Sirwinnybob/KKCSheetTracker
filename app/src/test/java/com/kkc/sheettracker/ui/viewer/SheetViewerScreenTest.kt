package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.cnc.inferSheetFiles

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.google.gson.Gson
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.data.models.Material
import com.kkc.sheettracker.data.models.MaterialMetadata
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.PageMetadata
import com.kkc.sheettracker.data.models.SheetStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.math.abs

class SheetViewerScreenTest {

    @Test
    fun sheetHeaderOmitsNotStartedAndKeepsOtherProgressBadges() {
        assertNull(sheetViewerHeaderProgressStatus(SheetStatus.NOT_STARTED))
        for (status in SheetStatus.entries.filter { it != SheetStatus.NOT_STARTED }) {
            assertEquals(status, sheetViewerHeaderProgressStatus(status))
        }
    }

    @Test
    fun codeDefaultUsesSheetUntilProgramIsAvailable() {
        assertFalse(shouldShowCncCodePreview(defaultToCode = false, codeAvailable = true, manualSelection = null))
        assertFalse(shouldShowCncCodePreview(defaultToCode = true, codeAvailable = false, manualSelection = null))
        assertTrue(shouldShowCncCodePreview(defaultToCode = true, codeAvailable = true, manualSelection = null))
    }

    @Test
    fun manualViewSelectionOverridesTheDefaultForTheOpenMaterial() {
        assertFalse(shouldShowCncCodePreview(defaultToCode = true, codeAvailable = true, manualSelection = false))
        assertTrue(shouldShowCncCodePreview(defaultToCode = false, codeAvailable = true, manualSelection = true))
        assertTrue(shouldShowCncCodePreview(defaultToCode = false, codeAvailable = false, manualSelection = true))
    }

    @Test fun nearStandardSheetImagesSnapToStandardAspectSoTheSplitDoesNotMove() {
        // CNC sheet diagrams (5100 x 2562) and slightly cropped variants all hold one height.
        assertEquals(STANDARD_SHEET_ASPECT_RATIO, sheetSplitAspectRatio(5100, 2562)!!, 0f)
        assertEquals(STANDARD_SHEET_ASPECT_RATIO, sheetSplitAspectRatio(5000, 2562)!!, 0f)
        assertEquals(STANDARD_SHEET_ASPECT_RATIO, sheetSplitAspectRatio(420, 210)!!, 0f)
        // Genuinely different images (full PDF page, odd sheet size) keep their own ratio.
        assertEquals(792f / 612f, sheetSplitAspectRatio(792, 612)!!, 0.0001f)
        assertEquals(2.5f, sheetSplitAspectRatio(500, 200)!!, 0.0001f)
        assertNull(sheetSplitAspectRatio(100, 0))
    }

    @Test fun explicitCncOpenBeatsSavedPositionAndContinuationResolvesToHead() {
        val material = Material("m.pdf", "m", 11, metadata = MaterialMetadata(pages = listOf(
            PageMetadata(pageNumber = 10), PageMetadata(pageNumber = 11, isPartListContinuation = true, continuationHeadPage = 10))))
        assertEquals(10, resolveSheetViewerRequestedPage(material, (1..10).toList(), 6, 11, false, true))
        assertEquals(6, resolveSheetViewerRequestedPage(material, (1..10).toList(), 6, 11, false))
    }

    private val preFinishedMaterial = Material(
        pdfFilename = "684 - 19mm Pre_Finished.pdf",
        materialName = "19mm Pre-Finished",
        pageCount = 8
    )

    @Test
    fun requestedPage_restoresSavedSheetInActiveMix() {
        assertEquals(6, resolveSheetViewerRequestedPage(
            preFinishedMaterial, listOf(3, 6, 1), localTouchPage = 6, startPage = 3, isMixScoped = true
        ))
    }

    @Test
    fun requestedPage_keepsMixStartWhenSavedSheetIsOutsideMix() {
        assertEquals(3, resolveSheetViewerRequestedPage(
            preFinishedMaterial, listOf(3, 6, 1), localTouchPage = 8, startPage = 3, isMixScoped = true
        ))
    }

    @Test
    fun requestedPage_usesStartWhenNoSheetHasBeenSaved() {
        assertEquals(3, resolveSheetViewerRequestedPage(
            preFinishedMaterial, listOf(3, 6, 1), localTouchPage = null, startPage = 3, isMixScoped = true
        ))
    }

    @Test
    fun requestedPage_preservesUnscopedMaterialResume() {
        assertEquals(6, resolveSheetViewerRequestedPage(
            preFinishedMaterial, (1..8).toList(), localTouchPage = 6, startPage = 1, isMixScoped = false
        ))
    }

    @Test
    fun requestedPage_resolvesSavedContinuationToVisibleMixSheet() {
        val material = preFinishedMaterial.copy(metadata = MaterialMetadata(pages = listOf(
            PageMetadata(pageNumber = 6),
            PageMetadata(pageNumber = 7, isPartListContinuation = true, continuationHeadPage = 6)
        )))
        assertEquals(6, resolveSheetViewerRequestedPage(
            material, listOf(3, 6, 1), localTouchPage = 7, startPage = 3, isMixScoped = true
        ))
    }

    @Test
    fun requestedPage_doesNotResumeIntoEmptyMix() {
        assertEquals(3, resolveSheetViewerRequestedPage(
            preFinishedMaterial, emptyList(), localTouchPage = 6, startPage = 3, isMixScoped = true
        ))
    }

    @Test
    fun shouldInvertCncSheetBitmap_matchesTimeoutAndDarkSheetRules() {
        assertTrue(shouldInvertCncSheetBitmap(IdlePhase.DIMMED, false, true))
        assertTrue(shouldInvertCncSheetBitmap(IdlePhase.SYNC_PAUSED, false, true))
        assertTrue(shouldInvertCncSheetBitmap(IdlePhase.ACTIVE, true, false))
        assertFalse(shouldInvertCncSheetBitmap(IdlePhase.ACTIVE, true, true))
        assertFalse(shouldInvertCncSheetBitmap(IdlePhase.ACTIVE, false, false))
    }

    @Test
    fun standardSheetsUseLightColorsEvenWhenTheAppIsDark() {
        assertFalse(shouldUseDarkCncSheetColors(isDarkTheme = true, useStandardSheets = true))
        assertTrue(shouldUseDarkCncSheetColors(isDarkTheme = true, useStandardSheets = false))
        assertFalse(shouldUseDarkCncSheetColors(isDarkTheme = false, useStandardSheets = true))
        assertFalse(shouldUseDarkCncSheetColors(isDarkTheme = false, useStandardSheets = false))
    }

    @Test
    fun sheetRenderQuality_usesHalfScaleForAdjacentAndFullScaleForCurrent() {
        assertEquals(0.5f, SheetRenderQuality.ADJACENT.scale, 0.0001f)
        assertEquals(1f, SheetRenderQuality.CURRENT.scale, 0.0001f)
        assertEquals(SheetDiagramSource.SIDECAR_THUMBNAIL, SheetRenderQuality.ADJACENT.diagramSource)
        assertEquals(SheetDiagramSource.FULL_EMBEDDED_IMAGE, SheetRenderQuality.CURRENT.diagramSource)
    }

    @Test
    fun diagramDecodeSubsampling_keepsLongEdgeWithinDisplayBudget() {
        // Field CNC diagrams are 5100 x ~2560 JPEGs (~52 MB decoded at full size).
        assertEquals(2, diagramDecodeSubsampling(5100, 2562))
        assertEquals(1, diagramDecodeSubsampling(DIAGRAM_MAX_EDGE_PX, 1200))
        assertEquals(1, diagramDecodeSubsampling(1200, 800))
        assertEquals(2, diagramDecodeSubsampling(1200, DIAGRAM_MAX_EDGE_PX + 1))
        assertEquals(4, diagramDecodeSubsampling(DIAGRAM_MAX_EDGE_PX * 3 + 1, 100))
    }

    @Test
    fun sidecarDiagramSourceScale_mapsOcrImagePixelsOntoDecodedBitmap() {
        assertEquals(1f, sidecarDiagramSourceScale(bitmapWidth = 2450, ocrImageWidth = 2450), 0.0001f)
        assertEquals(0.5f, sidecarDiagramSourceScale(bitmapWidth = 2550, ocrImageWidth = 5100), 0.0001f)
        // No OCR yet (or a malformed width): boxes are absent or unknowable, keep 1:1.
        assertEquals(1f, sidecarDiagramSourceScale(bitmapWidth = 2450, ocrImageWidth = null), 0.0001f)
        assertEquals(1f, sidecarDiagramSourceScale(bitmapWidth = 2450, ocrImageWidth = 0), 0.0001f)
    }

    @Test
    fun diagramDecodeSubsampling_toleratesDegenerateSizes() {
        assertEquals(1, diagramDecodeSubsampling(0, 0))
        assertEquals(1, diagramDecodeSubsampling(-5, 10))
    }

    @Test
    fun effectiveDiagramSource_prewarmsFullSidecarDiagramOnlyWhenSplitterWroteOne() {
        val path = ".metadata/.thumbs/684 - 19mm_p001.diagram.png"
        assertEquals(SheetDiagramSource.SIDECAR_DIAGRAM, effectiveDiagramSource(SheetRenderQuality.ADJACENT, path))
        // Older jobs: full quality would mean a PdfBox parse per prewarmed page, keep the thumbnail.
        assertEquals(SheetDiagramSource.SIDECAR_THUMBNAIL, effectiveDiagramSource(SheetRenderQuality.ADJACENT, null))
        assertEquals(SheetDiagramSource.SIDECAR_THUMBNAIL, effectiveDiagramSource(SheetRenderQuality.ADJACENT, " "))
        assertEquals(SheetDiagramSource.SIDECAR_DIAGRAM, effectiveDiagramSource(SheetRenderQuality.CURRENT, path))
        assertEquals(SheetDiagramSource.FULL_EMBEDDED_IMAGE, effectiveDiagramSource(SheetRenderQuality.CURRENT, null))
    }

    @Test
    fun cachedAdjacentRender_isPromotedWhenPageBecomesCurrent() {
        assertFalse(isRenderQualitySufficient(0.5f, SheetRenderQuality.CURRENT))
        assertTrue(isRenderQualitySufficient(1f, SheetRenderQuality.CURRENT))
        assertTrue(isRenderQualitySufficient(1f, SheetRenderQuality.ADJACENT))
    }

    @Test
    fun resolveSheetDisplayBitmap_neverFallsBackToFullPageInDiagramMode() {
        val fullPage = mock<Bitmap>()
        val diagram = mock<Bitmap>()

        assertEquals(diagram, resolveSheetDisplayBitmap(false, fullPage, diagram))
        assertNull(resolveSheetDisplayBitmap(false, fullPage, null))
        assertEquals(fullPage, resolveSheetDisplayBitmap(true, fullPage, diagram))
    }

    private fun screenPositionOf(
        contentX: Float,
        contentY: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
        viewSize: IntSize
    ): Offset {
        val centerX = viewSize.width / 2f
        val centerY = viewSize.height / 2f
        return Offset(
            centerX + zoom * (contentX - centerX) + panX,
            centerY + zoom * (contentY - centerY) + panY
        )
    }

    @Test
    fun computeAnchoredZoomPan_keepsContentUnderPinchCentroidFixed() {
        val viewSize = IntSize(width = 1000, height = 800)
        val centroid = Offset(200f, 150f) // far from the view center (500, 400)
        val zoom = 1f
        val panX = 0f
        val panY = 0f

        // The content point currently sitting under the fingers, before this zoom step.
        val centerX = viewSize.width / 2f
        val centerY = viewSize.height / 2f
        val contentUnderFinger = Offset(
            centerX + (centroid.x - centerX - panX) / zoom,
            centerY + (centroid.y - centerY - panY) / zoom
        )

        val result = computeAnchoredZoomPan(
            zoom = zoom,
            panX = panX,
            panY = panY,
            zoomChange = 1.5f,
            panChange = Offset.Zero,
            centroid = centroid,
            viewSize = viewSize,
            minZoom = 1f,
            maxZoom = 5f
        )

        val screenPositionAfter = screenPositionOf(
            contentUnderFinger.x, contentUnderFinger.y, result.zoom, result.panX, result.panY, viewSize
        )

        // Fingers didn't move (panChange = 0), so the same content point must still
        // appear under the centroid -- not drift toward the view's center.
        assertTrue(abs(screenPositionAfter.x - centroid.x) < 0.01f)
        assertTrue(abs(screenPositionAfter.y - centroid.y) < 0.01f)
    }

    @Test
    fun computeAnchoredZoomPan_isUnaffectedWhenNotZooming() {
        // Pure single-finger pan (zoomChange = 1) must behave exactly like before:
        // pan accumulates the finger delta with no anchor correction applied.
        val result = computeAnchoredZoomPan(
            zoom = 2f,
            panX = 10f,
            panY = -5f,
            zoomChange = 1f,
            panChange = Offset(7f, 3f),
            centroid = Offset(123f, 456f),
            viewSize = IntSize(1000, 800),
            minZoom = 1f,
            maxZoom = 5f
        )

        assertEquals(2f, result.zoom, 0.0001f)
        assertEquals(17f, result.panX, 0.0001f)
        assertEquals(-2f, result.panY, 0.0001f)
    }

    @Test
    fun computeAnchoredZoomPan_remainsCorrectWhenClampedAtMaxZoom() {
        val viewSize = IntSize(width = 1000, height = 800)
        val centroid = Offset(900f, 700f)
        val zoom = 4.9f

        val centerX = viewSize.width / 2f
        val centerY = viewSize.height / 2f
        val contentUnderFinger = Offset(
            centerX + (centroid.x - centerX) / zoom,
            centerY + (centroid.y - centerY) / zoom
        )

        val result = computeAnchoredZoomPan(
            zoom = zoom,
            panX = 0f,
            panY = 0f,
            zoomChange = 2f, // would overshoot maxZoom = 5
            panChange = Offset.Zero,
            centroid = centroid,
            viewSize = viewSize,
            minZoom = 1f,
            maxZoom = 5f
        )

        assertEquals(5f, result.zoom, 0.0001f)

        val screenPositionAfter = screenPositionOf(
            contentUnderFinger.x, contentUnderFinger.y, result.zoom, result.panX, result.panY, viewSize
        )
        assertTrue(abs(screenPositionAfter.x - centroid.x) < 0.01f)
        assertTrue(abs(screenPositionAfter.y - centroid.y) < 0.01f)
    }

    @Test
    fun shouldShowPenMarkupOverlay_requiresOnlyPenMode() {
        assertFalse(shouldShowPenMarkupOverlay(showFullPdfPage = false, penModeEnabled = false))
        assertTrue(shouldShowPenMarkupOverlay(showFullPdfPage = false, penModeEnabled = true))
        assertFalse(shouldShowPenMarkupOverlay(showFullPdfPage = true, penModeEnabled = false))
        assertTrue(shouldShowPenMarkupOverlay(showFullPdfPage = true, penModeEnabled = true))
    }

    @Test
    fun resolveSheetViewerMarkupStoreConfig_returnsNullWhenPrefsMissing() {
        assertNull(resolveSheetViewerMarkupStoreConfig(basePath = null, tabletId = "tablet-1"))
        assertNull(resolveSheetViewerMarkupStoreConfig(basePath = "C:/Jobs", tabletId = null))
        assertNull(resolveSheetViewerMarkupStoreConfig(basePath = "   ", tabletId = "tablet-1"))
        assertNull(resolveSheetViewerMarkupStoreConfig(basePath = "C:/Jobs", tabletId = "   "))
    }

    @Test
    fun resolveSheetViewerMarkupStoreConfig_trimsAndReturnsConfig() {
        val config = resolveSheetViewerMarkupStoreConfig(
            basePath = " C:/Jobs/Base ",
            tabletId = " tablet-7 "
        )

        assertNotNull(config)
        assertEquals("C:/Jobs/Base", config?.basePath)
        assertEquals("tablet-7", config?.tabletId)
    }

    @Test
    fun cncSheetViewerUiVisible_alwaysKeepsControlsVisible() {
        assertTrue(cncSheetViewerUiVisible())
    }

    @Test
    fun cncSheetViewerTitle_putsJobNumberBeforeMaterialName() {
        assertEquals("12345 - Maple", cncSheetViewerTitle("12345", "Maple"))
    }

    @Test
    fun cncSheetViewerTitle_fallsBackToMaterialWhenJobNumberMissing() {
        assertEquals("Maple", cncSheetViewerTitle(null, "Maple"))
        assertEquals("Maple", cncSheetViewerTitle("   ", "Maple"))
    }

    @Test
    fun partMarkers_returnsIndependentRotationAndBandingMarkers() {
        assertEquals(emptyList<PartMarker>(), partMarkers(rotated = false, banding = null))
        assertEquals(listOf(PartMarker.Rotation), partMarkers(rotated = true, banding = null))
        assertEquals(listOf(PartMarker.Banding), partMarkers(rotated = false, banding = "2WD2LD"))
        assertEquals(listOf(PartMarker.Rotation, PartMarker.Banding), partMarkers(rotated = true, banding = "2WD2LD"))
        assertEquals(emptyList<PartMarker>(), partMarkers(rotated = false, banding = "   "))
    }

    @Test
    fun resolveCncSidecarFile_returnsNullForBlankPath() {
        val pdfFile = File("C:/Ready Jobs/597b - TEST JOB/CNC/597b - Material.pdf")

        assertNull(resolveCncSidecarFile(pdfFile, null))
        assertNull(resolveCncSidecarFile(pdfFile, "   "))
    }

    @Test
    fun resolveCncSidecarFile_resolvesRelativePathFromPdfParent() {
        val pdfFile = File("C:/Ready Jobs/597b - TEST JOB/CNC/597b - Material.pdf")

        val resolved = resolveCncSidecarFile(
            pdfFile,
            ".metadata/parts/597b - Material_p001_part001.jpeg"
        )

        assertEquals(
            File("C:/Ready Jobs/597b - TEST JOB/CNC/.metadata/parts/597b - Material_p001_part001.jpeg"),
            resolved
        )
    }

    @Test
    fun resolveCncSidecarFile_keepsAbsolutePath() {
        val pdfFile = File("C:/Ready Jobs/597b - TEST JOB/CNC/597b - Material.pdf")
        // Absolute on whatever OS runs the test ("D:/..." is only absolute on Windows, so it
        // failed on Linux CI and cloud sessions while passing on the Windows dev machine).
        val absolute = File(System.getProperty("java.io.tmpdir"), "cache/part.png").absoluteFile

        assertEquals(absolute, resolveCncSidecarFile(pdfFile, absolute.path))
    }

    @Test
    fun shouldRecycleRenderedPageBitmap_falseWhenBitmapIsNull() {
        assertFalse(shouldRecycleRenderedPageBitmap(bitmap = null, wasDisplayed = false))
    }

    @Test
    fun shouldRecycleRenderedPageBitmap_falseOnceBitmapReachedCompose() {
        val bitmap = mock<Bitmap>()
        whenever(bitmap.isRecycled).thenReturn(false)

        assertFalse(shouldRecycleRenderedPageBitmap(bitmap = bitmap, wasDisplayed = true))
    }

    @Test
    fun shouldRecycleRenderedPageBitmap_falseWhenAlreadyRecycled() {
        val bitmap = mock<Bitmap>()
        whenever(bitmap.isRecycled).thenReturn(true)

        assertFalse(shouldRecycleRenderedPageBitmap(bitmap = bitmap, wasDisplayed = false))
    }

    @Test
    fun shouldRecycleRenderedPageBitmap_trueWhenNeverDisplayedAndNotRecycled() {
        val bitmap = mock<Bitmap>()
        whenever(bitmap.isRecycled).thenReturn(false)

        assertTrue(shouldRecycleRenderedPageBitmap(bitmap = bitmap, wasDisplayed = false))
    }

    private fun box(left: Int, top: Int, right: Int, bottom: Int) = OcrBoxMetadata(left, top, right, bottom)

    private fun outline(left: Int, top: Int, right: Int, bottom: Int) =
        DiagramPartOutline(box(left, top, right, bottom))

    private val labels = mapOf(
        1 to listOf(box(100, 100, 130, 120)),
        2 to listOf(box(400, 100, 430, 120))
    )

    @Test
    fun partBoxes_parsedByGsonPerPartWithOneBoxPerSheetView() {
        val page = Gson().fromJson(
            """{"ocrSource":"cv_placement","ocrBoxes":{"7":[{"left":1,"top":2,"right":3,"bottom":4}]},
               "partBoxes":{"7":[{"left":10,"top":20,"right":300,"bottom":200},{"left":10,"top":220,"right":300,"bottom":400}]}}""",
            PageMetadata::class.java
        )

        assertEquals(listOf(box(10, 20, 300, 200), box(10, 220, 300, 400)), page.partBoxes?.get("7"))
        assertEquals(mapOf(7 to listOf(outline(10, 20, 300, 200), outline(10, 220, 300, 400))), page.toSidecarPartOutlines())
    }

    @Test
    fun partBoxes_absentInOlderSidecarsLeavesLabelBoxesUntouched() {
        val page = Gson().fromJson(
            """{"ocrBoxes":{"7":[{"left":1,"top":2,"right":3,"bottom":4}]}}""",
            PageMetadata::class.java
        )

        assertNull(page.partBoxes)
        assertTrue(page.toSidecarPartOutlines().isEmpty())
        assertTrue(null.toSidecarPartOutlines().isEmpty())
        assertEquals(mapOf(7 to listOf(box(1, 2, 3, 4))), page.toSidecarDiagramBounds())
    }

    @Test
    fun partOutlines_dropNonNumericKeysAndDegenerateBoxes() {
        val page = PageMetadata(
            partBoxes = mapOf(
                "3" to listOf(box(0, 0, 50, 50), box(0, 0, 0, 50), box(60, 60, 120, 120), box(200, 200, 260, 260)),
                "x" to listOf(box(0, 0, 50, 50)),
                "4" to listOf(box(10, 10, 10, 10))
            )
        )

        assertEquals(mapOf(3 to listOf(outline(0, 0, 50, 50), outline(60, 60, 120, 120))), page.toSidecarPartOutlines())
    }

    @Test
    fun hitSidecarPart_tapAnywhereInsideOutlineSelectsPart() {
        val outlines = mapOf(
            1 to listOf(outline(100, 100, 400, 300)),
            2 to listOf(outline(500, 100, 800, 300), outline(500, 400, 800, 600))
        )

        // Far from the label, but inside the outline.
        assertEquals(1, hitSidecarPart(390f, 290f, outlines, labels, zoom = 1f))
        // Second view of a double-sided part.
        assertEquals(2, hitSidecarPart(700f, 550f, outlines, labels, zoom = 1f))
        // Edges count as inside.
        assertEquals(1, hitSidecarPart(100f, 100f, outlines, labels, zoom = 1f))
    }

    @Test
    fun hitSidecarPart_overlappingOutlinesPreferSmallestArea() {
        val outlines = mapOf(
            1 to listOf(outline(0, 0, 1000, 1000)),
            2 to listOf(outline(200, 200, 300, 300))
        )

        assertEquals(2, hitSidecarPart(250f, 250f, outlines, emptyMap(), zoom = 1f))
        assertEquals(1, hitSidecarPart(600f, 600f, outlines, emptyMap(), zoom = 1f))
    }

    @Test
    fun hitSidecarPart_fallsBackToNearestLabelWithoutOutlines() {
        assertEquals(1, hitSidecarPart(150f, 110f, emptyMap(), labels, zoom = 1f))
        assertEquals(2, hitSidecarPart(400f, 190f, emptyMap(), labels, zoom = 1f))
        // Beyond 90px of every label.
        assertNull(hitSidecarPart(260f, 400f, emptyMap(), labels, zoom = 1f))
    }

    @Test
    fun hitSidecarPart_fallsBackToLabelWhenTapIsOutsideEveryOutline() {
        val outlines = mapOf(1 to listOf(outline(0, 0, 90, 90)))

        assertEquals(2, hitSidecarPart(440f, 150f, outlines, labels, zoom = 1f))
        assertNull(hitSidecarPart(900f, 900f, outlines, labels, zoom = 1f))
    }

    @Test
    fun isListItemFullyVisible_requiresWholeRowInsideViewport() {
        assertTrue(isListItemFullyVisible(itemOffset = 100, itemSize = 60, viewportStart = 0, viewportEnd = 500))
        assertTrue(isListItemFullyVisible(itemOffset = 0, itemSize = 60, viewportStart = 0, viewportEnd = 60))
        // Clipped by the top edge, clipped by the bottom edge.
        assertFalse(isListItemFullyVisible(itemOffset = -10, itemSize = 60, viewportStart = 0, viewportEnd = 500))
        assertFalse(isListItemFullyVisible(itemOffset = 460, itemSize = 60, viewportStart = 0, viewportEnd = 500))
    }

    @Test
    fun hitSidecarPart_labelRadiusShrinksWithZoom() {
        // 60px from the label centre: inside 90px at 1x, outside 90/2 = 45px at 2x.
        assertEquals(2, hitSidecarPart(475f, 110f, emptyMap(), labels, zoom = 1f))
        assertNull(hitSidecarPart(475f, 110f, emptyMap(), labels, zoom = 2f))
    }

    @Test
    fun truePartOutlinesExcludeCutoutsAndFallBackPerSheetView() {
        val page = Gson().fromJson(
            """{
                "partOutlines": {
                  "7": [[[0,0],[300,0],[300,140],[140,140],[140,300],[0,300],[0,0]], [[400,100],[550,100],[680,100]]],
                  "8": [null, [[700,100],[900,100],[700,300]]]
                },
                "partBoxes": {
                  "7": [{"left":0,"top":0,"right":300,"bottom":300},{"left":400,"top":100,"right":680,"bottom":300}],
                  "8": [{"left":700,"top":0,"right":900,"bottom":90},{"left":700,"top":100,"right":900,"bottom":300}]
                },
                "ocrBoxes": {"7":[{"left":160,"top":115,"right":180,"bottom":135}]}
            }""",
            PageMetadata::class.java
        )
        val shapes = page.toSidecarPartOutlines()
        val labels = page.toSidecarDiagramBounds()

        assertEquals(6, shapes.getValue(7)[0].polygon.size)
        assertEquals(outline(400, 100, 680, 300), shapes.getValue(7)[1])
        assertEquals(outline(700, 0, 900, 90), shapes.getValue(8)[0])
        assertEquals(3, shapes.getValue(8)[1].polygon.size)
        assertEquals(7, hitSidecarPart(40f, 250f, shapes, labels, 1f))
        assertEquals(7, hitSidecarPart(170f, 140f, shapes, labels, 1f))
        assertNull(hitSidecarPart(170f, 170f, shapes, labels, 1f))
        assertEquals(7, hitSidecarPart(670f, 290f, shapes, labels, 1f))
        assertEquals(8, hitSidecarPart(750f, 150f, shapes, labels, 1f))
        assertNull(hitSidecarPart(880f, 280f, shapes, labels, 1f))
    }

    @Test
    fun overlappingPolygonsAreRankedByActualArea() {
        val triangle = PageMetadata(
            partOutlines = mapOf("2" to listOf(listOf(listOf(0, 0), listOf(200, 0), listOf(0, 200))))
        ).toSidecarPartOutlines()
        val shapes = mapOf(1 to listOf(outline(0, 0, 160, 160))) + triangle

        assertEquals(2, hitSidecarPart(50f, 50f, shapes, emptyMap(), 1f))
        assertEquals(1, hitSidecarPart(130f, 130f, shapes, emptyMap(), 1f))
    }
}
