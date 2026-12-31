package com.austinauyeung.nyuma.c9.gesture.api

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle

/** One immutable backend request. All coordinates are screen pixels. */
data class FingerPath(val start: Offset, val end: Offset) {
    fun point(step: Int, steps: Int): Offset = when (step) {
        0 -> start
        steps -> end
        else -> start + (end - start) / steps.toFloat() * step.toFloat()
    }
}

data class MotionGesture(
    val first: FingerPath,
    val second: FingerPath?,
    val duration: Long,
    val style: GestureStyle,
    val smooth: Boolean,
) {
    val pauseMs: Long
        get() = if (style == GestureStyle.INERTIA) 0L else GestureConstants.GESTURE_PAUSE

    // Budget the requested duration, any fixed finish, pointer transitions and dispatch latency.
    val timeoutMs: Long
        get() {
            val steps = if (smooth) GestureConstants.calculateSteps(duration) else 1
            return duration + pauseMs + (if (second == null) 0L else 40L) + steps * 32L + 750L
        }
}

/** A session retains the backend and the last accepted pointer through release. */
interface TapSession {
    suspend fun start(point: Offset): Boolean
    suspend fun move(point: Offset): Boolean
    suspend fun end(point: Offset): Boolean
    fun cancel()
}

interface GestureStrategy {
    val available: Boolean get() = true
    val supportsMotion: Boolean get() = true

    /** Notify on first accepted DOWN, then suspend until all segments have settled. */
    suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean
    fun createTap(): TapSession
}
