package com.austinauyeung.nyuma.c9

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.grid.ui.GridOverlay
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 26) // captureToImage uses PixelCopy.
class GridPointerRenderingTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun arrowMovesBetweenCentersAndResetsWithoutDrawingNumbers() {
        val size = with(compose.density) { 180.dp.roundToPx() }
        val root = Grid(0f, 0f, size.toFloat(), size.toFloat(), 0)
        val grid = mutableStateOf(root)
        val settings = OverlaySettings(
            showGridPointer = true, gridLevels = 2, hideNumbers = false, gridLineVisibility = GridLineVisibility.HIDE_ALL,
            gridCursorBackgroundHex = "FF000000", gridCursorNumbersHex = "00FF00",
            gridCursorLinesHex = "000000", standardCursorHex = "FF0000", standardCursorMatchBorder = true,
            cursorSize = 10, keepCurrentGridTransparent = false,
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.size(180.dp).testTag("grid")) {
                GridOverlay(grid.value, ScreenDimensions(size, size), settings)
            }
        }
        compose.mainClock.advanceTimeBy(48)
        assertEquals(0.5f, pointerTip().x, 0.03f)
        compose.runOnIdle { grid.value = Grid(size * 2f / 3, 0f, size / 3f, size / 3f, 1) }
        compose.mainClock.advanceTimeBy(80)
        val middle = pointerTip().x
        assertTrue("Expected an intermediate frame, found $middle", middle > 0.51f && middle < 0.82f)
        compose.mainClock.advanceTimeBy(160)
        assertEquals(5f / 6f, pointerTip().x, 0.03f)

        // The bottom left cell in the last grid should be visible on the very next frame.
        compose.runOnIdle {
            val (x, y) = grid.value.getCellCenter(7)
            grid.value = grid.value.copy(finalPointer = Offset(x, y))
        }
        compose.mainClock.advanceTimeByFrame()
        val selected = pointerTip()
        assertEquals(13f / 18f, selected.x, 0.03f)
        assertEquals(5f / 18f, selected.y, 0.03f)

        compose.runOnIdle { grid.value = root }
        compose.mainClock.advanceTimeBy(64)
        assertEquals(0.5f, pointerTip().x, 0.03f)
    }

    private fun pointerTip(): Offset {
        val pixels = compose.onNodeWithTag("grid").captureToImage().toPixelMap()
        var left = pixels.width
        var top = pixels.height
        for (x in 0 until pixels.width) for (y in 0 until pixels.height) {
            val color = pixels[x, y]
            if (color.green > 0.5f && color.red < 0.2f) error("Number still visible")
            if (color.red > 0.5f && color.green < 0.2f) {
                left = minOf(left, x)
                top = minOf(top, y)
            }
        }
        return Offset(left.toFloat() / pixels.width, top.toFloat() / pixels.height)
    }
}
