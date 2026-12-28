package com.austinauyeung.nyuma.c9.grid.control

import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
    private val keySequence = mutableListOf<Int>()
    private var session = 0L

    fun isGridVisible(): Boolean = _gridState.value != null

    suspend fun handleNumberKey(number: Int): Boolean {
        val settings = settingsFlow.value
        if (keySequence.size + 1 >= settings.gridLevels) return performClick(number)

        keySequence.add(number)
        Logger.d { "Current grid sequence: $keySequence" }
        updateGrid(calculateGridFromSequence(keySequence))

        return true
    }

    fun toggleGridVisibility() {
        if (_gridState.value == null) {
            showGrid()
        } else {
            hideGrid()
        }
    }

    private fun showGrid() {
        session++
        keySequence.clear()
        updateGrid(calculateGridFromSequence(keySequence))
    }

    fun hideGrid() {
        session++
        keySequence.clear()
        updateGrid(null)
    }

    private fun updateGrid(grid: Grid?) {
        _gridState.value = grid
    }

    // Performs the final action when a cell is selected in the deepest grid level
    private suspend fun performClick(number: Int): Boolean {
        val grid = _gridState.value ?: return false
        val persist = settingsFlow.value.persistOverlay
        val startedIn = session
        val (x, y) = grid.getCellCenter(number)

        if (!gestureManager.startTap(x, y)) return false
        currentCoroutineContext().ensureActive()
        if (!gestureManager.endTap(x, y)) return false
        currentCoroutineContext().ensureActive()
        if (session != startedIn) return false

        if (persist) {
            showGrid()
        } else {
            hideGrid()
            onGridDismissed()
        }
        return true
    }

    fun resetToMainGrid(force: Boolean = false) {
        if (force || (_gridState.value?.level ?: 0) > 0) showGrid()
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
