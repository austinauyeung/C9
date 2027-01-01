package com.austinauyeung.nyuma.c9

import androidx.compose.ui.geometry.Offset
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.control.ButtonAction
import com.austinauyeung.nyuma.c9.core.control.GestureRepeater
import com.austinauyeung.nyuma.c9.core.control.InputQueue
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.api.GestureStrategy
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.ScrollTuning
import com.austinauyeung.nyuma.c9.settings.domain.editScrollTuning
import com.austinauyeung.nyuma.c9.settings.domain.minimumQuickSwipePixels
import com.austinauyeung.nyuma.c9.settings.domain.scrollTuning
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.settings.ui.gesture.accelerationDurations
import com.austinauyeung.nyuma.c9.settings.ui.gesture.accelerationStartTimes
import com.austinauyeung.nyuma.c9.settings.ui.gesture.edgeTimeOptions
import com.austinauyeung.nyuma.c9.settings.ui.gesture.includingSaved
import com.austinauyeung.nyuma.c9.settings.ui.gesture.quickSwipePercents
import com.austinauyeung.nyuma.c9.settings.ui.gesture.quickWindowOptions
import com.austinauyeung.nyuma.c9.settings.ui.gesture.scrollDurations
import com.austinauyeung.nyuma.c9.settings.ui.gesture.scrollPercents
import com.austinauyeung.nyuma.c9.settings.ui.gesture.withinLimits
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicalScrollTest {
    private val down = ButtonAction.Scroll(ScrollDirection.DOWN)
    private val up = ButtonAction.Scroll(ScrollDirection.UP)
    private val point = Offset(250f, 800f)

    private class Fixture(
        scope: CoroutineScope, config: OverlaySettings, var touchSlop: Int = 0,
    ) : GestureStrategy {
        var longPressMs = 400
        val swipes = mutableListOf<MotionGesture>()
        val repeated = CompletableDeferred<Unit>()
        val settings = MutableStateFlow(config)
        val dimensions = MutableStateFlow(ScreenDimensions(500, 1000))
        val manager = GestureManager(
            this, this, settings, dimensions, scope, Dispatchers.Unconfined, { touchSlop }, { longPressMs },
        )
        val repeater = GestureRepeater(scope, manager, settings) { 2_000L }

        override suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean {
            swipes += gesture
            if (swipes.size == 2) {
                repeated.complete(Unit)
                return false // End the repeat loop deterministically.
            }
            onAccepted()
            return true
        }

        override fun createTap() = error("Unexpected tap")
    }

    @Test
    fun onlyContinuousAndSwipeOnReleaseAreSelectable() {
        val preferences = mutablePreferencesOf()
        assertEquals(ScrollHoldMode.REPEAT, SettingsCodec.decode(preferences).scrollHoldMode)
        val key = stringPreferencesKey("scroll_hold_mode")
        preferences[key] = "ACCELERATE_FROM_PRESS"
        val migrated = SettingsCodec.decode(preferences) { error(it) }
        assertEquals(ScrollHoldMode.REPEAT, migrated.scrollHoldMode)
        SettingsCodec.write(preferences, migrated)
        assertNull(preferences[key])
        assertEquals(listOf(ScrollHoldMode.REPEAT, ScrollHoldMode.SWIPE_ON_RELEASE), ScrollHoldMode.entries)
        for (mode in ScrollHoldMode.entries.reversed()) {
            SettingsCodec.write(preferences, OverlaySettings(scrollHoldMode = mode))
            assertEquals(mode, SettingsCodec.decode(preferences).scrollHoldMode)
        }
    }

    @Test
    fun scrollLimitsKeepTheSameStepsEvenWhenOnlyOneOrTwoChoicesRemain() {
        assertEquals(listOf(100L, 200L, 300L, 400L, 500L), scrollDurations)
        assertEquals((10..100 step 10).toList(), scrollPercents)
        for (duration in scrollDurations) {
            assertEquals(scrollDurations.filter { it <= duration }, scrollDurations.withinLimits(max = duration))
            assertEquals(scrollDurations.filter { it >= duration }, scrollDurations.withinLimits(min = duration))
        }
        for (percent in scrollPercents) {
            assertEquals(scrollPercents.filter { it <= percent }, scrollPercents.withinLimits(max = percent))
            assertEquals(scrollPercents.filter { it >= percent }, scrollPercents.withinLimits(min = percent))
        }
        assertEquals(listOf(100L, 200L, 300L, 310L), scrollDurations.withinLimits(max = 310L))
        assertEquals(listOf(310L, 400L, 500L), scrollDurations.withinLimits(min = 310L))
        assertEquals(listOf(10, 20, 27), scrollPercents.withinLimits(max = 27))
        assertEquals(listOf(95, 100), scrollPercents.withinLimits(min = 95))
    }

    @Test
    fun accelerationPresetsRetainEveryEarlierStopWithoutRoundingTheSavedTiming() {
        val times = (0L..3000L step 300L).toList()
        assertEquals(times, accelerationStartTimes)
        assertEquals(times, accelerationDurations)
        assertTrue(OverlaySettings.DEFAULT.continuousScrollAccelerationStart in times)
        assertTrue(OverlaySettings.DEFAULT.continuousScrollAccelerationDuration in times)
        // Includes v3.0.4's 200 ms stops as well as intermediate 50 ms selections.
        for (saved in 0L..3000L step 50L) {
            val choices = times.includingSaved(saved)
            assertEquals((times + saved).distinct().sorted(), choices)
            assertTrue(choices.size in 11..12)
        }
    }

    @Test
    fun editingScrollDistanceKeepsLegacyCursorAndRepeatTimings() {
        for (advanced in listOf(false, true)) {
            for (ms in 0L..3000L step 200L) {
                val old = OverlaySettings(
                    cursorSpeed = 9, cursorAcceleration = 6,
                    cursorAccelerationStart = 200L, cursorAccelerationDuration = 700L,
                    useAdvancedScrolling = advanced,
                    continuousScrollAccelerationStart = ms,
                    continuousScrollAccelerationDuration = 3000L - ms,
                )
                val prefs = mutablePreferencesOf()
                SettingsCodec.write(prefs, old)
                val loaded = SettingsCodec.decode(prefs).sanitized()
                assertEquals(old, loaded)
                val edited = loaded.editScrollTuning(ScrollHoldMode.REPEAT) { it.copy(distance = 0.8f) }
                SettingsCodec.write(prefs, edited)
                val restored = SettingsCodec.decode(prefs).sanitized()
                assertEquals(old.copy(
                    useAdvancedScrolling = true,
                    continuousScrollMultiplier = 0.8f,
                    continuousScrollDuration = if (advanced) old.continuousScrollDuration else old.scrollDuration,
                ), restored)
            }
        }
    }

    @Test
    fun inactiveLegacyTargetsStayInactiveWhenEditingAnotherScrollSetting() {
        val old = OverlaySettings(
            useAdvancedScrolling = false,
            continuousScrollDuration = 200L, continuousScrollMultiplier = 0.9f,
            edgeScrollDuration = 400L, edgeScrollMultiplier = 0.2f,
        )
        val prefs = mutablePreferencesOf()
        SettingsCodec.write(prefs, old)
        val key = booleanPreferencesKey("use_custom_edge_scrolling")
        assertNull(prefs[key])
        val restored = SettingsCodec.decode(prefs).sanitized()
        assertEquals(old, restored)
        assertEquals(500L, restored.effectiveEdgeScrollDuration)
        assertEquals(0.1f, restored.effectiveEdgeScrollMultiplier, 0f)
        val timing = restored.editScrollTuning(ScrollHoldMode.REPEAT) { it.copy(startMs = 600L) }
        assertEquals(old.copy(continuousScrollAccelerationStart = 600L), timing)

        val faster = restored.editScrollTuning(ScrollHoldMode.REPEAT) { it.copy(duration = 100L) }
        SettingsCodec.write(prefs, faster)
        assertEquals(false, prefs[key])
        val repeatOnly = SettingsCodec.decode(prefs).sanitized()
        assertEquals(faster, repeatOnly)
        assertEquals(500L, repeatOnly.effectiveEdgeScrollDuration)
        assertEquals(0.1f, repeatOnly.effectiveEdgeScrollMultiplier, 0f)

        val edgeOnly = restored.withEdgeScroll(duration = 300L)
        SettingsCodec.write(prefs, edgeOnly)
        assertEquals(true, prefs[key])
        val edge = SettingsCodec.decode(prefs).sanitized()
        assertEquals(restored.scrollTuning(ScrollHoldMode.REPEAT), edge.scrollTuning(ScrollHoldMode.REPEAT))
        assertEquals(300L, edge.effectiveEdgeScrollDuration)
        assertEquals(0.1f, edge.effectiveEdgeScrollMultiplier, 0f)
        assertEquals(500L, restored.withEdgeScroll(multiplier = 0.3f).effectiveEdgeScrollDuration)
    }

    @Test
    fun disablingRepeatAccelerationDoesNotDisableActiveLegacyEdgeTargets() {
        val old = OverlaySettings(
            useAdvancedScrolling = true, edgeScrollDuration = 400L, edgeScrollMultiplier = 0.2f,
        )
        val prefs = mutablePreferencesOf()
        SettingsCodec.write(prefs, old)
        assertNull(prefs[booleanPreferencesKey("use_custom_edge_scrolling")])
        val restored = SettingsCodec.decode(prefs).sanitized()
        assertEquals(old, restored)
        val fixed = restored.editScrollTuning(ScrollHoldMode.REPEAT) {
            it.copy(duration = old.scrollDuration, distance = old.scrollMultiplier)
        }
        SettingsCodec.write(prefs, fixed)
        val result = SettingsCodec.decode(prefs).sanitized()
        assertTrue(!result.useAdvancedScrolling)
        assertEquals(400L, result.effectiveEdgeScrollDuration)
        assertEquals(0.2f, result.effectiveEdgeScrollMultiplier, 0f)
        SettingsCodec.write(prefs, old)
        assertNull(prefs[booleanPreferencesKey("use_custom_edge_scrolling")])
    }

    @Test
    fun releaseSlidersOfferShortListsWithoutLosingTheDefaultsOrLimits() {
        val defaults = ScrollTuning()
        assertEquals(listOf(1, 2, 3, 4, 5, 10, 15, 20, 25, 30), quickSwipePercents)
        assertTrue(OverlaySettings.DEFAULT.quickSwipePercent in quickSwipePercents)
        assertEquals(listOf(150L, 400L, 600L, 800L, 1000L), edgeTimeOptions(defaults.startMs))
        assertEquals(
            listOf(0L, 50L, 100L, 150L, 200L, 300L, 400L, 600L, 800L),
            quickWindowOptions(defaults.edgeTimeMs),
        )
        for (ms in 0L..GestureConstants.MAX_TIME_TO_EDGE_MS) {
            val times = edgeTimeOptions(ms)
            assertTrue(times.size in 1..5)
            assertEquals(ms, times.first())
            assertEquals(1000L, times.last())
            assertTrue(times.zipWithNext().all { (a, b) -> a < b })
            if (ms <= defaults.edgeTimeMs) assertTrue(defaults.edgeTimeMs in times)

            val windows = quickWindowOptions(ms)
            assertTrue(windows.size in 1..10)
            assertEquals(0L, windows.first())
            assertEquals(ms, windows.last())
            assertTrue(windows.zipWithNext().all { (a, b) -> a < b })
            if (ms >= defaults.startMs) assertTrue(defaults.startMs in windows)
        }
        assertEquals(listOf(1000L), edgeTimeOptions(3000L))
        assertEquals(listOf(0L), quickWindowOptions(0L))
    }

    @Test
    fun oldReleaseTimingsFitOneSecondWithoutChangingContinuousScrolling() {
        val release = ScrollHoldMode.SWIPE_ON_RELEASE
        for (window in listOf(150L, 450L, 1000L, 2500L)) {
            val old = OverlaySettings(
                releaseTuning = ScrollTuning(200L, 0.5f, window, 1800L),
                continuousScrollAccelerationStart = 2000L,
                continuousScrollAccelerationDuration = 3000L,
            )
            val prefs = mutablePreferencesOf()
            SettingsCodec.write(prefs, old)
            val restored = SettingsCodec.decode(prefs).sanitized()
            val limited = restored.scrollTuning(release)
            assertEquals(1000L, limited.edgeTimeMs)
            assertEquals(minOf(1000L, window), limited.startMs)
            assertEquals(200L, limited.duration)
            assertEquals(old.scrollTuning(release), limited)
            assertEquals(restored, restored.sanitized())
            assertEquals(2000L, restored.continuousScrollAccelerationStart)
            assertEquals(3000L, restored.continuousScrollAccelerationDuration)
        }
    }

    @Test
    fun slidersPreserveTheOtherModeAndDefaultRepeatsStayFixed() {
        val repeat = ScrollHoldMode.REPEAT
        val release = ScrollHoldMode.SWIPE_ON_RELEASE
        val base = OverlaySettings()
        val fixed = base.scrollTuning(repeat)
        assertEquals(base.scrollDuration, fixed.duration)
        assertEquals(base.scrollMultiplier, fixed.distance)
        val faster = base.editScrollTuning(repeat) { it.copy(duration = 200L, distance = 0.7f) }
        assertTrue(faster.useAdvancedScrolling)
        assertEquals(ScrollTuning(), faster.scrollTuning(release))
        val custom = ScrollTuning(duration = 150L, startMs = 450L, rampMs = 500L)
        val both = faster.editScrollTuning(release) { custom }.copy(quickSwipePercent = 1)
        val preferences = mutablePreferencesOf()
        SettingsCodec.write(preferences, both)
        val restored = SettingsCodec.decode(preferences).sanitized()
        assertEquals(1, restored.quickSwipePercent)
        assertEquals(custom, restored.scrollTuning(release))
        assertEquals(faster.scrollTuning(repeat), restored.scrollTuning(repeat))
        assertTrue(!restored.editScrollTuning(repeat) { fixed }.useAdvancedScrolling)
        SettingsCodec.write(preferences, base)
        assertNull(SettingsCodec.decode(preferences).releaseTuning)
        assertEquals(3, SettingsCodec.decode(preferences).quickSwipePercent)
    }

    @Test
    fun releaseLimitsAreIndependentOfRepeatTargetsAndLegacyCaps() {
        val release = ScrollHoldMode.SWIPE_ON_RELEASE
        val legacy = OverlaySettings(useAdvancedScrolling = true, releaseTuning = ScrollTuning(200L, 0.5f, 150L, 850L))
        assertEquals(800L, legacy.scrollTuning(release).edgeTimeMs)
        assertEquals(200L, legacy.scrollTuning(release).duration)
        assertEquals(1f, legacy.scrollTuning(release).distance, 0f)
        val custom = legacy.copy(releaseTuning = ScrollTuning(200L, 0.4f, 250L, 1200L))
        assertEquals(1000L, custom.scrollTuning(release).edgeTimeMs)
        val preferences = mutablePreferencesOf()
        SettingsCodec.write(preferences, custom)
        assertEquals(custom.releaseTuning, SettingsCodec.decode(preferences).releaseTuning)
        val invalid = ScrollTuning(8000L, Float.NaN, -50L, 9000L)
        val safe = legacy.copy(releaseTuning = invalid, quickSwipePercent = -30).sanitized()
        assertEquals(ScrollTuning(safe.scrollDuration, 1f, 0L, 1000L), safe.releaseTuning)
        assertEquals(1, safe.quickSwipePercent)
        assertEquals(30, safe.copy(quickSwipePercent = 100).sanitized().quickSwipePercent)
    }

    @Test
    fun windowEditsPreserveTheDeadlineAndExplicitOneSecondSettingsRoundTrip() {
        val tuning = ScrollTuning().withQuickWindow(350L)
        assertEquals(800L, tuning.edgeTimeMs)
        assertEquals(450L, tuning.rampMs)
        assertEquals(800L, tuning.withQuickWindow(1600L).startMs)
        assertEquals(0L, tuning.withEdgeTime(100L).rampMs)
        val longer = ScrollTuning().withEdgeTime(1000L)
        assertEquals(longer, ScrollTuning().withEdgeTime(3150L))
        assertEquals(1000L, longer.withQuickWindow(2000L).startMs)
        assertEquals(0L, longer.withQuickWindow(2000L).rampMs)
        val prefs = mutablePreferencesOf()
        SettingsCodec.write(prefs, OverlaySettings(releaseTuning = longer))
        assertEquals(longer, SettingsCodec.decode(prefs).scrollTuning(ScrollHoldMode.SWIPE_ON_RELEASE))
    }

    @Test
    fun swipeDurationInheritsTheOldQuickValueAndStaysIndependentOfRepeats() {
        val key = longPreferencesKey("swipe_duration")
        val prefs = mutablePreferencesOf(longPreferencesKey("scroll_duration") to 400L)
        val old = SettingsCodec.decode(prefs).sanitized()
        assertEquals(400L, old.swipeDuration)
        val custom = old.copy(swipeDuration = 200L, releaseTuning = ScrollTuning(startMs = 200L, rampMs = 600L))
        SettingsCodec.write(prefs, custom)
        val restored = SettingsCodec.decode(prefs).sanitized()
        assertEquals(custom, restored)
        assertEquals(400L, restored.scrollDuration)
        assertEquals(old.edgeScrollDuration, restored.edgeScrollDuration)
        assertEquals(old.scrollTuning(ScrollHoldMode.REPEAT), restored.scrollTuning(ScrollHoldMode.REPEAT))
        SettingsCodec.write(prefs, restored.copy(scrollDuration = 100L))
        assertEquals(200L, SettingsCodec.decode(prefs).sanitized().swipeDuration)
        SettingsCodec.write(prefs, old)
        assertNull(prefs[key])
        assertEquals(old, SettingsCodec.decode(prefs).sanitized())
        assertEquals(100L, old.copy(swipeDuration = -1L).sanitized().swipeDuration)
        assertEquals(500L, old.copy(swipeDuration = 999L).sanitized().swipeDuration)
    }

    @Test
    fun onlyDistanceChangesAcrossTheQuickWindowRampAndFullHold() = runBlocking {
        val prefs = mutablePreferencesOf()
        val legacy = OverlaySettings(
            scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, scrollDuration = 400L,
            releaseTuning = ScrollTuning(duration = 100L, startMs = 200L, rampMs = 600L),
        )
        SettingsCodec.write(prefs, legacy)
        val restored = SettingsCodec.decode(prefs).sanitized()
        assertEquals(400L, restored.swipeDuration)
        for (ms in 100L..500L step 100L) {
            for ((held, y) in listOf(60L to 770f, 200L to 770f, 500L to 385f, 800L to 0f)) {
                val f = Fixture(this, restored.copy(swipeDuration = ms))
                f.repeater.scroll(down, 1000L, false) { point }
                f.repeater.release(down, 1000L + held)
                val swipe = f.swipes.single()
                assertEquals(ms, swipe.duration)
                assertEquals(y, swipe.first.end.y, 0.01f)
                f.manager.cleanup()
            }
        }
    }

    @Test
    fun queuedTapsUseEventTimesAndReleaseExactlyOnce() = runBlocking {
        for (held in listOf(-50L, 90L, 150L, 475L, 800L, 8000L)) {
            val f = Fixture(this, OverlaySettings(scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE))
            val done = CompletableDeferred<Unit>()
            val queue = InputQueue(this, { active ->
                if (!active) done.complete(Unit)
                true
            }, { action, pressed, time ->
                if (pressed) {
                    f.repeater.scroll(down, time, false) { point }
                    assertTrue(f.swipes.isEmpty())
                } else f.repeater.release(action, time)
            }, { throw it })
            try {
                queue.enqueue(down, true, 300L)
                queue.enqueue(down, true, 800L)
                queue.enqueue(down, false, 300L + held)
                queue.enqueue(down, false, 20_000L)
                withTimeout(2000) { done.await() }
                val swipe = f.swipes.single()
                assertEquals(point, swipe.first.start)
                assertEquals(300L, swipe.duration)
                val expectedY = when {
                    held <= 150L -> 770f // a quick press moves 3% of 1000 pixels
                    held == 475L -> 385f // halfway between the quick endpoint and the top
                    else -> 0f
                }
                assertEquals(expectedY, swipe.first.end.y, 0.01f)
            } finally {
                queue.close()
                f.manager.cleanup()
            }
        }
    }

    @Test
    fun bothNearAndFarEdgesTakeExactlyTheSameHoldTime() = runBlocking {
        val dim = ScreenDimensions(500, 1000, 16, 27)
        val points = listOf(Offset(20f, 35f), Offset(250f, 500f), Offset(478f, 961f))
        for (anchor in points) for (natural in listOf(false, true)) for (direction in ScrollDirection.entries) {
            val action = ButtonAction.Scroll(direction)
            val f = Fixture(this, OverlaySettings(
                scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, useNaturalScrolling = natural,
            ))
            f.dimensions.value = dim
            val edge = when (direction) {
                ScrollDirection.DOWN -> Offset(anchor.x, if (natural) 999f else 0f)
                ScrollDirection.UP -> Offset(anchor.x, if (natural) 0f else 999f)
                ScrollDirection.RIGHT -> Offset(if (natural) 499f else 0f, anchor.y)
                ScrollDirection.LEFT -> Offset(if (natural) 0f else 499f, anchor.y)
            }
            f.repeater.scroll(action, 1000L, false) { anchor }
            val preview = checkNotNull(f.manager.pendingSwipe.value)
            val quick = preview.target(preview.progressAt(1080L))
            val gap = (edge - anchor).getDistance()
            val limit = if (edge.x == anchor.x) 30f else 15f
            assertEquals(minOf(limit, gap / 2f), (quick - anchor).getDistance(), 0.001f)
            assertTrue((edge - preview.target(preview.progressAt(1799L))).getDistance() >= 1f)
            assertEquals(edge, preview.target(preview.progressAt(1800L)))
            assertEquals(edge, preview.target(preview.progressAt(8000L)))
            assertTrue(f.swipes.isEmpty())
            f.repeater.release(action, 1800L)
            val actual = f.swipes.single()
            assertEquals(dim.toScreen(anchor), actual.first.start)
            assertEquals(dim.toScreen(edge), actual.first.end)
        }
    }

    @Test
    fun onePercentWorksAndThePreviewCapsAnOldLongHoldAtOneSecond() = runBlocking {
        val f = Fixture(this, OverlaySettings(
            scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE,
            quickSwipePercent = 1, scrollMultiplier = 0.8f,
            releaseTuning = ScrollTuning(200L, 0.8f, 250L, 1200L),
        ))
        f.repeater.scroll(down, 10L, true) { point }
        val preview = checkNotNull(f.manager.pendingSwipe.value)
        assertEquals(Offset(250f, 790f), preview.target(0f))
        assertTrue(preview.progressAt(1009L) < 1f)
        assertEquals(1f, preview.progressAt(1010L), 0f)
        f.repeater.release(down, 100L)
        assertEquals(Offset(250f, 790f), f.swipes.single().first.end)
    }

    @Test
    fun shortShizukuSwipesLeaveMovementAfterTouchSlop() = runBlocking {
        val settings = OverlaySettings(
            scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, enableShizukuIntegration = true,
            swipeDuration = 100L, quickSwipePercent = 1,
        )
        assertEquals(20, settings.minimumQuickSwipePixels(12))
        assertEquals(14, settings.copy(enableShizukuIntegration = false).minimumQuickSwipePixels(12))
        val medium = settings.copy(swipeDuration = 200L)
        assertEquals(16, medium.minimumQuickSwipePixels(12))
        assertEquals(21, medium.minimumQuickSwipePixels(16))
        assertEquals(18, medium.copy(enableShizukuIntegration = false).minimumQuickSwipePixels(16))
        for (duration in listOf(300L, 400L, 500L)) {
            assertEquals(14, settings.copy(swipeDuration = duration).minimumQuickSwipePixels(12))
        }
        for (slop in listOf(8, 12, 16, 24)) {
            val f = Fixture(this, settings, touchSlop = slop)
            val length = settings.minimumQuickSwipePixels(slop)
            val steps = GestureConstants.calculateSteps(settings.swipeDuration)
            assertTrue(length * (steps - 2) / steps > slop)
            f.repeater.scroll(down, 0L, true) { point }
            val preview = checkNotNull(f.manager.pendingSwipe.value)
            assertEquals(point - Offset(0f, length.toFloat()), preview.target(0f))
            assertEquals(Offset(point.x, 0f), preview.target(1f))
            f.repeater.release(down, 80L)
            assertEquals(preview.target(0f), f.swipes.single().first.end)
            assertEquals(100L, f.swipes.single().duration)
        }
    }

    @Test
    fun tinyPressesClearTheDeviceTouchThresholdOrSendNothing() = runBlocking {
        val config = OverlaySettings(scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, quickSwipePercent = 1)
        for (anchorY in listOf(0f, 5f, 16f, 18f, 20f, 500f)) {
            val f = Fixture(this, config, touchSlop = 16)
            val anchor = Offset(250f, anchorY)
            f.repeater.scroll(down, 100L, true) { anchor }
            val pending = f.manager.pendingSwipe.value
            f.repeater.release(down, 150L)
            if (anchorY <= 18f) {
                assertNull(pending)
                assertTrue(f.swipes.isEmpty())
            } else {
                val expected = Offset(anchor.x, anchorY - 18f)
                assertEquals(expected, checkNotNull(pending).target(0f))
                assertEquals(expected, f.swipes.single().first.end)
                assertEquals(Offset(anchor.x, 0f), pending.target(pending.progressAt(900L)))
            }
        }
    }

    @Test
    fun continuousScrollRequiresRoomForASwipeEvenAtTheLastPixel() = runBlocking {
        for (style in GestureStyle.entries) for (natural in listOf(false, true)) {
            val f = Fixture(this, OverlaySettings(gestureStyle = style, useNaturalScrolling = natural), touchSlop = 16)
            val edge = if (natural) 499f else 0f
            val inward = if (natural) -1f else 1f
            val right = ButtonAction.Scroll(ScrollDirection.RIGHT)
            for (gap in listOf(0f, 1f, 16f, 17f)) {
                f.repeater.scroll(right, 100L, true) { Offset(edge + inward * gap, 250f) }
                f.repeater.release(right, 150L)
            }
            assertTrue(f.swipes.isEmpty())
            assertTrue(f.manager.isReady.value)
            f.repeater.scroll(right, 200L, true) { Offset(edge + inward * 18f, 250f) }
            f.repeater.release(right, 250L)
            assertEquals(Offset(edge, 250f), f.swipes.single().first.end)
            f.manager.cleanup()
        }
    }

    @Test
    fun tinySlowSwipesClearTouchSlopBeforeALongPressWithoutMovingTheTarget() = runBlocking {
        for (style in GestureStyle.entries) {
            val settings = OverlaySettings(
                scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, gestureStyle = style,
                swipeDuration = 500L, quickSwipePercent = 1,
            )
            for ((timeout, held, expectedMs) in listOf(
                Triple(400, 70L, 300L), Triple(800, 70L, 500L), Triple(400, 900L, 500L),
            )) {
                val f = Fixture(this, settings, touchSlop = 16)
                f.repeater.scroll(down, 0L, true) { point }
                f.longPressMs = timeout
                val preview = checkNotNull(f.manager.pendingSwipe.value)
                f.repeater.release(down, held)
                val path = f.swipes.single()
                assertEquals(preview.target(preview.progressAt(held)), path.first.end)
                assertEquals(expectedMs, path.duration)
                assertEquals(style, path.style)
                assertEquals(500L, f.settings.value.swipeDuration)
            }
        }
    }

    @Test
    fun clippedContinuousSwipesUseTheRemainingTravelForLongPressProtection() = runBlocking {
        val f = Fixture(this, OverlaySettings(scrollDuration = 500L), touchSlop = 8)
        assertTrue(f.manager.performScroll(ScrollDirection.DOWN, 250f, 10f))
        assertEquals(300L, f.swipes.single().duration)
        assertEquals(Offset(250f, 0f), f.swipes.single().first.end)
    }

    @Test
    fun changingDisplayDensityRefreshesBothThePreviewAndTheDispatchGuard() = runBlocking {
        val settings = OverlaySettings(scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, quickSwipePercent = 1)
        val f = Fixture(this, settings, touchSlop = 16)
        f.repeater.scroll(down, 100L, true) { point }
        assertEquals(Offset(250f, 782f), checkNotNull(f.manager.pendingSwipe.value).target(0f))

        // An already armed short swipe must not become a tap after a Display size change.
        f.touchSlop = 20
        f.repeater.release(down, 150L)
        assertNull(f.manager.pendingSwipe.value)
        assertTrue(f.swipes.isEmpty())
        assertFalse(f.manager.performScroll(ScrollDirection.DOWN, 250f, 18f))

        f.repeater.scroll(down, 200L, true) { point }
        assertEquals(Offset(250f, 778f), checkNotNull(f.manager.pendingSwipe.value).target(0f))
        f.repeater.release(down, 250L)
        assertEquals(Offset(250f, 778f), f.swipes.single().first.end)
    }

    @Test
    fun stationaryAndResizedSwipesCannotBecomeTaps() = runBlocking {
        val f = Fixture(this, OverlaySettings(scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE))
        f.repeater.scroll(down, 100L, false) { Offset(250f, 0f) }
        assertNull(f.manager.pendingSwipe.value)
        f.repeater.release(down, 1000L)
        f.repeater.scroll(down, 1100L, false) { Offset(250f, 0.2f) }
        f.repeater.release(down, 1200L)
        f.repeater.scroll(down, 1500L, false) { point }
        f.dimensions.value = ScreenDimensions(1000, 500)
        f.repeater.release(down, 2500L)
        assertNull(f.manager.pendingSwipe.value)
        assertTrue(f.swipes.isEmpty())
    }

    @Test
    fun interruptionOrReversedDirectionDiscardsTheArmedSwipe() = runBlocking {
        val f = Fixture(this, OverlaySettings(scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE))
        f.repeater.scroll(down, 100, false) { point }
        f.repeater.cancel()
        assertNull(f.manager.pendingSwipe.value)
        f.repeater.release(down, 400)
        f.repeater.scroll(down, 600, false) { point }
        f.repeater.scroll(up, 700, true) { point }
        val replacement = checkNotNull(f.manager.pendingSwipe.value)
        assertEquals(0f, replacement.progressAt(800), 0.001f)
        f.repeater.release(down, 900)
        assertSame(replacement, f.manager.pendingSwipe.value)
        assertTrue(f.swipes.isEmpty())
        f.repeater.release(up, 910)
        assertNull(f.manager.pendingSwipe.value)
        assertTrue(f.swipes.single().first.end.y > point.y)
    }

    @Test
    fun previewAndSwipeAgreeInEveryDirectionWithInsetsAndEdgeClipping() = runBlocking {
        val dim = ScreenDimensions(500, 1000, 16, 27)
        for (natural in listOf(false, true)) for (direction in ScrollDirection.entries) {
            val action = ButtonAction.Scroll(direction)
            val f = Fixture(this, OverlaySettings(
                scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE, useNaturalScrolling = natural,
                swipeDuration = 400L, releaseTuning = ScrollTuning(200L, 0.9f, 200L, 600L),
            ))
            f.dimensions.value = dim
            f.repeater.scroll(action, 100L, true) { point }
            val preview = checkNotNull(f.manager.pendingSwipe.value)
            assertEquals(point, preview.start)
            assertEquals(0f, preview.progressAt(300L), 0.001f)
            assertEquals(0.5f, preview.progressAt(600L), 0.001f)
            assertEquals(1f, preview.progressAt(900L), 0.001f)
            val target = preview.target(preview.progressAt(600L))
            assertTrue(target.x in 0f..499f && target.y in 0f..999f)
            assertTrue(f.swipes.isEmpty())
            // Changing preferences mid-hold cannot change the pending swipe's path or duration.
            f.settings.value = f.settings.value.copy(
                useNaturalScrolling = !natural, swipeDuration = 100L, releaseTuning = null,
            )
            f.repeater.release(action, 600L)
            val actual = f.swipes.single()
            assertEquals(dim.toScreen(point), actual.first.start)
            assertEquals(dim.toScreen(target), actual.first.end)
            assertEquals(400L, actual.duration)
            assertNull(f.manager.pendingSwipe.value)
        }
    }

    @Test
    fun cancellingOrLosingMotionSupportCannotLeaveAPreviewOrFireALateSwipe() = runBlocking {
        val f = Fixture(this, OverlaySettings(
            scrollHoldMode = ScrollHoldMode.SWIPE_ON_RELEASE,
            releaseTuning = ScrollTuning(startMs = 100L, rampMs = 0L),
        ))
        f.repeater.scroll(down, 100L, false) { point }
        val preview = checkNotNull(f.manager.pendingSwipe.value)
        assertEquals(0f, preview.progressAt(199L), 0.001f)
        assertEquals(1f, preview.progressAt(200L), 0.001f)
        f.manager.cancelActiveGestures()
        assertNull(f.manager.pendingSwipe.value)
        f.repeater.release(down, 800L)
        f.settings.value = f.settings.value.copy(overrideAndroid7 = true)
        f.repeater.scroll(up, 900L, false) { point }
        assertNull(f.manager.pendingSwipe.value)
        f.repeater.release(up, 950L)
        assertTrue(f.swipes.isEmpty())
    }

    @Test
    fun continuousAccelerationStillStartsAtTheFirstRepeat() = runBlocking {
        val f = Fixture(this, OverlaySettings(useAdvancedScrolling = true))
        f.repeater.scroll(down, 100, false) { point }
        assertNull(f.manager.pendingSwipe.value)
        withTimeout(2000) { f.repeated.await() }
        f.repeater.release(down, 2500)
        assertEquals(300L, f.swipes.first().duration)
        assertEquals(300L, f.swipes.last().duration)
    }
}
