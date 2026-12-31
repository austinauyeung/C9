package com.austinauyeung.nyuma.c9

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.austinauyeung.nyuma.c9.core.control.ButtonAction
import com.austinauyeung.nyuma.c9.core.control.ButtonRouting
import com.austinauyeung.nyuma.c9.core.control.PhysicalButton
import com.austinauyeung.nyuma.c9.core.control.resolveButton
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation
import com.austinauyeung.nyuma.c9.cursor.control.CursorActionHandler
import com.austinauyeung.nyuma.c9.cursor.control.CursorStateManager
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.api.TapSession
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.api.GestureStrategy
import com.austinauyeung.nyuma.c9.grid.control.GridActionHandler
import com.austinauyeung.nyuma.c9.grid.control.GridStateManager
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Run the app's handlers with real Android KeyEvents but never inject a touch into another app. */
@RunWith(AndroidJUnit4::class)
class ButtonRoutingTest {
    private val settings = MutableStateFlow(OverlaySettings(enableShizukuIntegration = false))
    private val screen = MutableStateFlow(ScreenDimensions(900, 1800))
    private val cursor = CursorStateManager(settings, screen)
    private val recorder = RecordingGestures()
    private val buttons = ButtonRouting()
    private val modes = ModeCoordinator()
    private lateinit var grid: GridStateManager
    private lateinit var gridKeys: GridActionHandler
    private lateinit var cursorKeys: CursorActionHandler

    private fun withHandlers(test: suspend (GestureManager) -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        val gestures = GestureManager(recorder, recorder, settings, screen, scope)
        grid = GridStateManager(gestures, settings, screen) {
            modes.deactivate(ModeCoordinator.OverlayMode.GRID, false)
        }
        gridKeys = GridActionHandler(grid, gestures, settings, scope) { Orientation.LANDSCAPE_LEFT }
        cursorKeys = CursorActionHandler(cursor, gestures, settings, scope, { Orientation.LANDSCAPE_LEFT }, screen)
        try {
            withTimeout(5_000) { test(gestures) }
        } finally {
            gridKeys.cleanup()
            cursorKeys.cleanup()
            gestures.cleanup()
            scope.cancel()
        }
    }

    private suspend fun send(key: Int, action: Int) {
        val event = KeyEvent(action, key)
        val mode = if (grid.isGridVisible()) ModeCoordinator.OverlayMode.GRID else ModeCoordinator.OverlayMode.CURSOR
        val down = event.action == KeyEvent.ACTION_DOWN
        var captured: ButtonAction? = null
        val consumed = buttons.handle(
            PhysicalButton(event.deviceId, event.keyCode), event.downTime, down, false, mode, false,
            resolve = { resolveButton(key, mode, settings.value, cursor.isInScrollMode(), Orientation.LANDSCAPE_LEFT) },
            dispatch = { command, _ ->
                captured = command
                true
            }
        )
        assertTrue(KeyEvent.keyCodeToString(key), consumed)
        val command = checkNotNull(captured)
        if (grid.isGridVisible()) gridKeys.handle(command, down, event.eventTime) else cursorKeys.handle(command, down, event.eventTime)
    }

    private suspend fun press(key: Int) {
        send(key, KeyEvent.ACTION_DOWN)
        send(key, KeyEvent.ACTION_UP)
    }

