package com.austinauyeung.nyuma.c9.core.control

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** The producer and reader share one main dispatcher. Only immutable button transitions queue up. */
internal class InputQueue(
    private val scope: CoroutineScope,
    private val applyTouch: suspend (Boolean) -> Boolean,
    private val handle: suspend (ButtonAction, Boolean, Long) -> Unit,
    private val onFailure: (Exception) -> Unit,
) {
    private data class Transition(val action: ButtonAction, val down: Boolean, val timeMs: Long, val generation: Long)

    private val channel = Channel<Transition>(Channel.UNLIMITED)
    private val active = mutableSetOf<ButtonAction>()
    private var generation = 0L
    private var inFlight: Job? = null
    private var restoring: Job? = null
    private val reader = scope.launch {
        for (item in channel) {
            if (item.generation != generation) continue
            try {
                coroutineScope {
                    inFlight = coroutineContext.job
                    restoring?.join()
                    process(item)
                }
            } catch (error: Exception) {
                ensureActive()
                if (item.generation == generation) onFailure(error)
            } finally {
                inFlight = null
            }
        }
    }

    fun enqueue(action: ButtonAction, down: Boolean, timeMs: Long) =
        channel.trySend(Transition(action, down, timeMs, generation)).isSuccess

    private suspend fun process(item: Transition) {
        if (item.down) {
            if (!active.add(item.action)) return
            if (active.size == 1) check(applyTouch(true)) { "Could not enable touch for input" }
            if (item.generation == generation) handle(item.action, true, item.timeMs)
        } else if (item.action in active) {
            try {
                handle(item.action, false, item.timeMs)
            } finally {
                if (item.generation == generation && active.remove(item.action) && active.isEmpty()) {
                    check(applyTouch(false)) { "Could not restore touch after input" }
                }
            }
        }
    }

    fun interrupt() {
        generation++
        active.clear()
        inFlight?.cancel()
        restoring?.cancel()
        restoring = scope.launch { applyTouch(false) }
    }

    fun close() {
        generation++
        channel.cancel()
        reader.cancel()
        restoring?.cancel()
        active.clear()
    }
}
