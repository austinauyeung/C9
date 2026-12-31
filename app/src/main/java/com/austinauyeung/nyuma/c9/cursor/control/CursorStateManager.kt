package com.austinauyeung.nyuma.c9.cursor.control

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdge
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.util.AccelerationUtil.cubicBezier
import com.austinauyeung.nyuma.c9.core.util.AccelerationUtil.normalizeValue
import com.austinauyeung.nyuma.c9.cursor.domain.CursorDirection
import com.austinauyeung.nyuma.c9.cursor.domain.CursorState
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Manages the cursor state, including position, visibility and mode.
 */
class CursorStateManager(
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val dimensionsFlow: StateFlow<ScreenDimensions>
) {
    private val _cursorState = MutableStateFlow<CursorState?>(null)
    val cursorState: StateFlow<CursorState?> = _cursorState.asStateFlow()
    private var _lastCursorPosition: Offset? = null

    fun isCursorVisible(): Boolean = _cursorState.value != null

    fun toggleCursorVisibility() {
        if (_cursorState.value == null) {
            showCursor()
        } else {
            hideCursor()
        }
    }

    // Only applies to toggle schema
    fun toggleScrollMode(): Boolean {
        val settings = settingsFlow.value
        if (!settings.controlScheme.isToggle || !isCursorVisible()) {
            return false
        }

        _cursorState.update { currentState ->
            currentState?.copy(
                inScrollMode = !currentState.inScrollMode,
                isHoldActive = if (!currentState.inScrollMode) false else currentState.isHoldActive
            )
        }

        Logger.d("Toggled cursor mode to: ${if (_cursorState.value?.inScrollMode == true) "scroll" else "move"}")

        return true
    }

    fun isInScrollMode(): Boolean = _cursorState.value?.inScrollMode == true

    private fun showCursor() {
        val dimensions = dimensionsFlow.value
        val (centerX, centerY) = dimensions.center()

        // The display can rotate or resize while the standard cursor is hidden.
        val position = _lastCursorPosition?.takeIf {
            it.x >= 0f && it.x < dimensions.width && it.y >= 0f && it.y < dimensions.height
        } ?: Offset(centerX, centerY)
        _lastCursorPosition = null

        val newCursor = CursorState(
            position = position,
            inScrollMode = false
        )

        updateCursor(newCursor)
    }

    fun hideCursor() {
        updateCursor(null)
    }

    fun updatePosition(position: Offset): CursorState? {
        _cursorState.update { currentState ->
            currentState?.copy(position = position)
        }

        return _cursorState.value
    }

    fun setLastCursorPosition(pos: Offset?) {
        // Movement can stop at width or height. Save the pixel a tap would hit
        // before the display changes, so the right and bottom edges restore too.
        val screen = dimensionsFlow.value
        _lastCursorPosition = pos?.takeIf { screen.isWithinBounds(it.x, it.y) }?.let(screen::clampToPixel)
    }

    fun updateClickable(clickable: Boolean) {
        _cursorState.update { currentState ->
            if (currentState == null || currentState.clickable == clickable) currentState
            else currentState.copy(clickable = clickable)
        }
    }

    fun updateHoldState(isHoldActive: Boolean): CursorState? {
        _cursorState.update { currentState ->
            currentState?.copy(
                isHoldActive = isHoldActive,
                inScrollMode = if (isHoldActive) false else currentState.inScrollMode
            )
        }

        return _cursorState.value
    }

    private fun updateCursor(cursor: CursorState?) {
        _cursorState.value = cursor
    }

    fun calculateFrameSpeed(timeHeld: Long): Float {
        val dimensions = dimensionsFlow.value
        val settings = settingsFlow.value
        val baseSpeed = settings.cursorSpeed.toFloat() * CursorConstants.DEFAULT_SPEED_MULTIPLIER
        val acceleratedSpeed = CursorConstants.MAX_SPEED.toFloat() * CursorConstants.DEFAULT_ACCELERATION_MULTIPLIER
        val currentSpeed = CursorConstants.DEFAULT_SPEED_MULTIPLIER * baseSpeed

        val startTime = settings.cursorAccelerationStart
        val endTime = settings.cursorAccelerationStart + settings.cursorAccelerationDuration
        val normalizedTime = normalizeValue(timeHeld, startTime, endTime)
        val accelerationFactor = cubicBezier(normalizedTime)

        val speed = if (timeHeld > settings.cursorAccelerationStart) {
            currentSpeed + accelerationFactor * (acceleratedSpeed - baseSpeed) * (settings.cursorAcceleration - CursorConstants.MIN_ACCELERATION) / (CursorConstants.MAX_ACCELERATION - CursorConstants.MIN_ACCELERATION)
        } else {
            currentSpeed
        }

        // Pixels per second * seconds per frame = pixels per frame
        val frameSpeed = speed * (CursorConstants.POLLING_DURATION_MS / 1000f) * dimensions.getScreenScaleFactor()

        return frameSpeed
    }

    fun calculateMovement(direction: CursorDirection, frameSpeed: Float): Offset {
        return when (direction) {
            CursorDirection.UP -> Offset(0f, -frameSpeed)
            CursorDirection.DOWN -> Offset(0f, frameSpeed)
            CursorDirection.LEFT -> Offset(-frameSpeed, 0f)
            CursorDirection.RIGHT -> Offset(frameSpeed, 0f)
        }
    }

    fun applyMovement(delta: Offset): Offset {
        val dimensions = dimensionsFlow.value
        val currentState = _cursorState.value ?: return Offset.Zero
        val settings = settingsFlow.value

        val currentPosition = currentState.position
        val newX = currentPosition.x + delta.x
        val newY = currentPosition.y + delta.y

        return when (settings.cursorEdgeBehavior) {
            ScreenEdgeBehavior.WRAP_AROUND -> {
                Offset(
                    x = when {
                        newX < 0 -> dimensions.width.toFloat()
                        newX > dimensions.width -> 0f
                        else -> newX
                    },
                    y = when {
                        newY < 0 -> dimensions.height.toFloat()
                        newY > dimensions.height -> 0f
                        else -> newY
                    }
                )
            }

            else -> dimensions.clampedOffset(newX, newY)
        }
    }

    internal fun activeEdge(directions: Set<CursorDirection>, position: Offset): ScreenEdge {
        for (direction in directions) {
            val edge = checkEdge(direction, position)
            if (edge != ScreenEdge.NONE) return edge
        }
        return ScreenEdge.NONE
    }

    fun checkEdge(direction: CursorDirection, position: Offset): ScreenEdge {
        val dimensions = dimensionsFlow.value
        val threshold = GestureConstants.SCREEN_EDGE_THRESHOLD

        if (direction == CursorDirection.UP && position.y <= dimensions.height * threshold) return ScreenEdge.TOP
        if (direction == CursorDirection.DOWN && position.y >= dimensions.height * (1 - threshold)) return ScreenEdge.BOTTOM
        if (direction == CursorDirection.LEFT && position.x <= dimensions.width * threshold) return ScreenEdge.LEFT
        if (direction == CursorDirection.RIGHT && position.x >= dimensions.width * (1 - threshold)) return ScreenEdge.RIGHT

        return ScreenEdge.NONE
    }
}
