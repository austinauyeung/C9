package com.austinauyeung.nyuma.c9.gesture.api

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.gesture.ui.GesturePath
import com.austinauyeung.nyuma.c9.gesture.ui.GestureType
import com.austinauyeung.nyuma.c9.gesture.ui.animateGesturePath
import com.austinauyeung.nyuma.c9.gesture.ui.endStationaryGesture
import com.austinauyeung.nyuma.c9.gesture.ui.showStationaryGesture
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.pow

/** Coordinates independent swipes and one held pointer shared by the two cursor modes. */
class GestureManager(
    private val defaultStrategy: GestureStrategy,
    private val shizukuStrategy: GestureStrategy,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val dimensionsFlow: StateFlow<ScreenDimensions>,
    private val serviceScope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    // Android can change the display density without reconnecting the service.
    private val touchSlopPx: () -> Int = { 0 },
    private val longPressTimeoutMs: () -> Int = { 400 },
    private val onBackendChanged: (String) -> Unit = {},
) {
    private val _pendingSwipe = MutableStateFlow<PendingSwipe?>(null)
    internal val pendingSwipe = _pendingSwipe.asStateFlow()
    private val _gesturePaths = MutableStateFlow<List<GesturePath>>(emptyList())
    val gesturePaths: StateFlow<List<GesturePath>> = _gesturePaths.asStateFlow()
    private val _isReady = MutableStateFlow(true)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()
    private val lock = Any()
    private val pending = mutableSetOf<Job>()
    private var closed = false
    private var held: HeldTap? = null
    private var lastReportedBackend: GestureStrategy? = null
    private var currentTapVisual = ""
    private val dragEpsilon = 0.1f.pow(4)
    @Volatile private var shouldShowGestures = false

    private class HeldTap(val session: TapSession) {
        var lastStage: Job? = null
        var ending = false
    }

    private fun backend(settings: OverlaySettings): GestureStrategy =
        if (settings.enableShizukuIntegration && !settings.overrideAndroid7 && shizukuStrategy.available) {
            shizukuStrategy
        } else {
            defaultStrategy
        }

    // Called under lock for new gestures only. Capability checks and held pointers don't switch backends.
    private fun reportBackend(strategy: GestureStrategy, settings: OverlaySettings) {
        if (strategy === lastReportedBackend) return
        lastReportedBackend = strategy
        onBackendChanged(
            when {
                strategy === shizukuStrategy -> "Shizuku"
                settings.overrideAndroid7 -> "Android accessibility (Android 7 override)"
                settings.enableShizukuIntegration -> "Android accessibility (Shizuku unavailable)"
                else -> "Android accessibility (Shizuku disabled)"
            }
        )
    }

    fun getGestureReady(): Boolean = isReady.value

    fun supportsMotion(): Boolean {
        val settings = settingsFlow.value
        return !settings.overrideAndroid7 && backend(settings).supportsMotion
    }

    // Register before starting. A late callback can only complete its own job.
    // Caller holds lock. The returned job starts outside the lock.
    private fun operation(
        timeoutMs: Long,
        finish: (Boolean) -> Unit,
        action: suspend () -> Boolean,
    ): Job {
        var success = false
        val job = serviceScope.launch(dispatcher, start = CoroutineStart.LAZY) {
            try {
                success = withTimeoutOrNull(timeoutMs) { action() } ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("Gesture dispatch failed", e)
            }
        }
        pending.add(job)
        _isReady.value = false
        job.invokeOnCompletion { error ->
            synchronized(lock) {
                pending.remove(job)
                _isReady.value = pending.isEmpty()
            }
            finish(success && error == null)
        }
        return job
    }

    internal fun armSwipe(start: Offset, direction: ScrollDirection, downTimeMs: Long): PendingSwipe? = synchronized(lock) {
        if (closed || !supportsMotion()) return null
        val swipe = PendingSwipe(start, direction, downTimeMs, settingsFlow.value, dimensionsFlow.value, touchSlopPx())
        if (!swipe.hasRoom) return null
        _pendingSwipe.value = swipe
        swipe
    }

    internal fun disarmSwipe(swipe: PendingSwipe): Boolean = _pendingSwipe.compareAndSet(swipe, null)

    internal suspend fun performRelease(swipe: PendingSwipe, upTimeMs: Long) {
        if (swipe.dimensions != dimensionsFlow.value || !supportsMotion()) return
        val progress = swipe.progressAt(upTimeMs)
        scrollPath(
            swipe.dimensions, swipe.direction, swipe.start, swipe.target(progress),
            swipe.durationMs, forceFixed = false,
        )
    }

    suspend fun performScroll(
        direction: ScrollDirection,
        startX: Float = dimensionsFlow.value.width / 2f,
        startY: Float = dimensionsFlow.value.height / 2f,
        duration: Long = settingsFlow.value.scrollDuration,
        useNaturalScrolling: Boolean = settingsFlow.value.useNaturalScrolling,
        forceFixedGesture: Boolean = false,
        distanceFactor: Float = settingsFlow.value.scrollMultiplier,
    ): Boolean {
        val dimensions = dimensionsFlow.value
        val start = Offset(startX, startY)
        val end = dimensions.scrollEnd(start, direction, distanceFactor, useNaturalScrolling)
        return scrollPath(dimensions, direction, start, end, duration, forceFixedGesture)
    }

    private suspend fun scrollPath(
        dimensions: ScreenDimensions,
        direction: ScrollDirection,
        start: Offset,
        end: Offset,
        duration: Long,
        forceFixed: Boolean,
    ): Boolean {
        val path = FingerPath(dimensions.toScreen(start), dimensions.toScreen(end))
        // Clipping a continuous scroll at the edge can turn every repeat into a tap.
        val minimum = GestureConstants.minimumSwipePixels(touchSlopPx())
        val distance = (path.end - path.start).getDistance()
        if (distance < minimum) return false

        // A slow swipe can trigger a long press before crossing touch slop.
        // Keep the chosen endpoint and reserve 100 ms for dispatch and sampling.
        val budget = (longPressTimeoutMs() - 100L).coerceAtLeast(GestureConstants.MIN_SCROLL_DURATION)
        val moveMs = minOf(duration, (budget * (distance / minimum)).toLong())
        return motion(settingsFlow.value, path, null, moveMs, forceFixed) {
            visualizeScroll(direction, start.x, start.y, end.x, end.y, moveMs)
        }
    }

    suspend fun performZoom(
        isZoomIn: Boolean,
        startX: Float,
        startY: Float,
        orientation: OrientationUtil.Orientation,
        forceFixedGesture: Boolean = false,
    ): Boolean {
        val settings = settingsFlow.value
        val dimensions = dimensionsFlow.value
        val points = ZoomGeometry(Offset(startX, startY), dimensions, orientation, isZoomIn, settings.zoomFactor)
        val first = FingerPath(dimensions.toScreen(points.firstStart), dimensions.toScreen(points.firstEnd))
        val second = FingerPath(dimensions.toScreen(points.secondStart), dimensions.toScreen(points.secondEnd))
        return motion(settings, first, second, settings.zoomDuration, forceFixedGesture) {
            visualizeZoomGesture(points, settings.zoomDuration)
        }
    }

    private suspend fun motion(
        settings: OverlaySettings,
        first: FingerPath,
        second: FingerPath?,
        duration: Long,
        forceFixed: Boolean,
        visualize: () -> Unit,
    ): Boolean {
        currentCoroutineContext().ensureActive()
        val strategy = backend(settings)
        if (!strategy.supportsMotion || settings.overrideAndroid7 || duration <= 0) return false
        val style = if (forceFixed && settings.gestureStyle == GestureStyle.INERTIA) {
            GestureStyle.FIXED
        } else settings.gestureStyle
        val gesture = MotionGesture(first, second, duration, style, settings.forceSmootherGestures)
        val accepted = CompletableDeferred<Boolean>()
        val job = synchronized(lock) {
            if (closed || (!settings.allowOverlappingGestures && (pending.isNotEmpty() || held != null))) return false
            reportBackend(strategy, settings)
            if (shouldShowGestures) visualize()
            operation(gesture.timeoutMs, { accepted.complete(it) }) {
                strategy.performGesture(gesture) { accepted.complete(true) }
            }
        }
        job.start()
        // Keep key-up and overlapping manual gestures responsive during a long swipe.
        return try {
            accepted.await()
        } catch (e: CancellationException) {
            job.cancel()
            throw e
        }
    }

    suspend fun startTap(x: Float, y: Float): Boolean {
        val tap = synchronized(lock) {
            if (closed || held != null || pending.isNotEmpty()) return false
            val settings = settingsFlow.value
            val strategy = backend(settings)
            reportBackend(strategy, settings)
            HeldTap(strategy.createTap()).also {
                held = it
                if (shouldShowGestures) visualizeTap(x, y)
            }
        }
        return stage(tap, Offset(x, y), TapSession::start)
    }

    suspend fun dragTap(fromX: Float, fromY: Float, toX: Float, toY: Float): Boolean {
        val tap = synchronized(lock) {
            val tap = held ?: return false
            if (tap.ending) return false
            if (shouldShowGestures) endVisualizeTap()
            tap
        }
        if (abs(fromX - toX) < dragEpsilon && abs(fromY - toY) < dragEpsilon) return true
        return stage(tap, Offset(toX, toY), TapSession::move, dragging = true)
    }

    suspend fun endTap(x: Float, y: Float): Boolean {
        val tap = synchronized(lock) {
            val tap = held ?: return false
            if (tap.ending) return false
            tap.ending = true
            endVisualizeTap()
            tap
        }
        return stage(tap, Offset(x, y), TapSession::end, ending = true)
    }

    private suspend fun stage(
        tap: HeldTap,
        local: Offset,
        dispatch: suspend TapSession.(Offset) -> Boolean,
        dragging: Boolean = false,
        ending: Boolean = false,
    ): Boolean {
        val point = dimensionsFlow.value.toScreen(local)
        val result = CompletableDeferred<Boolean>()
        val job = synchronized(lock) {
            if (held !== tap || tap.ending != ending) return false
            val previous = tap.lastStage
            operation(if (previous?.isActive == true) 2000L else 1000L, { ok ->
                try {
                    if (!ok || ending) release(tap, cancel = !ok)
                } finally {
                    result.complete(ok)
                }
            }) {
                previous?.join()
                if (synchronized(lock) { held !== tap }) false else tap.session.dispatch(point)
            }.also { tap.lastStage = it }
        }
        job.start()
        return try {
            result.await()
        } catch (e: CancellationException) {
            // Releasing a direction stops motion but need not release a held action key.
            if (!dragging) {
                job.cancel()
                release(tap, cancel = true)
            }
            throw e
        }
    }

    private fun release(tap: HeldTap, cancel: Boolean) {
        synchronized(lock) {
            if (held !== tap) return
            held = null
            endVisualizeTap()
        }
        if (cancel) tap.session.cancel()
    }

    fun cancelActiveGestures() {
        val jobs: List<Job>
        val tap: HeldTap?
        synchronized(lock) {
            _pendingSwipe.value = null
            jobs = pending.toList()
            tap = held
            held = null
            _gesturePaths.value = emptyList()
        }
        jobs.forEach { it.cancel() }
        tap?.session?.cancel()
    }

    fun cleanup() {
        synchronized(lock) { closed = true }
        cancelActiveGestures()
    }

    private fun visualizeScroll(
        direction: ScrollDirection,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        duration: Long
    ) {
        _gesturePaths.value = emptyList()
        val gestureId = "scroll_${System.currentTimeMillis()}_$direction"

        animateGesturePath(
            gestureId = gestureId,
            startPosition = Offset(startX, startY),
            endPosition = Offset(endX, endY),
            duration = duration,
            type = GestureType.SCROLL,
            pathsFlow = _gesturePaths,
            coroutineScope = serviceScope
        )
    }

    private fun visualizeTap(x: Float, y: Float) {
        _gesturePaths.value = emptyList()
        currentTapVisual = "tap_${System.currentTimeMillis()}"
        showStationaryGesture(
            gestureId = currentTapVisual,
            position = Offset(x, y),
            type = GestureType.TAP,
            pathsFlow = _gesturePaths
        )
    }

    private fun endVisualizeTap() {
        endStationaryGesture(
            gestureId = currentTapVisual,
            pathsFlow = _gesturePaths
        )
    }

    private fun visualizeZoomGesture(points: ZoomGeometry, duration: Long) {
        _gesturePaths.value = emptyList()
        val gestureId1 = "zoom_finger1_${System.currentTimeMillis()}"
        val gestureId2 = "zoom_finger2_${System.currentTimeMillis()}"

        animateGesturePath(
            gestureId = gestureId1,
            startPosition = points.firstStart,
            endPosition = points.firstEnd,
            duration = duration,
            type = GestureType.ZOOM_FINGER1,
            pathsFlow = _gesturePaths,
            coroutineScope = serviceScope
        )

        animateGesturePath(
            gestureId = gestureId2,
            startPosition = points.secondStart,
            endPosition = points.secondEnd,
            duration = duration,
            type = GestureType.ZOOM_FINGER2,
            pathsFlow = _gesturePaths,
            coroutineScope = serviceScope
        )
    }

    fun updateGestureVisibility(showGestures: Boolean) {
        shouldShowGestures = showGestures
    }
}
