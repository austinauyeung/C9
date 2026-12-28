package com.austinauyeung.nyuma.c9

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation
import com.austinauyeung.nyuma.c9.gesture.api.ZoomGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

class GestureGeometryTest {
    @Test
    fun portraitKeepsFingerOneBelowTheCenterAndClampsOnlyY() {
        val dimensions = ScreenDimensions(500, 1000)
        for (orientation in listOf(Orientation.PORTRAIT, Orientation.PORTRAIT_UPSIDE_DOWN)) {
            checkZoom(
                dimensions, orientation, Offset(240f, 970f),
                Offset(240f, 990f), Offset(240f, 950f),
                Offset(240f, 1000f), Offset(240f, 870f),
            )
            checkZoom(
                dimensions, orientation, Offset(-5f, 10f),
                Offset(-5f, 30f), Offset(-5f, 0f),
                Offset(-5f, 110f), Offset(-5f, 0f),
            )
        }
    }

    @Test
    fun landscapeKeepsFingerOneLeftOfTheCenterAndClampsOnlyX() {
        val dimensions = ScreenDimensions(1000, 500)
        for (orientation in listOf(Orientation.LANDSCAPE_LEFT, Orientation.LANDSCAPE_RIGHT)) {
            checkZoom(
                dimensions, orientation, Offset(30f, 240f),
                Offset(10f, 240f), Offset(50f, 240f),
                Offset(0f, 240f), Offset(130f, 240f),
            )
            checkZoom(
                dimensions, orientation, Offset(990f, 505f),
                Offset(970f, 505f), Offset(1000f, 505f),
                Offset(890f, 505f), Offset(1000f, 505f),
            )
        }
    }

    private fun checkZoom(
        dimensions: ScreenDimensions,
        orientation: Orientation,
        center: Offset,
        firstNear: Offset,
        secondNear: Offset,
        firstFar: Offset,
        secondFar: Offset,
    ) {
        val zoomIn = ZoomGeometry(center, dimensions, orientation, isZoomIn = true, zoomFactor = 0.1f)
        assertEquals(firstNear, zoomIn.firstStart)
        assertEquals(secondNear, zoomIn.secondStart)
        assertEquals(firstFar, zoomIn.firstEnd)
        assertEquals(secondFar, zoomIn.secondEnd)

        val zoomOut = ZoomGeometry(center, dimensions, orientation, isZoomIn = false, zoomFactor = 0.1f)
        assertEquals(firstFar, zoomOut.firstStart)
        assertEquals(secondFar, zoomOut.secondStart)
        assertEquals(firstNear, zoomOut.firstEnd)
        assertEquals(secondNear, zoomOut.secondEnd)
    }
}
