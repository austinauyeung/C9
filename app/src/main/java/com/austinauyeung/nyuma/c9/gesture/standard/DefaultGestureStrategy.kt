package com.austinauyeung.nyuma.c9.gesture.standard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.graphics.Path
import android.os.Build
import android.view.ViewConfiguration
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.gesture.api.FingerPath
import com.austinauyeung.nyuma.c9.gesture.api.GestureStrategy
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.api.TapSession
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val RELEASE_DURATION_MS = 1L
private const val LEGACY_SAMPLE_MS = 100L

internal class AccessibilityMotion(
    val fingers: List<FingerPath>,
    val moveMs: Long,
    val release: FingerPath? = null,
    val releaseDelayMs: Long = 0L,
) {
    // Before Android 11, accessibility samples a stroke every 100 ms. If only
    // the endpoint clears touch slop, a ScrollView can intercept the drag there
    // and receive no further movement. Leave at least one pixel after interception.
    fun splitForLegacySampling(touchSlopPx: Int): List<FingerPath>? {
        val path = fingers.singleOrNull() ?: return null
        if (moveMs < 2L) return null
        val travel = path.end - path.start
        val distance = travel.getDistance()
        val crossing = touchSlopPx + 1f
        if (distance < crossing + 1f) return null
        val lastSample = (moveMs - 1) / LEGACY_SAMPLE_MS * LEGACY_SAMPLE_MS
        if (distance * lastSample / moveMs >= crossing) return null

        val middle = path.start + travel * maxOf(0.5f, crossing / distance)
        return listOf(path.copy(end = middle), path.copy(start = middle))
    }

    fun steps(smooth: Boolean, touchSlopPx: Int): Int {
        if (!smooth) return 1
        // Android rounds the points of a continued stroke to pixels. A segment
        // with no movement can strand a pointer until the next gesture.
        val travel = fingers.maxOf { (it.end - it.start).getDistance() }
        // For swipes, cross touch slop in the first dispatch, before waiting
        // for any continuation callbacks. A pinch can have one pinned finger.
        val spacing = if (fingers.size == 1) GestureConstants.minimumSwipePixels(touchSlopPx) else 1
        val limit = (travel / spacing).toInt().coerceAtLeast(1)
        return minOf(GestureConstants.calculateSteps(moveMs), limit)
    }
}

internal fun MotionGesture.accessibilityMotion(touchSlopPx: Int): AccessibilityMotion? {
    if (style != GestureStyle.FIXED_2 || second != null) {
        return AccessibilityMotion(listOfNotNull(first, second), duration)
    }

    val travel = first.end - first.start
    val distance = travel.getDistance()
    // A normal lift after a swipe shorter than touch slop can activate the item under the cursor.
    if (distance < GestureConstants.minimumSwipePixels(touchSlopPx) || duration <= pauseMs) return null

    // A stationary continuation can leave the app's last velocity intact. Reserve the final pixel
    // for a fresh motion sample after the pause, then lift at the requested endpoint.
    val stop = first.end - travel / distance
    return AccessibilityMotion(
        fingers = listOf(first.copy(end = stop)),
        moveMs = duration - pauseMs,
        release = FingerPath(stop, first.end),
        releaseDelayMs = pauseMs - RELEASE_DURATION_MS,
    )
}

/** Android dispatch cancels any previous gesture. Never continue a displaced stroke. */
class DefaultGestureStrategy(private val service: AccessibilityService) : GestureStrategy {
    override val supportsMotion: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    private val touchSlopPx get() = ViewConfiguration.get(service).scaledTouchSlop
    private val lock = Any()
    private var owner: Any? = null

