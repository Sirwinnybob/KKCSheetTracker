package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent

internal data class PdfGestureFrame(val zoom: Float, val pan: Offset, val centroid: Offset)

internal fun PointerEvent.pdfGestureFrame() =
    PdfGestureFrame(calculateZoom(), calculatePan(), calculateCentroid(useCurrent = true))
