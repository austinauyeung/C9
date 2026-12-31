package com.austinauyeung.nyuma.c9.grid.control

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages grid state including visibility, grid hierarchy, and state transitions.
 */
class GridStateManager(
    private val gestureManager: GestureManager,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val dimensionsFlow: StateFlow<ScreenDimensions>,
    private val onGridDismissed: () -> Unit,
) {
    private val _gridState = MutableStateFlow<Grid?>(null)
    val gridState: StateFlow<Grid?> = _gridState.asStateFlow()
    private val _displayedGrid = MutableStateFlow<Grid?>(null)
    internal val displayedGrid = _displayedGrid.asStateFlow()
    internal val showingDismissedGrid get() = !isGridVisible() && displayedGrid.value?.finalPointer != null
    private var previewTimer: Job? = null
    private val keySequence = mutableListOf<Int>()
    private var session = 0L

    fun isGridVisible(): Boolean = _gridState.value != null

    internal fun previewFinalCell(number: Int, scope: CoroutineScope) {
        clearFinalPointer()
        val grid = _gridState.value ?: return
        val settings = settingsFlow.value
        if (!settings.showGridPointer || grid.level + 1 < settings.gridLevels) return

        val (x, y) = grid.getCellCenter(number)
        _displayedGrid.value = grid.copy(finalPointer = Offset(x, y))
        // A quick press can finish between frames. Keep only the drawing around,
        // so the tap, next key and any mode change are never delayed.
        previewTimer = scope.launch {
            delay(90)
            if (_gridState.value !== grid) _displayedGrid.value = _gridState.value
        }
    }

    internal fun clearFinalPointer() {
        previewTimer?.cancel()
        previewTimer = null
        _displayedGrid.value = _gridState.value
    }

    suspend fun handleNumberKey(number: Int): Boolean {
        val settings = settingsFlow.value
        if (keySequence.size + 1 >= settings.gridLevels) return performClick(number)

        keySequence.add(number)
        Logger.d { "Current grid sequence: $keySequence" }
        _gridState.value = calculateGridFromSequence(keySequence)
        clearFinalPointer()

        return true
    }

    fun toggleGridVisibility() = resetGrid(visible = !isGridVisible())

    fun hideGrid() = resetGrid(visible = false)

    private fun resetGrid(visible: Boolean, completedTap: Boolean = false) {
        session++
        keySequence.clear()
        _gridState.value = if (visible) calculateGridFromSequence(keySequence) else null
        if (!completedTap || previewTimer?.isActive != true) clearFinalPointer()
    }

    // Performs the final action when a cell is selected in the deepest grid level
    private suspend fun performClick(number: Int): Boolean {
        val grid = _gridState.value ?: return false
        val persist = settingsFlow.value.persistOverlay
        val startedIn = session
        val (x, y) = grid.getCellCenter(number)

        try {
            if (!gestureManager.startTap(x, y)) return false
            currentCoroutineContext().ensureActive()
            if (!gestureManager.endTap(x, y)) return false
            currentCoroutineContext().ensureActive()
            if (session != startedIn) return false

            resetGrid(visible = persist, completedTap = true)
            if (!persist) onGridDismissed()
            return true
        } finally {
            if (_gridState.value === grid) clearFinalPointer()
        }
    }

    fun resetToMainGrid(force: Boolean = false) {
        if (force || (_gridState.value?.level ?: 0) > 0) resetGrid(visible = true)
    }

    fun getCellCoordinates(number: Int?): Pair<Float, Float> {
        val grid = _gridState.value
        val dimensions = dimensionsFlow.value
        if (grid != null && number != null) return grid.getCellCenter(number)

        // Default to screen center if grid is null/invalid
        return Pair(dimensions.width / 2f, dimensions.height / 2f)
    }

    private fun calculateGridFromSequence(sequence: List<Int>): Grid {
        var x = 0f
        var y = 0f
        val dimensions = dimensionsFlow.value
        var width = dimensions.width.toFloat()
        var height = dimensions.height.toFloat()

        sequence.forEach { number ->
            val row = (number - 1) / 3
            val col = (number - 1) % 3
            val cellWidth = width / 3
            val cellHeight = height / 3

            x += col * cellWidth
            y += row * cellHeight
            width = cellWidth
            height = cellHeight
        }

        return Grid(
            x = x,
            y = y,
            width = width,
            height = height,
            level = sequence.size
        )
    }
}
