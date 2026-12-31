package com.austinauyeung.nyuma.c9

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.gesture.api.PendingSwipe
import com.austinauyeung.nyuma.c9.gesture.ui.SwipePreview
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 26) // PixelCopy
class SwipePreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun onlyTheEndpointIsMarkedAndReversingReplacesIt() {
        val size = with(compose.density) { 180.dp.roundToPx() }
        val dimensions = ScreenDimensions(size, size)
        val start = Offset(size * 0.2f, size * 0.5f)
        fun fullHold(direction: ScrollDirection) = PendingSwipe(
            start, direction, SystemClock.uptimeMillis() - 2000L, OverlaySettings(), dimensions,
        )
        val swipe = mutableStateOf<PendingSwipe?>(fullHold(ScrollDirection.LEFT))
        compose.setContent {
            Box(Modifier.size(180.dp).background(Color.Red).testTag("preview")) {
                swipe.value?.let { SwipePreview(it, dimensions, visualSize = 10) }
            }
        }
        val node = compose.onNodeWithTag("preview")
        val y = size / 2
        val right = node.captureToImage().toPixelMap()
        // The full arrow is filled at its tip. There is no line or ring across the app.
        assertTrue((size - size / 50 until size).any { right[it, y].green > 0.6f })
        assertTrue((0 until size * 9 / 10).all { right[it, y] == Color.Red })

        compose.runOnIdle { swipe.value = fullHold(ScrollDirection.RIGHT) }
        val left = node.captureToImage().toPixelMap()
        assertTrue((0 until size / 50).any { left[it, y].green > 0.6f })
        assertTrue((size / 10 until size).all { left[it, y] == Color.Red })

        compose.runOnIdle { swipe.value = null }
        val cleared = node.captureToImage().toPixelMap()
        assertTrue((0 until size).all { cleared[it, y] == Color.Red })
    }

    @Test
    fun fullArrowHasAVisibleBaseOnWhite() {
        val size = with(compose.density) { 180.dp.roundToPx() }
        val dimensions = ScreenDimensions(size, size)
        val swipe = PendingSwipe(
            Offset(size / 2f, size / 2f), ScrollDirection.DOWN,
            SystemClock.uptimeMillis() - 2000L, OverlaySettings(), dimensions,
        )
        compose.setContent {
            Box(Modifier.size(180.dp).background(Color.White).testTag("preview")) {
                SwipePreview(swipe, dimensions, visualSize = 10)
            }
        }
        val image = compose.onNodeWithTag("preview").captureToImage().toPixelMap()
        // The dark base crosses the center line behind the white tip, even on a pale screen.
        assertTrue((size / 50..size / 25).any { image[size / 2, it].red < 0.8f })
    }
}
