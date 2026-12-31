package com.austinauyeung.nyuma.c9

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.util.AccelerationUtil
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil.Orientation
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import org.junit.Assert.assertEquals
import org.junit.Test

class InputGeometryTest {
    @Test
    fun gridLabelsAndPhysicalDigitsAgreeInAllRotations() {
        // Pin the original labels independently of the input mapping.
        val layouts = mapOf(
            Orientation.PORTRAIT to "123456789",
            Orientation.LANDSCAPE_LEFT to "369258147",
            Orientation.PORTRAIT_UPSIDE_DOWN to "987654321",
            Orientation.LANDSCAPE_RIGHT to "741852963",
        )
        for ((orientation, layout) in layouts) {
            val labels = OrientationUtil.getRotatedGridNumbers(orientation)
            assertEquals(layout, labels.flatten().joinToString(""))
            layout.forEachIndexed { index, digit ->
                val raw = KeyEvent.KEYCODE_1 + digit.digitToInt() - 1
                assertEquals(KeyEvent.KEYCODE_1 + index, OrientationUtil.rotatedKey(raw, orientation))
            }
        }
    }

    @Test
    fun dpadRotationLeavesOtherKeysAlone() {
        val directions = listOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
        )
        val clockwise = listOf(
            Orientation.PORTRAIT, Orientation.LANDSCAPE_RIGHT,
            Orientation.PORTRAIT_UPSIDE_DOWN, Orientation.LANDSCAPE_LEFT,
        )
        clockwise.forEachIndexed { turns, orientation ->
            directions.forEachIndexed { index, key ->
                assertEquals(directions[(index + turns) % 4], OrientationUtil.rotatedKey(key, orientation))
            }
            val center = KeyEvent.KEYCODE_DPAD_CENTER
            assertEquals(center, OrientationUtil.rotatedKey(center, orientation))
            assertEquals(KeyEvent.KEYCODE_0, OrientationUtil.rotatedKey(KeyEvent.KEYCODE_0, orientation))
        }
    }

    @Test
    fun gridCentersAreRelativeToTheCurrentSubdivision() {
        val grid = Grid(12f, 24f, 360f, 600f, 1)
        for (row in 0..2) {
            for (col in 0..2) {
                val expected = (72f + 120f * col) to (124f + 200f * row)
                assertEquals(expected, grid.getCellCenter(1 + 3 * row + col))
            }
        }
        assertEquals(192f to 324f, grid.getCellCenter(0))
        assertEquals(192f to 324f, grid.getCellCenter(10))
    }

    @Test
    fun zeroDurationChangesOnlyAfterTheThreshold() {
        assertEquals(0f, AccelerationUtil.normalizeValue(299L, 300L, 300L), 0f)
        assertEquals(0f, AccelerationUtil.normalizeValue(300L, 300L, 300L), 0f)
        assertEquals(1f, AccelerationUtil.normalizeValue(301L, 300L, 300L), 0f)
        assertEquals(0.5f, AccelerationUtil.cubicBezier(0.5f), 0f)
    }

    @Test
    fun screenScalingAndInclusiveBounds() {
        val screen = ScreenDimensions(320, 720)
        assertEquals(0.48f, screen.getScreenScaleFactor(), 0f)
        assertEquals(160f to 360f, screen.center())
        assertEquals(Offset(0f, 720f), screen.clampedOffset(-1f, 721f))
        assertEquals(Offset(320f, 0f), screen.clampedOffset(320f, 0f))
        assertEquals(Offset(30.5f, 60.25f), screen.clampedOffset(30.5f, 60.25f))
    }
}
