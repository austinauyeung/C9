package com.austinauyeung.nyuma.c9.core.control

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.core.util.scrollDurationAt
import com.austinauyeung.nyuma.c9.core.util.scrollFactor
import com.austinauyeung.nyuma.c9.core.util.scrollMultiplierAt
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.api.PendingSwipe
import com.austinauyeung.nyuma.c9.gesture.util.GestureUtility.launchContinuousGesture
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow

/** One repeating scroll or zoom per overlay. Releasing another key cannot stop its successor. */
internal class GestureRepeater(
    private val scope: CoroutineScope,
    private val gestures: GestureManager,
    private val settings: StateFlow<OverlaySettings>,
    private val beforeRepeat: () -> Unit = {},
    private val uptime: () -> Long = { SystemClock.uptimeMillis() },
) {
    private var active: ButtonAction? = null
    private var job: Job? = null
    private var pending: PendingSwipe? = null

    suspend fun release(action: ButtonAction, timeMs: Long) {
        if (active != action) return
        val swipe = disarm()
        if (swipe != null) gestures.performRelease(swipe, timeMs)
    }

    fun cancel() {
        disarm()
    }

    private fun disarm(): PendingSwipe? {
        val swipe = pending
        pending = null
        active = null
        job?.cancel()
        job = null
        return swipe?.takeIf(gestures::disarmSwipe)
    }

    private suspend fun start(action: ButtonAction, delay: Long, perform: suspend (Boolean) -> Boolean) {
        cancel()
        active = action
        if (!perform(false) || active != action) {
            if (active == action) cancel()
            return
        }
        job = launchContinuousGesture(
            backgroundScope = scope,
            gestureManager = gestures,
            initialDelay = delay,
            condition = { active == action && gestures.supportsMotion() },
            beforeRepeat = beforeRepeat,
            action = { perform(true) }
        )
    }

    suspend fun scroll(
        action: ButtonAction.Scroll,
        downTimeMs: Long,
        fixedBasicRepeat: Boolean,
        anchor: () -> Offset?,
    ) {
        val initial = settings.value
        if (initial.scrollHoldMode == ScrollHoldMode.SWIPE_ON_RELEASE) {
            cancel()
            val swipe = gestures.armSwipe(anchor() ?: return, action.direction, downTimeMs) ?: return
            active = action
            pending = swipe
            return
        }

        var firstRepeat: Long? = null
        start(action, initial.scrollDuration) { repeating ->
            val point = anchor() ?: return@start false
            val current = settings.value
            if (!current.useAdvancedScrolling) {
                gestures.performScroll(
                    action.direction, point.x, point.y,
                    forceFixedGesture = repeating && fixedBasicRepeat,
                )
            } else {
                val factor = if (!repeating) 0f else {
                    val now = uptime()
                    val startMs = firstRepeat ?: now.also { firstRepeat = it }
                    current.scrollFactor((now - startMs).coerceAtLeast(0L))
                }
                gestures.performScroll(
                    action.direction, point.x, point.y,
                    duration = current.scrollDurationAt(factor),
                    forceFixedGesture = repeating,
                    distanceFactor = current.scrollMultiplierAt(factor),
                )
            }
        }
    }

    suspend fun zoom(action: ButtonAction.Zoom, orientation: OrientationUtil.Orientation, anchor: () -> Offset?) {
        start(action, settings.value.zoomDuration) { repeating ->
            val point = anchor() ?: return@start false
            gestures.performZoom(action.inward, point.x, point.y, orientation, forceFixedGesture = repeating)
        }
    }
}
