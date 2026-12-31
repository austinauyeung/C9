package com.austinauyeung.nyuma.c9

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.control.ButtonAction
import com.austinauyeung.nyuma.c9.core.control.ButtonRouting
import com.austinauyeung.nyuma.c9.core.control.InputQueue
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.core.control.PhysicalButton
import com.austinauyeung.nyuma.c9.core.control.resolveButton
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdge
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation
import com.austinauyeung.nyuma.c9.cursor.control.CursorStateManager
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.cursor.domain.CursorDirection
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.grid.ui.showInternalLines
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputRoutingTest {
    private val router = ButtonRouting()
    private val commands = mutableListOf<Pair<ButtonAction, Boolean>>()
    private var mode = OverlayMode.CURSOR
    private var settings = OverlaySettings()

    private fun button(key: Int, down: Boolean, device: Int = 1, repeat: Boolean = false) =
        router.handle(
            PhysicalButton(device, key), 1L, down, repeat, mode, settings.allowPassthrough,
            resolve = { resolveButton(key, mode, settings, false, Orientation.PORTRAIT) },
            dispatch = { action, pressed -> commands.add(action to pressed) }
        )

    @Test
    fun repeatDownAndCompetingRemotesProduceOneHold() {
        val key = KeyEvent.KEYCODE_DPAD_UP
        val move = ButtonAction.Move(CursorDirection.UP)
        assertTrue(button(key, true))
        assertTrue(button(key, true, repeat = true))
        assertTrue(button(key, true, device = 2))
        assertTrue(button(key, false))
        assertEquals(listOf(move to true), commands)
        assertTrue(button(key, false, device = 2))
        assertEquals(listOf(move to true, move to false), commands)
        assertFalse(button(key, false))
    }

    @Test
    fun releaseKeepsOriginalActionAndPassthroughEvenWhenSettingsChange() {
        val key = KeyEvent.KEYCODE_2
        settings = settings.copy(allowPassthrough = true)
        assertFalse(button(key, true))
        settings = settings.copy(controlScheme = ControlScheme.SWAPPED, allowPassthrough = false)
        assertFalse(button(key, false))
        val scroll = ButtonAction.Scroll(ScrollDirection.UP)
        assertEquals(listOf(scroll to true, scroll to false), commands)
    }

    @Test
    fun interruptedHoldConsumesItsReleaseWithoutReplayingTheAction() {
        val key = KeyEvent.KEYCODE_DPAD_CENTER
        assertTrue(button(key, true))
        router.interrupt()
        mode = OverlayMode.OFF
        assertTrue(button(key, true, repeat = true))
        assertTrue(button(key, false))
        assertEquals(listOf(ButtonAction.Tap to true), commands)
        assertFalse(button(key, true, repeat = true))
    }

    @Test
    fun interruptedScrollAndGridReleasesCannotActOnTheNextApp() {
        for ((cursor, code) in listOf(OverlayMode.CURSOR to KeyEvent.KEYCODE_8, OverlayMode.GRID to KeyEvent.KEYCODE_9)) {
            mode = cursor
            val key = PhysicalButton(1, code)
            assertFalse(router.canStartGestureOnRelease(key))
            assertTrue(button(code, true))
            assertTrue(router.canStartGestureOnRelease(key))
            val count = commands.size
            router.interrupt()
            assertFalse(router.canStartGestureOnRelease(key))
            assertTrue(button(code, true, repeat = true))
            assertTrue(button(code, false))
            assertEquals(count, commands.size)
            assertTrue(button(code, true))
            assertTrue(button(code, false))
            assertEquals(count + 2, commands.size)
        }
    }

    @Test
    fun blockedInputPassesNewKeysThroughAndFinishesOnlyPreviouslyConsumedPresses() {
        settings = settings.copy(activationDuration = 0L)
        val tap = KeyEvent.KEYCODE_5
        assertTrue(button(tap, true))
        router.inputBlocked = true
        mode = OverlayMode.AUTOHIDDEN
        assertTrue(button(tap, true, repeat = true))
        assertTrue(button(tap, false))
        for (key in listOf(tap, settings.gridActivationKey, settings.cursorActivationKey)) {
            assertFalse(button(key, true))
            assertFalse(button(key, true, repeat = true))
            assertFalse(button(key, false))
        }
        assertEquals(listOf(ButtonAction.Tap to true), commands)

        // A hold begun while typing cannot become an activation when the keyboard closes.
        val activation = settings.cursorActivationKey
        assertFalse(button(activation, true))
        router.inputBlocked = false
        assertFalse(button(activation, true, repeat = true))
        assertFalse(button(activation, false))
        assertEquals(1, commands.size)
        assertTrue(button(activation, true))
        assertEquals(ButtonAction.Activate(OverlayMode.CURSOR, 0L) to true, commands.last())
    }

    @Test
    fun canceledReleaseOrReplacementDownInterruptsOnlyAnOwnedPress() {
        val key = PhysicalButton(1, KeyEvent.KEYCODE_2)
        mode = OverlayMode.GRID
        assertTrue(button(key.code, true))
        assertFalse(router.isInterrupted(key.copy(device = 2), 1L, down = false, repeat = false, canceled = true))
        assertFalse(router.isInterrupted(key, 1L, down = false, repeat = false, canceled = false))
        assertFalse(router.isInterrupted(key, 2L, down = true, repeat = true, canceled = false))
        assertTrue(router.isInterrupted(key, 2L, down = true, repeat = false, canceled = false))
        assertTrue(router.isInterrupted(key, 1L, down = false, repeat = false, canceled = true))
        router.interrupt()
        assertTrue(button(key.code, false))
        assertEquals(listOf(ButtonAction.Cell(2) to true), commands)
    }

    @Test
    fun activationPrecedesNumpadFilteringAndPassesThroughWhenInitiallyHidden() {
        settings = settings.copy(ignoreNumpad = true, activationDuration = 300L)
        mode = OverlayMode.OFF
        assertFalse(button(settings.gridActivationKey, true))
        mode = OverlayMode.GRID
        assertFalse(button(settings.gridActivationKey, true, repeat = true))
        assertFalse(button(settings.gridActivationKey, false))
        val grid = ButtonAction.Activate(OverlayMode.GRID, 300L)
        assertEquals(listOf(grid to true, grid to false), commands)
        assertFalse(button(KeyEvent.KEYCODE_3, true))
        assertTrue(button(settings.gridActivationKey, true))
        assertTrue(button(settings.gridActivationKey, false))
        mode = OverlayMode.CURSOR
        assertFalse(button(KeyEvent.KEYCODE_6, true))
        assertTrue(button(settings.cursorActivationKey, true))
        assertTrue(button(settings.cursorActivationKey, false))
    }

    @Test
    fun zeroDurationActivationInterceptsBothEventsUnlessPassthroughIsEnabled() {
        mode = OverlayMode.OFF
        settings = settings.copy(activationDuration = 0L)
        assertTrue(button(settings.cursorActivationKey, true))
        mode = OverlayMode.CURSOR
        assertTrue(button(settings.cursorActivationKey, false))
        settings = settings.copy(allowPassthrough = true)
        assertFalse(button(settings.cursorActivationKey, true))
        mode = OverlayMode.OFF
        assertFalse(button(settings.cursorActivationKey, false))
    }

    @Test
    fun tvKeepsPhysicalDirectionsAndGridKeepsItsOwnRotation() {
        val tv = settings.copy(
            controlScheme = ControlScheme.TV,
            scrollRightKey = KeyEvent.KEYCODE_F1,
            rotateButtonsWithOrientation = true
        )
        fun resolve(key: Int, mode: OverlayMode) = resolveButton(key, mode, tv, false, Orientation.LANDSCAPE_LEFT)
        assertEquals(ButtonAction.Move(CursorDirection.UP), resolve(KeyEvent.KEYCODE_DPAD_UP, OverlayMode.CURSOR))
        assertEquals(ButtonAction.Scroll(ScrollDirection.RIGHT), resolve(KeyEvent.KEYCODE_F1, OverlayMode.CURSOR))
        assertEquals(ButtonAction.Scroll(ScrollDirection.LEFT), resolve(KeyEvent.KEYCODE_DPAD_UP, OverlayMode.GRID))
        assertEquals(ButtonAction.Cell(1), resolve(KeyEvent.KEYCODE_3, OverlayMode.GRID))
        assertNull(resolve(KeyEvent.KEYCODE_F1, OverlayMode.GRID))
    }

    @Test
    fun remappedTvDigitsDoNotCompeteWithStandardScrollDirections() {
        val tv = OverlaySettings(
            controlScheme = ControlScheme.TV,
            scrollUpKey = KeyEvent.KEYCODE_8, scrollDownKey = KeyEvent.KEYCODE_2,
            scrollLeftKey = KeyEvent.KEYCODE_6, scrollRightKey = KeyEvent.KEYCODE_4,
        )
        val standard = tv.copy(controlScheme = ControlScheme.STANDARD)
        fun scroll(key: Int, profile: OverlaySettings) =
            resolveButton(key, OverlayMode.CURSOR, profile, false, Orientation.PORTRAIT)

        val up = ButtonAction.Scroll(ScrollDirection.UP)
        val down = ButtonAction.Scroll(ScrollDirection.DOWN)
        val left = ButtonAction.Scroll(ScrollDirection.LEFT)
        val right = ButtonAction.Scroll(ScrollDirection.RIGHT)
        assertEquals(up, scroll(KeyEvent.KEYCODE_8, tv))
        assertEquals(down, scroll(KeyEvent.KEYCODE_2, tv))
        assertEquals(left, scroll(KeyEvent.KEYCODE_6, tv))
        assertEquals(right, scroll(KeyEvent.KEYCODE_4, tv))
        assertEquals(up, scroll(KeyEvent.KEYCODE_2, standard))
        assertEquals(down, scroll(KeyEvent.KEYCODE_8, standard))
        assertEquals(left, scroll(KeyEvent.KEYCODE_4, standard))
        assertEquals(right, scroll(KeyEvent.KEYCODE_6, standard))
    }

    @Test
    fun firstAndLastTransitionsBracketTheWorkInOrder() = runBlocking {
        val events = mutableListOf<String>()
        val done = CompletableDeferred<Unit>()
        val queue = InputQueue(
            this,
            applyTouch = { active ->
                events.add("touch $active")
                if (!active) done.complete(Unit)
                true
            },
            handle = { action, down, _ -> events.add("$action $down") },
            onFailure = { throw it }
        )
        try {
            val tap = ButtonAction.Tap
            val move = ButtonAction.Move(CursorDirection.LEFT)
            queue.enqueue(tap, true, 0L)
            queue.enqueue(move, true, 0L)
            queue.enqueue(tap, false, 0L)
            queue.enqueue(move, false, 0L)
            withTimeout(2000) { done.await() }
            assertEquals(
                listOf("touch true", "$tap true", "$move true", "$tap false", "$move false", "touch false"),
                events
            )
        } finally {
            queue.close()
        }
        assertFalse(queue.enqueue(ButtonAction.Tap, true, 0L))
    }

    @Test
    fun interruptedWaitAndStaleQueuedReleaseCannotAffectNextPress() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val queue = InputQueue(
            this,
            applyTouch = { active ->
                if (active && waiting.complete(Unit)) awaitCancellation()
                true
            },
            handle = { action, down, _ ->
                assertEquals(ButtonAction.Disabled, action)
                if (!down) finished.complete(Unit)
            },
            onFailure = { throw it }
        )
        try {
            queue.enqueue(ButtonAction.Tap, true, 0L)
            queue.enqueue(ButtonAction.Tap, false, 0L)
            withTimeout(2000) { waiting.await() }
            queue.interrupt()
            queue.enqueue(ButtonAction.Disabled, true, 0L)
            queue.enqueue(ButtonAction.Disabled, false, 0L)
            withTimeout(2000) { finished.await() }
        } finally {
            queue.close()
        }
    }

    @Test
    fun refusedTouchAndHandlerFailuresResetTheSessionAndReaderSurvives() = runBlocking {
        val restored = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        var failures = 0
        lateinit var queue: InputQueue
        queue = InputQueue(
            this,
            applyTouch = { active -> !active || failures > 0 },
            handle = { _, down, _ ->
                if (failures == 1) error("Handler failure")
                if (!down) finished.complete(Unit)
            },
            onFailure = {
                queue.interrupt()
                failures++
                if (failures == 1) restored.complete(Unit)
                else {
                    queue.enqueue(ButtonAction.Tap, true, 0L)
                    queue.enqueue(ButtonAction.Tap, false, 0L)
                }
            }
        )
        try {
            queue.enqueue(ButtonAction.Tap, true, 0L)
            withTimeout(2000) { restored.await() }
            queue.enqueue(ButtonAction.Tap, true, 0L)
            withTimeout(2000) { finished.await() }
            assertEquals(2, failures)
        } finally {
            queue.close()
        }
    }

    @Test
    fun cornerPriorityFollowsOnlyTheDirectionsStillHeld() {
        val cursor = CursorStateManager(MutableStateFlow(settings), MutableStateFlow(ScreenDimensions(900, 1800)))
        val held = linkedSetOf(CursorDirection.UP, CursorDirection.RIGHT)
        val corner = Offset(900f, 0f)
        assertEquals(ScreenEdge.TOP, cursor.activeEdge(held, corner))
        held.remove(CursorDirection.UP)
        assertEquals(ScreenEdge.RIGHT, cursor.activeEdge(held, corner))
        assertEquals(ScreenEdge.NONE, cursor.activeEdge(held, Offset(450f, 900f)))
        assertEquals(ScreenEdge.RIGHT, cursor.activeEdge(held, corner))
    }

    @Test
    fun finalGridLinesAppearOnlyBeforeTheLastSelection() {
        for (levels in 2..4) {
            for (level in 0 until levels) {
                assertTrue(GridLineVisibility.SHOW_ALL.showInternalLines(level, levels))
                assertFalse(GridLineVisibility.HIDE_ALL.showInternalLines(level, levels))
                assertEquals(level == levels - 1, GridLineVisibility.FINAL_LEVEL_ONLY.showInternalLines(level, levels))
            }
        }
    }
}