    @Test
    fun heldDigitTargetsOneCellAndDoesNotSubdivideOnRelease() = withHandlers {
        grid.toggleGridVisibility()
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_UP)
        assertEquals(listOf(Offset(750f, 300f)), recorder.taps)
        assertEquals(0, grid.gridState.value?.level)
        press(KeyEvent.KEYCODE_3)
        assertEquals(Grid(600f, 0f, 300f, 600f, 1), grid.gridState.value)
    }

    @Test
    fun rotatedGridSelectsTheExpectedCellAndResetsAfterTheLastTap() = withHandlers {
        settings.value = settings.value.copy(rotateButtonsWithOrientation = true, gridLevels = 2)
        grid.toggleGridVisibility()
        val initial = grid.gridState.value
        press(KeyEvent.KEYCODE_3)
        assertEquals(Grid(0f, 0f, 300f, 600f, 1), grid.gridState.value)
        press(KeyEvent.KEYCODE_5)
        assertEquals(listOf(Offset(150f, 300f)), recorder.taps)
        assertEquals(initial, grid.gridState.value)
    }

    @Test
    fun finalDigitPreviewsTheRotatedTapWithoutSubdividingOrTappingOnKeyDown() = withHandlers {
        settings.value = settings.value.copy(
            showGridPointer = true, gridLevels = 2, rotateButtonsWithOrientation = true,
        )
        screen.value = ScreenDimensions(900, 1800, originX = 12, originY = 20)
        grid.toggleGridVisibility()
        val root = grid.gridState.value
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_DOWN)
        assertEquals(root, grid.displayedGrid.value)
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_UP)
        val lastLevel = Grid(0f, 0f, 300f, 600f, 1)
        assertEquals(lastLevel, grid.gridState.value)

        // In landscape left, physical key 7 selects the bottom right cell.
        send(KeyEvent.KEYCODE_7, KeyEvent.ACTION_DOWN)
        val target = Offset(250f, 500f)
        assertEquals(lastLevel, grid.gridState.value)
        assertEquals(lastLevel.copy(finalPointer = target), grid.displayedGrid.value)
        assertTrue(recorder.taps.isEmpty())
        send(KeyEvent.KEYCODE_7, KeyEvent.ACTION_UP)
        assertEquals(listOf(screen.value.toScreen(target)), recorder.taps)
        assertEquals(1, recorder.releases)
        assertEquals(root, grid.gridState.value)
        grid.displayedGrid.first { it == root }
    }

    @Test
    fun aNewSequenceReplacesTheLastPreviewAndLongHoldsKeepTheirTarget() = withHandlers {
        settings.value = settings.value.copy(showGridPointer = true, gridLevels = 4)
        grid.toggleGridVisibility()
        repeat(3) { press(KeyEvent.KEYCODE_5) }
        press(KeyEvent.KEYCODE_9)
        assertEquals(0, grid.gridState.value?.level)

        press(KeyEvent.KEYCODE_1)
        assertEquals(Grid(0f, 0f, 300f, 600f, 1), grid.displayedGrid.value)
        repeat(2) { press(KeyEvent.KEYCODE_5) }
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_DOWN)
        val target = checkNotNull(grid.displayedGrid.value?.finalPointer)
        // Outlast both preview timers while the second digit is still held.
        kotlinx.coroutines.delay(150)
        assertEquals(target, grid.displayedGrid.value?.finalPointer)
        send(KeyEvent.KEYCODE_3, KeyEvent.ACTION_UP)
        assertEquals(2, recorder.releases)
        assertEquals(target, recorder.taps.last())
        assertEquals(0, grid.displayedGrid.value?.level)
    }

    @Test
    fun finalCellUsedForAnotherGestureOrInterruptedClearsThePreview() = withHandlers {
        settings.value = settings.value.copy(showGridPointer = true, gridLevels = 3)
        grid.toggleGridVisibility()
        press(KeyEvent.KEYCODE_5)
        press(KeyEvent.KEYCODE_5)
        val lastLevel = checkNotNull(grid.gridState.value)
        send(KeyEvent.KEYCODE_1, KeyEvent.ACTION_DOWN)
        val target = checkNotNull(grid.displayedGrid.value?.finalPointer)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        send(KeyEvent.KEYCODE_1, KeyEvent.ACTION_UP)
        assertEquals(listOf(target), recorder.taps)
        assertEquals(lastLevel, grid.displayedGrid.value)

        send(KeyEvent.KEYCODE_9, KeyEvent.ACTION_DOWN)
        assertTrue(grid.displayedGrid.value?.finalPointer != null)
        gridKeys.cleanup()
        assertEquals(lastLevel, grid.displayedGrid.value)
        assertEquals(1, recorder.releases)
    }

    @Test
    fun moveAndScrollKeysMatchEachSchemeIncludingCustomTvButtons() = withHandlers { gestures ->
        for (scheme in ControlScheme.entries) {
            val tv = scheme == ControlScheme.TV
            val numbersMove = scheme == ControlScheme.SWAPPED || scheme == ControlScheme.NUMPAD_TOGGLE
            val toggle = scheme == ControlScheme.DPAD_TOGGLE || scheme == ControlScheme.NUMPAD_TOGGLE
            settings.value = settings.value.copy(
                controlScheme = scheme,
                scrollRightKey = KeyEvent.KEYCODE_F1,
                rotateButtonsWithOrientation = tv,
            )
            cursor.toggleCursorVisibility()
            val move = if (numbersMove) KeyEvent.KEYCODE_6 else KeyEvent.KEYCODE_DPAD_RIGHT
            press(move)
            val point = checkNotNull(cursor.cursorState.value).position
            assertTrue(scheme.name, point.x > 450f)
            assertEquals(900f, point.y, 0f)
            if (toggle) assertTrue(cursor.toggleScrollMode())
            val scroll = when {
                tv -> KeyEvent.KEYCODE_F1
                toggle -> move
                numbersMove -> KeyEvent.KEYCODE_DPAD_RIGHT
                else -> KeyEvent.KEYCODE_6
            }
            recorder.scrolls.clear()
            press(scroll)
            // A press returns on acceptance. Finish this swipe before testing the next scheme.
            gestures.isReady.first { it }
            val (start, end) = recorder.scrolls.single()
            assertEquals(point, start)
            assertTrue(scheme.name, end.x < start.x)
            assertEquals(start.y, end.y, 0f)
            cursor.toggleCursorVisibility()
        }
    }

    @Test
    fun completedNonPersistentGridClickReleasesTheMode() = withHandlers {
        settings.value = settings.value.copy(gridLevels = 2, persistOverlay = false)
        assertTrue(modes.requestActivation(ModeCoordinator.OverlayMode.GRID))
        grid.toggleGridVisibility()
        press(KeyEvent.KEYCODE_5)
        press(KeyEvent.KEYCODE_5)
        assertFalse(grid.isGridVisible())
        assertEquals(ModeCoordinator.OverlayMode.OFF, modes.activeMode.value)
        assertTrue(modes.requestActivation(ModeCoordinator.OverlayMode.CURSOR))
    }

    @Test
    fun rejectedGridDownDoesNotSendUpOrDismissTheGrid() = withHandlers {
        settings.value = settings.value.copy(gridLevels = 2, persistOverlay = false, showGridPointer = true)
        grid.toggleGridVisibility()
        recorder.acceptTaps = false
        press(KeyEvent.KEYCODE_5)
        val lastLevel = grid.gridState.value
        press(KeyEvent.KEYCODE_1)
        assertEquals(0, recorder.releases)
        assertEquals(lastLevel, grid.displayedGrid.value)
        recorder.acceptTaps = true
        press(KeyEvent.KEYCODE_9)
        assertEquals(1, recorder.releases)
        assertFalse(grid.isGridVisible())
        grid.displayedGrid.first { it == null }
    }

    private class RecordingGestures : GestureStrategy {
        val taps = mutableListOf<Offset>()
        val scrolls = mutableListOf<Pair<Offset, Offset>>()
        var acceptTaps = true
        var releases = 0

        override suspend fun performGesture(gesture: MotionGesture, onAccepted: () -> Unit): Boolean {
            scrolls.add(gesture.first.start to gesture.first.end)
            onAccepted()
            return true
        }

        override fun createTap() = object : TapSession {
            override suspend fun start(point: Offset): Boolean = acceptTaps && taps.add(point)

            override suspend fun move(point: Offset): Boolean = error("Unexpected drag")

            override suspend fun end(point: Offset): Boolean {
                assertEquals(taps.last(), point)
                releases++
                return true
            }

            override fun cancel() = Unit
        }
    }
}
