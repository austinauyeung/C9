package com.austinauyeung.nyuma.c9.gesture.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.gesture.api.PendingSwipe
import kotlinx.coroutines.delay

/** Follow the predicted endpoint with one chevron. It fills when the swipe reaches the edge. */
@Composable
internal fun SwipePreview(swipe: PendingSwipe, dimensions: ScreenDimensions, visualSize: Int) {
    if (dimensions != swipe.dimensions || !swipe.hasRoom) return
    val radius = dimensions.visualRadius(visualSize)
    val progress = remember(swipe) { mutableFloatStateOf(swipe.progressAt(SystemClock.uptimeMillis())) }
    LaunchedEffect(swipe) {
        delay(swipe.rampStartMs - SystemClock.uptimeMillis())
        while (progress.floatValue < 1f) {
            progress.floatValue = withFrameMillis { swipe.progressAt(SystemClock.uptimeMillis()) }
        }
    }

    val direction = swipe.unit
    val arrow = remember(swipe, radius) {
        val wing = Offset(-direction.y, direction.x) * radius * 0.75f
        val tail = direction * -radius * 0.8f
        Path().apply {
            moveTo(tail.x + wing.x, tail.y + wing.y)
            lineTo(0f, 0f)
            lineTo(tail.x - wing.x, tail.y - wing.y)
        }
    }
    // Close the outline as well as filling the arrow so it reads on light backgrounds.
    val fullArrow = remember(arrow) {
        Path().apply {
            addPath(arrow)
            close()
        }
    }
    val outline = remember(radius) { Stroke(radius * 0.43f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val stroke = remember(radius) { Stroke(radius * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round) }

    Canvas(Modifier.fillMaxSize()) {
        val fraction = progress.floatValue
        val target = swipe.target(fraction)
        val padding = minOf(radius, size.minDimension / 2f)
        // Keep both wings visible at a corner. The tip follows the gesture on the moving axis.
        val x = if (direction.x == 0f) target.x.coerceIn(padding, size.width - padding) else target.x
        val y = if (direction.y == 0f) target.y.coerceIn(padding, size.height - padding) else target.y
        translate(x, y) {
            val shape = if (fraction >= 1f) fullArrow else arrow
            drawPath(shape, Color.Black.copy(alpha = 0.68f), style = outline)
            if (fraction >= 1f) drawPath(fullArrow, Color.White.copy(alpha = 0.9f))
            drawPath(shape, Color.White.copy(alpha = 0.94f), style = stroke)
        }
    }
}
