package com.austinauyeung.nyuma.c9.grid.control

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.control.ButtonAction
import com.austinauyeung.nyuma.c9.core.control.GestureRepeater
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

class GridActionHandler(
    private val gridStateManager: GridStateManager,
    private val gestureManager: GestureManager,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val mainScope: CoroutineScope,
    beforeRepeat: () -> Unit = {},
    private val orientationProvider: () -> OrientationUtil.Orientation,
) {
    private val repeat = GestureRepeater(mainScope, gestureManager, settingsFlow, beforeRepeat)
    private var heldCell: Int? = null
    private var targeted = false
    private var tapStarted = false

    fun cleanup() {
        repeat.cancel()
        if (heldCell != null) gridStateManager.clearFinalPointer()
        heldCell = null
        targeted = false
        tapStarted = false
    }

    fun cancelContinuousGesture() = repeat.cancel()

    internal suspend fun handle(action: ButtonAction, down: Boolean, timeMs: Long) {
        when (action) {
            is ButtonAction.Cell -> {
                if (down && heldCell == null) {
                    heldCell = action.number
                    targeted = false
                    gridStateManager.previewFinalCell(action.number, mainScope)
                } else if (!down && heldCell == action.number) {
                    heldCell = null
                    if (targeted) gridStateManager.clearFinalPointer()
                    else gridStateManager.handleNumberKey(action.number)
                    targeted = false
                }
            }
            is ButtonAction.Scroll, is ButtonAction.Zoom -> {
                if (!down) {
                    repeat.release(action, timeMs)
                    return
                }
                if (settingsFlow.value.overrideAndroid7) return
                val (x, y) = gestureTarget()
                // A grid repeat keeps the cell selected when the gesture began.
                when (action) {
                    is ButtonAction.Scroll -> repeat.scroll(action, timeMs, fixedBasicRepeat = false) {
                        Offset(x, y)
                    }
                    is ButtonAction.Zoom -> repeat.zoom(action, orientationProvider()) {
                        Offset(x, y)
                    }
                    else -> Unit
                }
            }
            ButtonAction.Tap -> {
                val (x, y) = gestureTarget()
                if (down) {
                    tapStarted = gestureManager.startTap(x, y)
                } else if (tapStarted) {
                    tapStarted = false
                    gestureManager.endTap(x, y)
                }
            }
            else -> Unit
        }
    }

    private fun gestureTarget() =
        gridStateManager.getCellCoordinates(heldCell).also {
            if (heldCell != null) targeted = true
        }
}
