package com.austinauyeung.nyuma.c9.core.domain

import androidx.compose.ui.geometry.Offset
import kotlin.math.sqrt

/**
 * Handles screen size calculations.
 */
data class ScreenDimensions(
    val width: Int,
    val height: Int,
    val originX: Int = 0,
    val originY: Int = 0,
) {
    /** The overlay works in local pixels. Android hit testing and injection use screen pixels. */
    fun toScreen(point: Offset): Offset {
        val local = clampToPixel(point)
        return Offset(originX + local.x, originY + local.y)
    }

    internal fun clampToPixel(point: Offset) = Offset(
        point.x.coerceIn(0f, (width - 1).coerceAtLeast(0).toFloat()),
        point.y.coerceIn(0f, (height - 1).coerceAtLeast(0).toFloat()),
    )

    fun inset(left: Int, top: Int, right: Int, bottom: Int): ScreenDimensions {
        val w = width - left - right
        val h = height - top - bottom
        if (w <= 0 || h <= 0) return this
        return ScreenDimensions(w, h, originX + left, originY + top)
    }

    private val scale = sqrt(width * height * 1.0f) / 1000f

    fun center(): Pair<Float, Float> {
        return Pair(width / 2f, height / 2f)
    }

    fun isWithinBounds(x: Float, y: Float): Boolean {
        return x >= 0 && x <= width && y >= 0 && y <= height
    }

    fun clampedOffset(x: Float, y: Float) = Offset(
        x.coerceIn(0f, width.toFloat()),
        y.coerceIn(0f, height.toFloat())
    )

    fun percentOfSmallerDimension(percent: Float): Float {
        val smallerDimension = minOf(width, height)
        return smallerDimension * percent
    }

    fun percentOfLargerDimension(percent: Float): Float {
        val smallerDimension = maxOf(width, height)
        return smallerDimension * percent
    }

    fun percentOfDimension(vertical: Boolean, percent: Float): Float {
        return percent * if (vertical) height else width
    }

    fun getScreenScaleFactor(): Float = scale
}
