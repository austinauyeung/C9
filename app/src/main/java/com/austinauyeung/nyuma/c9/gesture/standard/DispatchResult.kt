package com.austinauyeung.nyuma.c9.gesture.standard

import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

internal enum class DispatchResult { COMPLETED, CANCELLED, REFUSED }

/** Bridge the immediate dispatch decision and the asynchronous system callback exactly once. */
internal suspend fun awaitDispatch(
    onAccepted: () -> Unit,
    submit: ((DispatchResult) -> Unit) -> Boolean,
): DispatchResult = suspendCancellableCoroutine { continuation ->
    val done = AtomicBoolean()
    fun finish(result: DispatchResult) {
        if (done.compareAndSet(false, true)) continuation.resume(result)
    }
    continuation.invokeOnCancellation { done.set(true) }
    if (continuation.isActive) {
        if (submit(::finish)) onAccepted() else finish(DispatchResult.REFUSED)
    }
}
