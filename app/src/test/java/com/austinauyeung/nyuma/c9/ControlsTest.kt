package com.austinauyeung.nyuma.c9

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.util.KeyGroups
import com.austinauyeung.nyuma.c9.core.util.scrollDurationAt
import com.austinauyeung.nyuma.c9.core.util.scrollFactor
import com.austinauyeung.nyuma.c9.core.util.scrollMultiplierAt
import com.austinauyeung.nyuma.c9.cursor.control.CursorStateManager
import com.austinauyeung.nyuma.c9.cursor.domain.CursorDirection
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsTest {
    @Test
    fun keypadIncludesStarPoundAndZeroButGridSelectionDoesNot() {
        assertEquals((KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9).toSet(), KeyGroups.gridNumbers)
        assertEquals(
            (KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9).toSet() + KeyEvent.KEYCODE_STAR + KeyEvent.KEYCODE_POUND,
            KeyGroups.keypad
        )
        assertEquals(
            setOf(KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_STAR),
            KeyGroups.disabledInCursor
        )
    }

    @Test
    fun zoomBindingsAreModeAndBuildSpecific() {
        val brackets = if (BuildConfig.DEBUG) {
            setOf(KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.KEYCODE_RIGHT_BRACKET)
        } else {
            emptySet()
        }
        assertEquals(setOf(KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_0) + brackets, KeyGroups.gridZoom)
        assertEquals(setOf(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_3) + brackets, KeyGroups.cursorZoom)
    }

    @Test
    fun scrollRampInterpolatesDistanceAndTruncatesDuration() {
        val settings = OverlaySettings(
            scrollDuration = 301L,
            continuousScrollDuration = 100L,
            scrollMultiplier = 0.25f,
            continuousScrollMultiplier = 0.75f,
            continuousScrollAccelerationStart = 300L,
            continuousScrollAccelerationDuration = 800L
        )
        assertEquals(0f, settings.scrollFactor(300L), 0f)
        assertEquals(0.2125f, settings.scrollFactor(500L), 0.000001f)
        val halfway = settings.scrollFactor(700L)
        assertEquals(200L, settings.scrollDurationAt(halfway))
        assertEquals(0.5f, settings.scrollMultiplierAt(halfway), 0f)
        assertEquals(1f, settings.scrollFactor(1100L), 0f)
        assertEquals(1f, settings.scrollFactor(1500L), 0f)
    }

    @Test
    fun zeroDurationScrollRampPreservesTheStepAfterTheStartTime() {
        val settings = OverlaySettings(
            continuousScrollAccelerationStart = 300L,
            continuousScrollAccelerationDuration = 0L
        )
        assertEquals(0f, settings.scrollFactor(300L), 0f)
        assertEquals(1f, settings.scrollFactor(301L), 0f)
    }

    @Test
    fun frameSpeedRetainsExistingScaleAndOpposingKeysCancel() {
        val cursor = CursorStateManager(
            MutableStateFlow(OverlaySettings(cursorSpeed = 5, cursorAccelerationStart = 300L)),
            MutableStateFlow(ScreenDimensions(1000, 1000))
        )
        val speed = cursor.calculateFrameSpeed(100L)
        assertEquals(18.75f, speed, 0.00001f)
        val up = cursor.calculateMovement(CursorDirection.UP, speed)
        val right = cursor.calculateMovement(CursorDirection.RIGHT, speed)
        assertEquals(Offset(0f, -speed), up)
        assertEquals(Offset(speed, 0f), right)
        assertEquals(Offset.Zero, up + cursor.calculateMovement(CursorDirection.DOWN, speed))
        assertEquals(Offset.Zero, right + cursor.calculateMovement(CursorDirection.LEFT, speed))
    }

    @Test
    fun restoringAfterRotationCentersOnlyPositionsThatNoLongerFit() {
        val portrait = ScreenDimensions(720, 1280)
        val landscape = ScreenDimensions(1280, 720)
        val screen = MutableStateFlow(portrait)
        val cursor = CursorStateManager(MutableStateFlow(OverlaySettings()), screen)

        fun restore(point: Offset, next: ScreenDimensions): Offset? {
            cursor.setLastCursorPosition(point)
            cursor.hideCursor()
            screen.value = next
            cursor.toggleCursorVisibility()
            return cursor.cursorState.value?.position
        }

        assertEquals(Offset(640f, 360f), restore(Offset(360f, 882f), landscape))
        assertEquals(Offset(360f, 640f), restore(Offset(900f, 360f), portrait))
        assertEquals(Offset(240f, 300f), restore(Offset(240f, 300f), landscape))
        assertEquals(Offset(360f, 640f), restore(Offset(720f, 120f), portrait))
    }

    @Test
    fun restoringAnEdgePositionKeepsTheLastTappablePixelWithoutResizing() {
        val screen = ScreenDimensions(720, 1280, originY = 24)
        val cursor = CursorStateManager(MutableStateFlow(OverlaySettings()), MutableStateFlow(screen))
        for (point in listOf(Offset(720f, 640f), Offset(360f, 1280f), Offset(720f, 1280f), Offset.Zero)) {
            cursor.setLastCursorPosition(point)
            cursor.hideCursor()
            cursor.toggleCursorVisibility()
            val restored = checkNotNull(cursor.cursorState.value).position
            assertEquals(screen.clampToPixel(point), restored)
            assertEquals(screen.toScreen(point), screen.toScreen(restored))
        }
    }

    @Test
    fun cursorRestoresOnceAndWrapsOnlyBeyondTheBoundary() {
        val cursor = CursorStateManager(
            MutableStateFlow(OverlaySettings(cursorEdgeBehavior = ScreenEdgeBehavior.WRAP_AROUND)),
            MutableStateFlow(ScreenDimensions(100, 60))
        )
        cursor.setLastCursorPosition(Offset(10f, 20f))
        cursor.updateClickable(true)
        assertFalse(cursor.isCursorVisible())
        cursor.toggleCursorVisibility()
        assertEquals(Offset(10f, 20f), cursor.cursorState.value?.position)
        assertEquals(Offset(100f, 0f), cursor.applyMovement(Offset(90f, -20f)))
        assertEquals(Offset(0f, 60f), cursor.applyMovement(Offset(91f, -21f)))
        cursor.updateClickable(true)
        cursor.updateClickable(true)
        assertTrue(cursor.cursorState.value?.clickable == true)
        cursor.hideCursor()
        cursor.toggleCursorVisibility()
        assertEquals(Offset(50f, 30f), cursor.cursorState.value?.position)
        assertEquals(false, cursor.cursorState.value?.clickable)
    }
}
