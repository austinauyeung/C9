package com.austinauyeung.nyuma.c9.gesture.shizuku

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuConnection
import com.austinauyeung.nyuma.c9.gesture.api.GestureStrategy
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.api.TapSession
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

class ShizukuGestureStrategy : GestureStrategy {
    override val available: Boolean get() = ShizukuConnection.isReady()

    private val lock = Any()
    private var injector: ((MotionEvent) -> Boolean)? = null
    private val active = mutableSetOf<InjectedTouch>()

    @SuppressLint("PrivateApi")
    private fun connect(): (MotionEvent) -> Boolean {
        val binder = checkNotNull(SystemServiceHelper.getSystemService("input"))
        val manager = Class.forName("android.hardware.input.IInputManager\$Stub")
            .getMethod("asInterface", android.os.IBinder::class.java)
            .invoke(null, ShizukuBinderWrapper(binder))
        val inject = Class.forName("android.hardware.input.IInputManager")
            .getMethod("injectInputEvent", InputEvent::class.java, Int::class.java)
        return { event -> inject.invoke(manager, event, 0) == true }
    }

    private fun open(downTime: Long): InjectedTouch? = synchronized(lock) {
        if (!available) return null
        val send = injector ?: connect().also { injector = it }
        // Allocate IDs and pointer storage once per gesture. Concurrent gestures never share them.
        val properties = Array(2) { index ->
            MotionEvent.PointerProperties().apply {
                id = index
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(2) {
            MotionEvent.PointerCoords().apply {
                pressure = 1f
                size = 0.5f
            }
        }
        val touch = InjectedTouch { action, time, first, second ->
            coords[0].x = first.x
            coords[0].y = first.y
            if (second != null) {
                coords[1].x = second.x
                coords[1].y = second.y
            }
            val event = MotionEvent.obtain(
                downTime, time, action, if (second == null) 1 else 2, properties, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
            )
            try {
                send(event)
            } catch (e: Exception) {
                Logger.e("Shizuku input injection failed", e)
                false
            } finally {
                event.recycle()
            }
        }
        active.add(touch)
        touch
    }

    private fun close(touch: InjectedTouch) {
        try {
            // No-op if the first DOWN failed, the final UP succeeded or reset already ran.
            touch.cancel(SystemClock.uptimeMillis())
        } catch (e: Exception) {
            Logger.w("Shizuku touch cleanup failed", e)
        } finally {
            synchronized(lock) { active.remove(touch) }
        }
    }

    override suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean {
        val first = gesture.first
        val second = gesture.second
        val duration = gesture.duration
        val steps = GestureConstants.calculateSteps(duration)
        val transition = if (second == null) 0L else 20L
        val downTime = SystemClock.uptimeMillis()
        val touch = open(downTime) ?: return false
        try {
            currentCoroutineContext().ensureActive()
            if (!touch.down(SystemClock.uptimeMillis(), first.start)) return false
            if (second != null) {
                delay(transition)
                if (!touch.addPointer(SystemClock.uptimeMillis(), second.start)) return false
            }
            val start = SystemClock.uptimeMillis()
            onAccepted()
            for (step in 1 until steps) {
                val fraction = step.toFloat() / steps
                val time = awaitSample(start + duration * step / steps)
                val a = first.start + (first.end - first.start) * fraction
                val b = second?.let { it.start + (it.end - it.start) * fraction }
                if (!touch.move(time, a, b)) return false
            }

            val finalTime = awaitSample(start + duration)
            val pause = gesture.pauseMs
            if (pause > 0L) {
                if (!touch.move(finalTime, first.end, second?.end)) return false
                val stationaryTime = awaitSample(finalTime + pause * 9 / 10)
                if (!touch.move(stationaryTime, first.end, second?.end)) return false
            }
            val upTime = awaitSample(finalTime + pause)
            if (second != null) {
                if (!touch.removePointer(upTime, first.end, second.end)) return false
                delay(transition)
            }
            return touch.up(SystemClock.uptimeMillis(), first.end)
        } finally {
            close(touch)
        }
    }

    override fun createTap(): TapSession = HeldPointer()

    private inner class HeldPointer : TapSession {
        private var activeTouch: InjectedTouch? = null
        private var closed = false
        private var last = Offset.Zero

        override suspend fun start(point: Offset): Boolean {
            val downTime = SystemClock.uptimeMillis()
            val touch = synchronized(this) {
                if (closed || activeTouch != null) return false
                open(downTime)?.also { activeTouch = it } ?: return false
            }
            currentCoroutineContext().ensureActive()
            if (!touch.down(SystemClock.uptimeMillis(), point)) return false
            last = point
            return true
        }

        override suspend fun move(point: Offset): Boolean {
            val touch = synchronized(this) { activeTouch } ?: return false
            val duration = GestureConstants.DRAG_SEGMENT_DURATION
            val steps = GestureConstants.calculateSteps(duration)
            val startTime = SystemClock.uptimeMillis()
            for (step in 1..steps) {
                val fraction = step.toFloat() / steps
                val time = awaitSample(startTime + duration * step / steps)
                if (!touch.move(time, last + (point - last) * fraction)) return false
            }
            last = point
            return true
        }

        override suspend fun end(point: Offset): Boolean {
            val touch = synchronized(this) { activeTouch } ?: return false
            try {
                val time = SystemClock.uptimeMillis()
                if (last != point && !touch.move(time, point)) return false
                return touch.up(SystemClock.uptimeMillis(), point)
            } finally {
                cancel()
            }
        }

        override fun cancel() {
            val touch = synchronized(this) {
                closed = true
                activeTouch.also { activeTouch = null }
            }
            if (touch != null) close(touch)
        }
    }

    /** Retire every open pointer and binder reference, allowing later reconnection. */
    fun reset() {
        val previous = synchronized(lock) {
            injector = null
            active.toList().also { active.clear() }
        }
        previous.forEach(::close)
    }

    fun shutdown() = reset()
}

/** Pace on uptime deadlines and report actual event times, even after a delayed injection. */
internal suspend fun awaitSample(
    deadline: Long,
    now: () -> Long = SystemClock::uptimeMillis,
    sleep: suspend (Long) -> Unit = { delay(it) },
): Long {
    currentCoroutineContext().ensureActive()
    val remaining = deadline - now()
    if (remaining > 0) sleep(remaining)
    return now()
}
