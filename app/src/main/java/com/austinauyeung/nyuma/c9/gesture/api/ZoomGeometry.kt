package com.austinauyeung.nyuma.c9.gesture.api

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation

internal class ZoomGeometry(
    center: Offset,
    dimensions: ScreenDimensions,
    orientation: Orientation,
    isZoomIn: Boolean,
    zoomFactor: Float,
) {
    val firstStart: Offset
    val secondStart: Offset
    val firstEnd: Offset
    val secondEnd: Offset

    init {
        val portrait = orientation == Orientation.PORTRAIT || orientation == Orientation.PORTRAIT_UPSIDE_DOWN

        // Clamp only the moving axis. Finger one is below the center in portrait and left in landscape.
        fun finger(radius: Float, first: Boolean): Offset = if (portrait) {
            val y = if (first) center.y + radius else center.y - radius
            Offset(center.x, y.coerceIn(0f, dimensions.height.toFloat()))
        } else {
            val x = if (first) center.x - radius else center.x + radius
            Offset(x.coerceIn(0f, dimensions.width.toFloat()), center.y)
        }

        val distance = dimensions.percentOfLargerDimension(zoomFactor)
        val offset = dimensions.percentOfLargerDimension(GestureConstants.ZOOM_DISTANCE_OFFSET)
        val from = if (isZoomIn) offset else distance
        val to = if (isZoomIn) distance else offset
        firstStart = finger(from, first = true)
        secondStart = finger(from, first = false)
        firstEnd = finger(to, first = true)
        secondEnd = finger(to, first = false)
    }
}
