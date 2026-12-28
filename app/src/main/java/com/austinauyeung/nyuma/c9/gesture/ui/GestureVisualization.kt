package com.austinauyeung.nyuma.c9.gesture.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GesturePath(
    val id: String,
    val currentPosition: Offset,
    val type: GestureType,
    val startTime: Long,
)

enum class GestureType {
    TAP,
    SCROLL,
    ZOOM_FINGER1,
    ZOOM_FINGER2,
    LONG_PRESS,
}

/**
 * Defines gesture visualization paths rendered in the overlay UI manager.
 */
@Composable
fun GestureVisualization(
    gesturePaths: List<GesturePath>,
    dimensions: ScreenDimensions,
    modifier: Modifier = Modifier,
    settings: OverlaySettings? = null
) {
    var visualSize = settings?.visualSize?.toFloat() ?: GestureConstants.DEFAULT_SIZE.toFloat()
    visualSize *= GestureConstants.SIZE_MULTIPLIER * dimensions.getScreenScaleFactor()
    val circleColor = Color.White.copy(alpha = 0.8f)
    val outline = remember(visualSize) { Stroke(width = visualSize * 0.3f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        gesturePaths.forEach { gesturePath ->
            drawCircle(
                color = Color.Black,
                radius = visualSize,
                center = gesturePath.currentPosition,
                style = outline,
            )
            drawCircle(
                color = circleColor,
                radius = visualSize,
                center = gesturePath.currentPosition,
            )
        }
    }
}

fun calculateInterpolatedPosition(
    startPosition: Offset,
    endPosition: Offset,
    fraction: Float,
): Offset {
    val x = startPosition.x + (endPosition.x - startPosition.x) * fraction
    val y = startPosition.y + (endPosition.y - startPosition.y) * fraction
    return Offset(x, y)
}

private fun List<GesturePath>.atPosition(id: String, point: Offset): List<GesturePath> =
    if (isEmpty()) this else map { if (it.id == id) it.copy(currentPosition = point) else it }

fun animateGesturePath(
    gestureId: String,
    startPosition: Offset,
    endPosition: Offset,
    duration: Long,
    type: GestureType,
    pathsFlow: MutableStateFlow<List<GesturePath>>,
    coroutineScope: CoroutineScope,
) {
    val path =
        GesturePath(
            id = gestureId,
            currentPosition = startPosition,
            type = type,
            startTime = System.currentTimeMillis(),
        )
    pathsFlow.update { it + path }

    coroutineScope.launch {
        val startTimeMs = System.currentTimeMillis()

        try {
            while (System.currentTimeMillis() - startTimeMs < duration) {
                val elapsedFraction =
                    (System.currentTimeMillis() - startTimeMs).toFloat() / duration
                val currentPosition =
                    calculateInterpolatedPosition(
                        startPosition,
                        endPosition,
                        elapsedFraction,
                    )

                pathsFlow.update { it.atPosition(gestureId, currentPosition) }

                delay(16)
            }

            pathsFlow.update { it.atPosition(gestureId, endPosition) }

            delay(50)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e("Error updating gesture position", e)
        } finally {
            pathsFlow.update { currentPaths ->
                currentPaths.filter { it.id != gestureId }
            }
        }
    }
}

fun showStationaryGesture(
    gestureId: String,
    position: Offset,
    type: GestureType,
    pathsFlow: MutableStateFlow<List<GesturePath>>
) {
    val path =
        GesturePath(
            id = gestureId,
            currentPosition = position,
            type = type,
            startTime = System.currentTimeMillis(),
        )
    pathsFlow.update { it + path }
}

fun endStationaryGesture(
    gestureId: String,
    pathsFlow: MutableStateFlow<List<GesturePath>>,
) {
    pathsFlow.update { currentPaths ->
        currentPaths.filter { it.id != gestureId }
    }
}
