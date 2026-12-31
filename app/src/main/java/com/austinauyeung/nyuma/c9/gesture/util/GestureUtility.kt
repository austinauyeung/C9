package com.austinauyeung.nyuma.c9.gesture.util

import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

object GestureUtility {
    fun launchContinuousGesture(
        backgroundScope: CoroutineScope,
        gestureManager: GestureManager,
        initialDelay: Long,
        condition: () -> Boolean,
        beforeRepeat: () -> Unit = {},
        action: suspend () -> Boolean
    ): Job {
        return backgroundScope.launch {
            delay(initialDelay)
            while (isActive && condition()) {
                if (withTimeoutOrNull(5_000L) { gestureManager.isReady.first { it } } == null) break
                // A window can change while the previous gesture is completing.
                // Refresh on the service main scope before dispatching another one.
                beforeRepeat()
                if (!isActive || !condition() || !action()) break
                yield()
            }
        }
    }
}
