package com.austinauyeung.nyuma.c9.gesture.shizuku

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset

/** Membership and coordinates change only after an accepted event. */
internal class InjectedTouch(
    private val send: (action: Int, time: Long, first: Offset, second: Offset?) -> Boolean,
) {
    private var first: Offset? = null
    private var second: Offset? = null
    private var closed = false

    @Synchronized
    fun down(time: Long, point: Offset): Boolean {
        if (closed || first != null || !send(MotionEvent.ACTION_DOWN, time, point, null)) return false
        first = point
        return true
    }

    @Synchronized
    fun addPointer(time: Long, point: Offset): Boolean {
        val start = first ?: return false
        val action = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        if (second != null || !send(action, time, start, point)) return false
        second = point
        return true
    }

    @Synchronized
    fun move(time: Long, a: Offset, b: Offset? = null): Boolean {
        if (first == null || (second == null) != (b == null)) return false
        if (!send(MotionEvent.ACTION_MOVE, time, a, b)) return false
        first = a
        second = b
        return true
    }

    @Synchronized
    fun removePointer(time: Long, a: Offset, b: Offset): Boolean {
        val action = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        if (second == null || !send(action, time, a, b)) return false
        first = a
        second = null
        return true
    }

    @Synchronized
    fun up(time: Long, point: Offset): Boolean {
        if (first == null || second != null) return false
        // A short flick may cross touch slop only at its endpoint. Let the app see that
        // movement before the lift, without pausing or repeating a stationary sample.
        if (first != point && !move(time, point)) return false
        if (!send(MotionEvent.ACTION_UP, time, point, null)) return false
        first = null
        closed = true
        return true
    }

    @Synchronized
    fun cancel(time: Long) {
        closed = true
        val a = first ?: return
        val b = second
        first = null
        second = null
        send(MotionEvent.ACTION_CANCEL, time, a, b)
    }
}
