package com.austinauyeung.nyuma.c9.cursor.control

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.control.ButtonAction
import com.austinauyeung.nyuma.c9.core.control.GestureRepeater
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdge
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.cursor.domain.CursorDirection
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.util.GestureUtility.launchContinuousGesture
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/** Input state, held directions and cursor ticks are all owned by the service main scope. */
class CursorActionHandler(
    private val cursorStateManager: CursorStateManager,
    private val gestureManager: GestureManager,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val mainScope: CoroutineScope,
    private val orientationProvider: () -> OrientationUtil.Orientation,
    private val dimensionsFlow: StateFlow<ScreenDimensions>,
) {
    private val repeat = GestureRepeater(mainScope, gestureManager, settingsFlow)
    private var movementJob: Job? = null
    private var currentEdge = ScreenEdge.NONE
    private var slowScrollJob: Job? = null
    private val activeDirections = linkedSetOf<CursorDirection>()
    private var lastMovementTime = 0L
    private var lastDragPosition: Offset? = null

    fun cancelContinuousGesture() = repeat.cancel()

    private fun cancelMovement() {
        movementJob?.cancel()
        movementJob = null
        activeDirections.clear()
        cancelEdgeScroll()
    }

    private fun cancelEdgeScroll() {
        slowScrollJob?.cancel()
        slowScrollJob = null
        currentEdge = ScreenEdge.NONE
    }

    fun cleanup() {
        repeat.cancel()
        cancelMovement()
        lastDragPosition = null
    }

    internal suspend fun handle(action: ButtonAction, down: Boolean) {
        when (action) {
            is ButtonAction.Move -> if (down) startMoving(action.direction) else stopMoving(action.direction)
            is ButtonAction.Scroll -> {
                if (!down) repeat.release(action)
                else if (!settingsFlow.value.overrideAndroid7) {
                    repeat.scroll(action, fixedBasicRepeat = true) { cursorStateManager.cursorState.value?.position }
                }
            }
            is ButtonAction.Zoom -> {
                if (!down) repeat.release(action)
                else if (!settingsFlow.value.overrideAndroid7) {
                    repeat.zoom(action, orientationProvider()) { cursorStateManager.cursorState.value?.position }
                }
            }
            ButtonAction.Tap -> handleTap(down)
            else -> Unit
        }
    }

    private suspend fun handleTap(down: Boolean) {
        val state = cursorStateManager.cursorState.value ?: return
        val point = state.position
        if (down) {
            if (lastDragPosition == null && !state.isHoldActive && gestureManager.startTap(point.x, point.y)) {
                lastDragPosition = point
            }
        } else if (lastDragPosition != null && (!settingsFlow.value.toggleHold || !state.isHoldActive)) {
            cursorStateManager.updateHoldState(false)
            lastDragPosition = null
            gestureManager.endTap(point.x, point.y)
        }
    }

    private suspend fun startMoving(direction: CursorDirection) {
        if (!activeDirections.add(direction)) return
        lastMovementTime = SystemClock.uptimeMillis()
        if (movementJob != null) return

        // Preserve the initial step followed by an immediate first polling tick.
        moveCursor()
        movementJob = mainScope.launch {
            while (isActive && activeDirections.isNotEmpty()) {
                moveCursor()
                delay(CursorConstants.POLLING_DURATION_MS.toLong())
            }
        }
    }

    private suspend fun stopMoving(direction: CursorDirection) {
        activeDirections.remove(direction)
        if (activeDirections.isEmpty()) {
            cancelMovement()
        } else {
            cursorStateManager.cursorState.value?.position?.let { updateEdgeScroll(it) }
        }

        val service = AppAccessibilityService.getInstance()
        val point = cursorStateManager.cursorState.value?.position
        val clickable = service != null && point != null && withContext(Dispatchers.Default) {
            service.isNodeClickable(point) && service.showClickableInCurrentApp()
        }
        cursorStateManager.updateClickable(clickable)
    }

    private suspend fun moveCursor() {
        if (activeDirections.isEmpty()) return
        val timeHeld = SystemClock.uptimeMillis() - lastMovementTime
        val frameSpeed = cursorStateManager.calculateFrameSpeed(timeHeld)
        var deltaX = 0f
        var deltaY = 0f
        for (dir in activeDirections) {
            val delta = cursorStateManager.calculateMovement(dir, frameSpeed)
            deltaX += delta.x
            deltaY += delta.y
        }
        if (deltaX != 0f && deltaY != 0f) {
            val length = sqrt(deltaX * deltaX + deltaY * deltaY)
            val normalizer = frameSpeed / length
            deltaX *= normalizer
            deltaY *= normalizer
        }

        val point = cursorStateManager.applyMovement(Offset(deltaX, deltaY))
        cursorStateManager.updatePosition(point)

        val from = lastDragPosition
        if (from != null) {
            cancelEdgeScroll()
            lastDragPosition = point
            if (!gestureManager.dragTap(from.x, from.y, point.x, point.y)) lastDragPosition = null
        } else {
            updateEdgeScroll(point)
        }
    }

    private fun updateEdgeScroll(point: Offset) {
        val settings = settingsFlow.value
        val edge = if (settings.cursorEdgeBehavior == ScreenEdgeBehavior.AUTO_SCROLL &&
            !settings.overrideAndroid7 && lastDragPosition == null
        ) {
            // At a corner, prefer the earliest still-held direction pointing at a nearby edge.
            cursorStateManager.activeEdge(activeDirections, point)
        } else ScreenEdge.NONE
        if (edge == currentEdge) return
        cancelEdgeScroll()
        if (edge == ScreenEdge.NONE || !gestureManager.supportsMotion()) return

        currentEdge = edge
        slowScrollJob = launchContinuousGesture(
            backgroundScope = mainScope,
            gestureManager = gestureManager,
            initialDelay = settings.scrollDuration,
            condition = { currentEdge == edge && gestureManager.supportsMotion() },
            action = { performSlowScroll(edge) }
        )
    }

    private suspend fun performSlowScroll(edge: ScreenEdge): Boolean {
        val point = cursorStateManager.cursorState.value?.position ?: return false
        val settings = settingsFlow.value
        if (settings.overrideAndroid7 || settings.cursorEdgeBehavior != ScreenEdgeBehavior.AUTO_SCROLL) return false
        val direction = when (edge) {
            ScreenEdge.TOP -> ScrollDirection.UP
            ScreenEdge.BOTTOM -> ScrollDirection.DOWN
            ScreenEdge.LEFT -> ScrollDirection.LEFT
            ScreenEdge.RIGHT -> ScrollDirection.RIGHT
            ScreenEdge.NONE -> return false
        }
        val vertical = edge == ScreenEdge.TOP || edge == ScreenEdge.BOTTOM
        val dimensions = dimensionsFlow.value
        return gestureManager.performScroll(
            direction,
            startX = if (vertical) point.x else dimensions.width / 2f,
            startY = if (vertical) dimensions.height / 2f else point.y,
            duration = if (settings.useAdvancedScrolling) settings.edgeScrollDuration else GestureConstants.DEFAULT_EDGE_SCROLL_DURATION,
            useNaturalScrolling = false,
            forceFixedGesture = true,
            distanceFactor = if (settings.useAdvancedScrolling) settings.edgeScrollMultiplier else GestureConstants.DEFAULT_EDGE_SCROLL_MULTIPLIER
        )
    }
}
