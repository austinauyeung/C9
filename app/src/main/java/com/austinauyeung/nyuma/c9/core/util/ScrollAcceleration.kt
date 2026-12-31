package com.austinauyeung.nyuma.c9.core.util

import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.ScrollTuning

internal fun OverlaySettings.scrollFactor(heldMs: Long, tuning: ScrollTuning? = null): Float {
    val start = tuning?.startMs ?: continuousScrollAccelerationStart
    val end = start + (tuning?.rampMs ?: continuousScrollAccelerationDuration)
    return AccelerationUtil.cubicBezier(AccelerationUtil.normalizeValue(heldMs, start, end))
}

internal fun OverlaySettings.scrollDurationAt(factor: Float): Long =
    (scrollDuration + factor * (continuousScrollDuration - scrollDuration)).toLong()

internal fun OverlaySettings.scrollMultiplierAt(factor: Float): Float =
    scrollMultiplier + factor * (continuousScrollMultiplier - scrollMultiplier)
