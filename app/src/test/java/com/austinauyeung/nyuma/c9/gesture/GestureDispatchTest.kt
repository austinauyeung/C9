package com.austinauyeung.nyuma.c9.gesture

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation
import com.austinauyeung.nyuma.c9.gesture.api.FingerPath
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.api.GestureStrategy
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.api.TapSession
import com.austinauyeung.nyuma.c9.gesture.standard.DispatchResult
import com.austinauyeung.nyuma.c9.gesture.standard.accessibilityMotion
import com.austinauyeung.nyuma.c9.gesture.standard.awaitDispatch
import com.austinauyeung.nyuma.c9.gesture.util.GestureUtility
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureDispatchTest {
    @Test
    fun refusalCancellationAndTimeoutIgnoreDuplicateAndLateCallbacks() = runBlocking {
        var accepted = 0
        val notify = { accepted += 1 }
        assertEquals(DispatchResult.REFUSED, awaitDispatch(notify) { false })
        assertEquals(0, accepted)
        val result = awaitDispatch(notify) { complete ->
            complete(DispatchResult.CANCELLED)
            complete(DispatchResult.COMPLETED)
            true
        }
        assertEquals(DispatchResult.CANCELLED, result)
        lateinit var late: (DispatchResult) -> Unit
        assertNull(withTimeoutOrNull(100L) { awaitDispatch(notify) { late = it; true } })
        late(DispatchResult.COMPLETED)
        assertEquals(2, accepted)
    }

    @Test
    fun overlapWaitsForBothRequestsAndUsesTheActualSwipeDuration() = runBlocking {
        val fixture = Fixture(this)
        val backend = fixture.standard
        val manager = fixture.manager
        fixture.settings.value = fixture.settings.value.copy(scrollDuration = 100, allowOverlappingGestures = true)
        assertTrue(manager.performScroll(ScrollDirection.UP, startX = 25f, startY = 50f, duration = 500))
        val scroll = backend.motions.single()
        assertEquals(500L, scroll.duration)
        assertEquals(Offset(35f, 70f), scroll.first.start)
        assertTrue(scroll.timeoutMs > scroll.duration + scroll.pauseMs)
        assertTrue(manager.performZoom(true, 50f, 50f, Orientation.PORTRAIT))
        assertFalse(manager.isReady.value)
        backend.pending[1].complete(true)
        assertFalse(manager.isReady.value)
        backend.pending[0].complete(false)
        assertTrue(manager.isReady.value)
    }

    @Test
    fun unsupportedMotionDoesNotBlockImmediateTapAndFailedDownNeverGetsUp() = runBlocking {
        val fixture = Fixture(this)
        val manager = fixture.manager
        fixture.standard.supportsMotion = false
        assertFalse(manager.performScroll(ScrollDirection.LEFT))
        assertFalse(manager.performZoom(true, 0f, 0f, Orientation.LANDSCAPE_LEFT))
        assertTrue(manager.isReady.value)
        fixture.standard.allowDown = false
        assertFalse(manager.startTap(1f, 2f))
        assertFalse(manager.endTap(1f, 2f))
        assertEquals(listOf("DOWN", "CANCEL"), fixture.standard.events)
        fixture.standard.allowDown = true
        assertTrue(manager.startTap(1f, 2f))
        assertTrue(manager.endTap(1f, 2f))
        assertTrue(manager.isReady.value)
    }

    @Test
    fun holdPinsBackendAndEachStageConvertsLocalCoordinatesOnce() = runBlocking {
        val fixture = Fixture(this)
        val manager = fixture.manager
        manager.updateGestureVisibility(true)
        assertTrue(manager.startTap(10f, 20f))
        assertEquals(Offset(10f, 20f), manager.gesturePaths.value.single().currentPosition)
        fixture.settings.value = fixture.settings.value.copy(enableShizukuIntegration = true)
        assertTrue(manager.dragTap(10f, 20f, 25f, 35f))
        assertTrue(manager.endTap(25f, 35f))
        assertEquals(listOf("DOWN", "MOVE", "UP"), fixture.standard.events)
        assertEquals(listOf(Offset(20f, 40f), Offset(35f, 55f), Offset(35f, 55f)), fixture.standard.points)
        assertTrue(fixture.shizuku.events.isEmpty())
        assertEquals(listOf("Android accessibility (Shizuku disabled)"), fixture.backendChanges)
        assertTrue(manager.startTap(1f, 2f))
        assertEquals("Shizuku", fixture.backendChanges.last())
        manager.cancelActiveGestures()
        manager.cleanup()
        assertEquals(listOf("DOWN", "CANCEL"), fixture.shizuku.events)
        assertFalse(manager.startTap(1f, 2f))
    }

    @Test
    fun backendChangesIgnoreProbesBlockedGesturesAndRepeatedDispatches() = runBlocking {
        val fixture = Fixture(this)
        val manager = fixture.manager
        fixture.settings.value = fixture.settings.value.copy(enableShizukuIntegration = true)
        assertTrue(manager.supportsMotion())
        assertTrue(fixture.backendChanges.isEmpty())

        assertTrue(manager.performScroll(ScrollDirection.DOWN))
        fixture.shizuku.pending.single().complete(true)
        assertTrue(manager.performZoom(true, 50f, 50f, Orientation.PORTRAIT))
        fixture.shizuku.available = false
        assertFalse(manager.startTap(1f, 2f))
        assertFalse(manager.performScroll(ScrollDirection.UP))
        assertEquals(listOf("Shizuku"), fixture.backendChanges)
        fixture.shizuku.pending.last().complete(true)

        assertTrue(manager.startTap(1f, 2f))
        assertTrue(manager.endTap(1f, 2f))
        fixture.shizuku.available = true
        assertTrue(manager.performScroll(ScrollDirection.UP))
        fixture.shizuku.pending.last().complete(true)
        fixture.settings.value = fixture.settings.value.copy(overrideAndroid7 = true)
        assertFalse(manager.performScroll(ScrollDirection.DOWN))
        assertEquals(3, fixture.backendChanges.size)
        assertTrue(manager.startTap(1f, 2f))
        assertTrue(manager.endTap(1f, 2f))
        assertEquals(
            listOf(
                "Shizuku",
                "Android accessibility (Shizuku unavailable)",
                "Shizuku",
                "Android accessibility (Android 7 override)",
            ),
            fixture.backendChanges,
        )
    }

    @Test
    fun interruptionCancelsInFlightDownAndAnOldSwipeCannotUnlockItsReplacement() = runBlocking {
        val fixture = Fixture(this)
        val manager = fixture.manager
        fixture.standard.stall = true
        val start = async(start = CoroutineStart.UNDISPATCHED) { manager.startTap(9f, 2f) }
        manager.cancelActiveGestures()
        assertFalse(start.await())
        assertEquals(listOf("DOWN", "CANCEL"), fixture.standard.events)

        assertTrue(manager.performScroll(ScrollDirection.DOWN))
        manager.cancelActiveGestures()
        assertTrue(manager.performScroll(ScrollDirection.UP))
        fixture.standard.pending.first().complete(true)
        assertFalse(manager.isReady.value)
        fixture.standard.pending.last().complete(true)
        assertTrue(manager.isReady.value)
    }

    @Test
    fun stalledStageTimesOutAndReleasesTheNextTap() = runBlocking {
        val fixture = Fixture(this)
        fixture.standard.stall = true
        assertFalse(withTimeout(3000) { fixture.manager.startTap(5f, 5f) })
        assertTrue(fixture.manager.isReady.value)
        fixture.standard.stall = false
        assertTrue(fixture.manager.startTap(5f, 5f))
        assertTrue(fixture.manager.endTap(5f, 5f))
    }

    @Test
    fun repeatRechecksInputPriorityAfterThePreviousGestureFinishes() = runBlocking {
        val fixture = Fixture(this)
        assertTrue(fixture.manager.performScroll(ScrollDirection.DOWN))
        var held = true
        var checks = 0
        var calls = 0
        val job = GestureUtility.launchContinuousGesture(
            this, fixture.manager, 0, { held },
            beforeRepeat = {
                checks++
                held = false
            },
        ) {
            calls++
            false
        }
        yield()
        assertEquals(0, checks)
        fixture.standard.pending.single().complete(true)
        job.join()
        assertEquals(1, checks)
        assertEquals(0, calls)
    }

    @Test
    fun releaseDuringReadinessWaitSuppressesRepeat() = runBlocking {
        val fixture = Fixture(this)
        assertTrue(fixture.manager.performScroll(ScrollDirection.DOWN))
        var stillHeld = true
        var calls = 0
        val job = GestureUtility.launchContinuousGesture(this, fixture.manager, 0, { stillHeld }) {
            calls++
            false
        }
        yield()
        stillHeld = false
        fixture.standard.pending.single().complete(true)
        job.join()
        assertEquals(0, calls)
    }

    @Test
    fun segmentedEndpointsAreExactAndFixedStylesRequestTheSamePause() {
        val path = FingerPath(Offset(12.67f, 0f), Offset(31f, 132.464f))
        assertEquals(path.start, path.point(0, 17))
        assertEquals(path.end, path.point(17, 17))
        val fixed = MotionGesture(path, null, 500, GestureStyle.FIXED, smooth = true)
        assertEquals(50L, fixed.pauseMs)
        assertEquals(50L, fixed.copy(style = GestureStyle.FIXED_2).pauseMs)
        assertEquals(0L, fixed.copy(style = GestureStyle.INERTIA).pauseMs)
        assertTrue(fixed.timeoutMs > fixed.copy(smooth = false).timeoutMs)
    }

    @Test
    fun fixed2ReservesTheLastPixelAndPauseWithinTheScrollDuration() {
        val start = Offset(360.5f, 640.25f)
        for (end in listOf(Offset(0f, start.y), Offset(719f, start.y), Offset(start.x, 0f), Offset(start.x, 1279f))) {
            for (duration in listOf(100L, 300L, 500L)) {
                val swipe = MotionGesture(FingerPath(start, end), null, duration, GestureStyle.FIXED_2, smooth = true)
                val motion = checkNotNull(swipe.accessibilityMotion(touchSlopPx = 16))
                val move = motion.fingers.single()
                val release = checkNotNull(motion.release)
                assertEquals(start, move.start)
                assertEquals(move.end, release.start)
                assertEquals(end, release.end)
                assertEquals(1f, (end - move.end).getDistance(), 0.001f)
                assertEquals((end - start).getDistance() - 1f, (move.end - start).getDistance(), 0.001f)
                assertEquals(49L, motion.releaseDelayMs)
                assertEquals(duration, motion.moveMs + motion.releaseDelayMs + 1L)
            }
        }
    }

    @Test
    fun legacySamplingKeepsMovementAfterScrollInterceptionForFastSwipes() {
        val path = FingerPath(Offset(120f, 160f), Offset(120f, 64f))
        for (style in GestureStyle.entries) {
            val swipe = MotionGesture(path, null, 100L, style, smooth = false)
            val motion = checkNotNull(swipe.accessibilityMotion(8))
            val split = checkNotNull(motion.splitForLegacySampling(8))
            assertEquals(2, split.size)
            assertEquals(path.start, split.first().start)
            assertEquals(split.first().end, split.last().start)
            assertTrue((split.first().end - path.start).getDistance() > 8f)
            assertEquals(motion.fingers.single().end, split.last().end)
            assertEquals(path.end, motion.release?.end ?: split.last().end)
        }
    }

    @Test
    fun legacySamplingSplitsOnlyWhenNecessaryAndKeepsBothSegmentsMoving() {
        val path = FingerPath(Offset(120f, 160f), Offset(120f, 150f))
        val swipe = MotionGesture(path, null, 300L, GestureStyle.FIXED, smooth = true)
        val split = checkNotNull(swipe.accessibilityMotion(8)?.splitForLegacySampling(8))
        assertEquals(Offset(120f, 151f), split.first().end)
        assertEquals(path.end, split.last().end)
        assertNull(swipe.copy(style = GestureStyle.FIXED_2).accessibilityMotion(8)?.splitForLegacySampling(8))
        val longer = path.copy(end = Offset(120f, 144f))
        assertNull(swipe.copy(first = longer).accessibilityMotion(8)?.splitForLegacySampling(8))
        assertNull(swipe.copy(second = longer).accessibilityMotion(8)?.splitForLegacySampling(8))
    }

    @Test
    fun smoothingNeverSplitsAShortSwipeIntoStationaryContinuations() {
        for (style in GestureStyle.entries) {
            val tiny = FingerPath(Offset(160f, 240f), Offset(160f, 225.6f))
            val swipe = MotionGesture(tiny, null, 300L, style, smooth = true)
            assertEquals(1, checkNotNull(swipe.accessibilityMotion(8)).steps(true, 8))

            val large = tiny.copy(end = Offset(160f, 0f))
            val motion = checkNotNull(swipe.copy(first = large).accessibilityMotion(8))
            assertEquals(1, motion.steps(false, 8))
            val steps = motion.steps(true, 8)
            assertTrue(steps > 1)
            val path = motion.fingers.single()
            assertTrue((path.point(1, steps) - path.start).getDistance() > 8f)
        }
    }

    @Test
    fun smoothingUsesTheMovingPinchFingerAndKeepsEachStepAtLeastOnePixel() {
        val pinned = FingerPath(Offset.Zero, Offset.Zero)
        val moving = FingerPath(Offset(160f, 249.6f), Offset(160f, 264f))
        val pinch = MotionGesture(pinned, moving, 500L, GestureStyle.FIXED, smooth = true)
        val motion = checkNotNull(pinch.accessibilityMotion(8))
        val steps = motion.steps(true, 8)
        assertTrue(steps in 2..14)
        for (step in 1..steps) {
            assertTrue((moving.point(step, steps) - moving.point(step - 1, steps)).getDistance() >= 1f)
        }
    }

    @Test
    fun fixed2RequiresEnoughDistanceAndTimeToMoveBeforeRelease() {
        val path = FingerPath(Offset(100f, 18f), Offset(100f, 0f))
        val swipe = MotionGesture(path, null, 100L, GestureStyle.FIXED_2, smooth = false)
        assertEquals(Offset(100f, 1f), swipe.accessibilityMotion(16)?.release?.start)
        assertNull(swipe.accessibilityMotion(17))
        assertNull(swipe.copy(first = FingerPath(path.start, path.start)).accessibilityMotion(0))
        assertNull(swipe.copy(duration = swipe.pauseMs).accessibilityMotion(16))
    }

    @Test
    fun fixed1InertiaAndPinchesKeepTheirOriginalPathsAndTiming() {
        val path = FingerPath(Offset(10f, 20f), Offset(100f, 200f))
        val fixed = MotionGesture(path, null, 300L, GestureStyle.FIXED, smooth = false)
        val pinch = fixed.copy(second = FingerPath(path.end, path.start))
        val flick = fixed.copy(style = GestureStyle.INERTIA)
        for (gesture in listOf(fixed, flick, pinch, pinch.copy(style = GestureStyle.FIXED_2))) {
            val motion = checkNotNull(gesture.accessibilityMotion(16))
            assertEquals(listOfNotNull(gesture.first, gesture.second), motion.fingers)
            assertEquals(gesture.duration, motion.moveMs)
            assertNull(motion.release)
            assertEquals(0L, motion.releaseDelayMs)
        }
    }

    private class Fixture(scope: CoroutineScope) {
        val standard = Backend()
        val shizuku = Backend()
        val backendChanges = mutableListOf<String>()
        val settings = MutableStateFlow(OverlaySettings(enableShizukuIntegration = false))
        val manager = GestureManager(
            standard, shizuku, settings, MutableStateFlow(ScreenDimensions(120, 240, 10, 20)),
            scope, Dispatchers.Unconfined,
            onBackendChanged = { backendChanges.add(it) },
        )
    }

    private class Backend : GestureStrategy {
        override var available = true
        override var supportsMotion = true
        var allowDown = true
        var stall = false
        val events = mutableListOf<String>()
        val points = mutableListOf<Offset>()
        val motions = mutableListOf<MotionGesture>()
        val pending = mutableListOf<CompletableDeferred<Boolean>>()

        override suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean {
            motions.add(gesture)
            val completion = CompletableDeferred<Boolean>()
            pending.add(completion)
            onAccepted()
            return completion.await()
        }

        override fun createTap() = object : TapSession {
            override suspend fun start(point: Offset): Boolean {
                events.add("DOWN")
                points.add(point)
                if (stall) awaitCancellation()
                return allowDown
            }

            override suspend fun move(point: Offset): Boolean {
                events.add("MOVE")
                points.add(point)
                return true
            }

            override suspend fun end(point: Offset): Boolean {
                events.add("UP")
                points.add(point)
                return true
            }

            override fun cancel() {
                events.add("CANCEL")
            }
        }
    }
}
