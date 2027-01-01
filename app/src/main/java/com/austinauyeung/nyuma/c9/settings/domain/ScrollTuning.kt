package com.austinauyeung.nyuma.c9.settings.domain

import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import kotlin.math.ceil

/**
 * Repeats use all four fields. Swipe on release uses only the two hold timings.
 * Its former duration and distance are kept for compatibility with saved profiles.
 */
data class ScrollTuning(
    val duration: Long = GestureConstants.MIN_SCROLL_DURATION,
    val distance: Float = 1f,
    val startMs: Long = 150L,
    val rampMs: Long = 650L,
) {
    val edgeTimeMs: Long get() = startMs + rampMs

    fun withEdgeTime(ms: Long): ScrollTuning {
        val window = startMs.coerceIn(0L, GestureConstants.MAX_TIME_TO_EDGE_MS)
        return copy(startMs = window, rampMs = ms.coerceIn(window, GestureConstants.MAX_TIME_TO_EDGE_MS) - window)
    }

    // Keep the total time from key-down to the edge when the quick-press window changes.
    fun withQuickWindow(ms: Long): ScrollTuning {
        val total = edgeTimeMs.coerceIn(0L, GestureConstants.MAX_TIME_TO_EDGE_MS)
        val window = ms.coerceIn(0L, total)
        return copy(startMs = window, rampMs = total - window)
    }

    internal fun limitReleaseTiming(): ScrollTuning {
        val window = startMs.coerceIn(0L, GestureConstants.MAX_TIME_TO_EDGE_MS)
        val ramp = rampMs.coerceIn(0L, GestureConstants.MAX_TIME_TO_EDGE_MS - window)
        if (window == startMs && ramp == rampMs) return this
        // Mark a capped 150 + 850 ms timing as explicit so v2 migration keeps the full second.
        return copy(startMs = window, rampMs = ramp, distance = 1f)
    }
}

internal fun OverlaySettings.minimumQuickSwipePixels(touchSlopPx: Int): Int {
    val minimum = GestureConstants.minimumSwipePixels(touchSlopPx)
    // The 100 and 200 ms presets can reach the drag threshold only at the last sample.
    if (!enableShizukuIntegration || swipeDuration > 200L) return minimum

    // Shizuku sends the last move and lift together for flicks. Leave two
    // samples after crossing touch slop so a scrollable view can start moving.
    val steps = GestureConstants.calculateSteps(swipeDuration)
    if (steps <= 2) return minimum
    return maxOf(minimum, ceil((touchSlopPx + 1.0) * steps / (steps - 2)).toInt())
}

internal fun OverlaySettings.scrollTuning(mode: ScrollHoldMode): ScrollTuning {
    if (mode == ScrollHoldMode.SWIPE_ON_RELEASE) {
        val saved = releaseTuning?.limitReleaseTiming() ?: return ScrollTuning()
        if (saved.distance == 1f) return saved
        // Older profiles stored the former maximum and sometimes pinned the old default
        // timing when only repeat settings were edited. Keep custom timings intact.
        return if (saved.startMs == 150L && saved.rampMs == 850L) {
            ScrollTuning(duration = saved.duration)
        } else saved.copy(distance = 1f)
    }
    return ScrollTuning(
        duration = if (useAdvancedScrolling) continuousScrollDuration else scrollDuration,
        distance = if (useAdvancedScrolling) continuousScrollMultiplier else scrollMultiplier,
        startMs = continuousScrollAccelerationStart,
        rampMs = continuousScrollAccelerationDuration,
    )
}

internal fun OverlaySettings.editScrollTuning(
    mode: ScrollHoldMode,
    edit: (ScrollTuning) -> ScrollTuning,
): OverlaySettings {
    val current = scrollTuning(mode)
    val next = edit(current)
    if (mode == ScrollHoldMode.SWIPE_ON_RELEASE) return copy(releaseTuning = next.limitReleaseTiming())

    // Timing-only edits must not overwrite inactive v3.0.4 targets or change the repeat mode.
    val targetsChanged = current.duration != next.duration || current.distance != next.distance
    return copy(
        useAdvancedScrolling = if (targetsChanged) {
            next.duration != scrollDuration || next.distance != scrollMultiplier
        } else useAdvancedScrolling,
        continuousScrollDuration = if (targetsChanged) next.duration else continuousScrollDuration,
        continuousScrollMultiplier = if (targetsChanged) next.distance else continuousScrollMultiplier,
        continuousScrollAccelerationStart = next.startMs,
        continuousScrollAccelerationDuration = next.rampMs,
    )
}