    private fun submit(gesture: GestureDescription, finish: (DispatchResult) -> Unit): Boolean =
        service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) = finish(DispatchResult.COMPLETED)
                override fun onCancelled(gestureDescription: GestureDescription?) = finish(DispatchResult.CANCELLED)
            },
            null,
        )

    override suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val slop = touchSlopPx
        val motion = gesture.accessibilityMotion(slop) ?: return false
        val chain = StrokeChain()
        val normalSteps = motion.steps(gesture.smooth, slop)
        val split = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && normalSteps == 1) {
            motion.splitForLegacySampling(slop)
        } else null
        val steps = split?.size ?: normalSteps
        return try {
            for (step in 1..steps) {
                val ok = chain.dispatch(
                    if (split != null) listOf(split[step - 1])
                    else motion.fingers.map { FingerPath(it.point(step - 1, steps), it.point(step, steps)) },
                    if (split != null && step == 2) motion.moveMs - motion.moveMs / 2 else motion.moveMs / steps,
                    more = step < steps || gesture.pauseMs > 0,
                    onAccepted = if (step == 1) onAccepted else null,
                )
                if (!ok) return false
            }
            when {
                motion.release != null -> chain.dispatch(
                    listOf(motion.release), RELEASE_DURATION_MS, more = false, startMs = motion.releaseDelayMs,
                )
                gesture.pauseMs > 0L -> chain.finish(gesture.pauseMs)
                else -> true
            }
        } finally {
            chain.cancel()
        }
    }

    override fun createTap(): TapSession =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) HeldPointer() else ImmediateTap()

    private inner class ImmediateTap : TapSession {
        override suspend fun start(point: Offset): Boolean {
            val path = Path().apply { moveTo(point.x, point.y) }
            val gesture = GestureDescription.Builder().addStroke(StrokeDescription(path, 0L, 1L)).build()
            return awaitDispatch({}) { submit(gesture, it) } == DispatchResult.COMPLETED
        }

        override suspend fun move(point: Offset) = true
        override suspend fun end(point: Offset) = true
        override fun cancel() = Unit
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private inner class HeldPointer : TapSession {
        private val chain = StrokeChain()
        private var last = Offset.Zero

        override suspend fun start(point: Offset): Boolean {
            last = point
            return chain.dispatch(listOf(FingerPath(point, point)), 1L, more = true)
        }

        override suspend fun move(point: Offset): Boolean {
            if (!chain.dispatch(listOf(FingerPath(last, point)), 1L, more = true)) return false
            last = point
            return true
        }

        override suspend fun end(point: Offset) =
            chain.dispatch(listOf(FingerPath(last, point)), 1L, more = false)

        override fun cancel() = chain.cancel()
    }

    private data class Stroke(val description: StrokeDescription, val end: Offset)

    @RequiresApi(Build.VERSION_CODES.O)
    private inner class StrokeChain {
        private var active = emptyList<Stroke>()
        private var closed = false

        private fun buildStrokes(
            paths: List<FingerPath>,
            duration: Long,
            more: Boolean,
            startMs: Long = 0L,
        ): List<Stroke> =
            paths.mapIndexed { index, finger ->
                val path = Path().apply {
                    moveTo(finger.start.x, finger.start.y)
                    if (finger.start != finger.end) lineTo(finger.end.x, finger.end.y)
                }
                val previous = active.getOrNull(index)?.description
                val stroke = previous?.continueStroke(path, startMs, duration, more)
                    ?: StrokeDescription(path, startMs, duration, more)
                Stroke(stroke, finger.end)
            }

        private fun buildGesture(strokes: List<Stroke>): GestureDescription =
            GestureDescription.Builder().apply { strokes.forEach { addStroke(it.description) } }.build()

        suspend fun dispatch(
            paths: List<FingerPath>,
            duration: Long,
            more: Boolean,
            onAccepted: (() -> Unit)? = null,
            startMs: Long = 0L,
        ): Boolean {
            currentCoroutineContext().ensureActive()
            val result = awaitDispatch({ onAccepted?.invoke() }) { finish ->
                synchronized(lock) {
                    if (closed || (active.isNotEmpty() && owner !== this)) return@synchronized false
                    val strokes = buildStrokes(paths, duration, more, startMs)
                    if (!submit(buildGesture(strokes), finish)) return@synchronized false
                    active = if (more) strokes else emptyList()
                    owner = if (more) this else null
                    true
                }
            }
            if (result == DispatchResult.CANCELLED) synchronized(lock) {
                // Android has already lifted these pointers.
                active = emptyList()
                if (owner === this) owner = null
            }
            return result == DispatchResult.COMPLETED
        }

        private fun stationary() = active.map { FingerPath(it.end, it.end) }

        suspend fun finish(duration: Long) = dispatch(synchronized(lock) { stationary() }, duration, more = false)

        fun cancel() {
            synchronized(lock) {
                if (closed) return
                closed = true
                if (owner !== this) return
                owner = null
                try {
                    // No API for explicit cancellation. Release only an accepted, still-held pointer.
                    val release = buildStrokes(stationary(), 1L, more = false)
                    if (!service.dispatchGesture(buildGesture(release), null, null)) {
                        Logger.w("Android refused the final release stroke")
                    }
                } catch (e: Exception) {
                    Logger.w("Could not release a continued stroke", e)
                } finally {
                    active = emptyList()
                }
            }
        }
    }
}
