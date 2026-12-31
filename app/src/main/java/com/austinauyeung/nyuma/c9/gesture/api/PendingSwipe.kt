package com.austinauyeung.nyuma.c9.gesture.api

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import com.austinauyeung.nyuma.c9.core.util.scrollFactor
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.minimumQuickSwipePixels
import com.austinauyeung.nyuma.c9.settings.domain.scrollTuning

/** Geometry and timing are fixed on key-down. Preview and dispatch use the same endpoints. */
internal class PendingSwipe(
    anchor: Offset,
    val direction: ScrollDirection,
    private val downTimeMs: Long,
    private val settings: OverlaySettings,
    val dimensions: ScreenDimensions,
    touchSlopPx: Int = 0,
) {
    private val tuning = settings.scrollTuning(ScrollHoldMode.SWIPE_ON_RELEASE)
    val durationMs = settings.swipeDuration
    val rampStartMs = downTimeMs + tuning.startMs
    val start = dimensions.clampToPixel(anchor)
    val edge = dimensions.scrollEnd(start, direction, 1f, settings.useNaturalScrolling)
    private val travel = edge - start
    private val distance = travel.getDistance()
    // Below touch slop a scrollable view can click the item under the cursor.
    // Leave enough room for a quick swipe and at least one more pixel of travel.
    private val minimum = settings.minimumQuickSwipePixels(touchSlopPx).toFloat()
    val hasRoom = distance >= minimum + 1f
    val unit = if (hasRoom) travel / distance else Offset.Zero
    private val requested = dimensions.percentOfDimension(travel.y != 0f, settings.quickSwipePercent / 100f)
    private val quickDistance = minOf(requested, distance / 2f).coerceAtLeast(minimum)

    fun progressAt(timeMs: Long): Float {
        val held = (timeMs - downTimeMs).coerceAtLeast(0L)
        return if (held >= tuning.edgeTimeMs) 1f else settings.scrollFactor(held, tuning)
    }

    fun target(progress: Float): Offset {
        if (!hasRoom) return start
        if (progress >= 1f) return edge
        // Until the deadline keep the rounded touch inside the edge, even for short paths.
        val gap = ((distance - quickDistance) * (1f - progress)).coerceAtLeast(1f)
        return edge - unit * gap
    }
}

/** Keep all calculations in overlay coordinates until the gesture reaches the Android backend. */
internal fun ScreenDimensions.scrollEnd(
    start: Offset,
    direction: ScrollDirection,
    distanceFactor: Float,
    natural: Boolean,
): Offset {
    val vertical = direction == ScrollDirection.UP || direction == ScrollDirection.DOWN
    val distance = percentOfDimension(vertical, distanceFactor)
    val delta = if (natural) distance else -distance
    val end = when (direction) {
        ScrollDirection.UP -> Offset(start.x, start.y - delta)
        ScrollDirection.DOWN -> Offset(start.x, start.y + delta)
        ScrollDirection.LEFT -> Offset(start.x - delta, start.y)
        ScrollDirection.RIGHT -> Offset(start.x + delta, start.y)
    }
    return clampToPixel(end)
}
