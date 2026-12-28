package com.austinauyeung.nyuma.c9.core.control

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.core.util.scrollDurationAt
import com.austinauyeung.nyuma.c9.core.util.scrollFactor
import com.austinauyeung.nyuma.c9.core.util.scrollMultiplierAt
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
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
) {
    private var active: ButtonAction? = null
    private var job: Job? = null

    fun release(action: ButtonAction) {
        if (active == action) cancel()
    }

    fun cancel() {
        active = null
        job?.cancel()
        job = null
    }

    private suspend fun start(action: ButtonAction, delay: Long, perform: suspend (Boolean) -> Boolean) {
        cancel()
        active = action
        if (!perform(false) || active != action) {
            release(action)
            return
        }
        job = launchContinuousGesture(
            backgroundScope = scope,
            gestureManager = gestures,
            initialDelay = delay,
            condition = { active == action && gestures.supportsMotion() },
            action = { perform(true) }
        )
    }

    suspend fun scroll(action: ButtonAction.Scroll, fixedBasicRepeat: Boolean, anchor: () -> Offset?) {
        var firstRepeat: Long? = null
        start(action, settings.value.scrollDuration) { repeating ->
            val point = anchor() ?: return@start false
            val current = settings.value
            if (!current.useAdvancedScrolling) {
                gestures.performScroll(
                    action.direction, point.x, point.y,
                    forceFixedGesture = repeating && fixedBasicRepeat
                )
            } else {
                if (firstRepeat == null && repeating) firstRepeat = SystemClock.uptimeMillis()
                val now = SystemClock.uptimeMillis()
                val factor = current.scrollFactor(now - (firstRepeat ?: now))
                gestures.performScroll(
                    action.direction, point.x, point.y,
                    duration = current.scrollDurationAt(factor),
                    forceFixedGesture = repeating,
                    distanceFactor = current.scrollMultiplierAt(factor)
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
