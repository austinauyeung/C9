package com.austinauyeung.nyuma.c9.core.control

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Point
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.austinauyeung.nyuma.c9.core.domain.OrientationHandler
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.ui.AppTheme
import com.austinauyeung.nyuma.c9.cursor.ui.CursorOverlay
import com.austinauyeung.nyuma.c9.gesture.ui.GestureVisualization
import com.austinauyeung.nyuma.c9.gesture.ui.SwipePreview
import com.austinauyeung.nyuma.c9.grid.ui.GridOverlay
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * Creates and updates the overlay according to observed state changes.
 */
class OverlayManager(
    private val context: Context,
    private val mainScope: CoroutineScope,
    private val windowManager: WindowManager,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val orientationHandler: OrientationHandler,
    private val coreManager: CoreManager,
    private val lifecycleOwner: LifecycleOwner,
    private val savedStateRegistryOwner: SavedStateRegistryOwner,
) {
    private var overlayView: ComposeView? = null
    private var closed = false
    private var held = false
    private var pending: CompletableDeferred<Boolean>? = null
    private var pendingFrame: Choreographer.FrameCallback? = null
    private val allowTouch get() = !settingsFlow.value.disableTouchscreen || held ||
        (coreManager.gridStateManager.showingDismissedGrid && !coreManager.cursorStateManager.isCursorVisible())

    fun initialize() {
        coreManager.gridStateManager.gridState.map { it != null }.observeVisibility()
        coreManager.gridStateManager.displayedGrid.map { it != null }.observeVisibility()
        coreManager.cursorStateManager.cursorState.map { it != null }.observeVisibility()
        var lastCount: Int? = null
        coreManager.getGesturePaths().onEach { paths ->
            if (lastCount != paths.size) {
                Logger.d { "Gesture paths changed: ${paths.size} paths" }
                lastCount = paths.size
            }
        }.map { it.isNotEmpty() }.observeVisibility()

        settingsFlow.onEach { settings ->
            coreManager.updateGestureVisualization(settings.showGestureVisualization)
            updateOverlayUI()
        }.launchIn(mainScope)
    }

    private fun Flow<Boolean>.observeVisibility() {
        distinctUntilChanged { old, new -> old == new && (!new || overlayView != null) }
            .onEach { updateOverlayUI() }
            .launchIn(mainScope)
    }

    fun updateOverlayUI() {
        if (closed) return
        val show = coreManager.gridStateManager.displayedGrid.value != null ||
            coreManager.cursorStateManager.isCursorVisible() ||
            (settingsFlow.value.showGestureVisualization && coreManager.getGesturePaths().value.isNotEmpty())
        if (!show) {
            removeOverlayView()
        } else if (overlayView == null) {
            createOverlayView()
        } else if (!applyWindowFlags()) {
            // Drop an unusable window so it cannot keep intercepting touch.
            removeOverlayView()
            coreManager.interruptInput()
        }
    }

    /** Scope each acknowledgement to this request and this attached window. */
    suspend fun applyTouch(keysHeld: Boolean): Boolean = withContext(Dispatchers.Main.immediate) {
        if (closed) return@withContext false
        finishRequest(false)
        held = keysHeld
        if (!settingsFlow.value.disableTouchscreen) return@withContext true
        val view = overlayView
        if (view == null || !applyWindowFlags()) {
            held = false
            removeOverlayView()
            return@withContext false
        }

        val request = CompletableDeferred<Boolean>()
        pending = request
        val frame = Choreographer.FrameCallback {
            if (pending === request) {
                finishRequest(view === overlayView && view.isAttachedToWindow && matchesTouchFlag(view))
            }
        }
        pendingFrame = frame
        var applied = false
        try {
            Choreographer.getInstance().postFrameCallbackDelayed(frame, 50)
            applied = withTimeoutOrNull(500L) { request.await() } == true
            applied
        } finally {
            if (pending === request) finishRequest(false)
            if (!applied && pending == null && view === overlayView) {
                held = false
                if (!applyWindowFlags()) removeOverlayView()
            }
        }
    }

    private fun finishRequest(success: Boolean) {
        pendingFrame?.let { Choreographer.getInstance().removeFrameCallback(it) }
        pendingFrame = null
        val request = pending
        pending = null
        request?.complete(success)
    }

    private fun matchesTouchFlag(view: View): Boolean {
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return false
        return (params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0) == allowTouch
    }

    private fun applyWindowFlags(): Boolean {
        val view = overlayView ?: return false
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return false
        if (matchesTouchFlag(view)) return true
        return try {
            params.flags = if (allowTouch) {
                params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            } else {
                params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            }
            windowManager.updateViewLayout(view, params)
            true
        } catch (failure: Exception) {
            Logger.e("Failed to update overlay touch flags", failure)
            false
        }
    }

    @Composable
    private fun OverlayContent() {
        val currentSettings by settingsFlow.collectAsState()
        val currentGesturePaths by coreManager.getGesturePaths().collectAsState()
        val currentOrientation by orientationHandler.currentOrientation.collectAsState()
        val dimensions by orientationHandler.screenDimensions.collectAsState()

        AppTheme {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Transparent,
            ) {
                // Keep the full-size window workaround. Lay out content in local
                // pixels with the same physical origin used for gesture dispatch.
                Box(Modifier.layout { measurable, constraints ->
                    val local = measurable.measure(Constraints.fixed(dimensions.width, dimensions.height))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        local.place(dimensions.originX, dimensions.originY)
                    }
                }) {
                    val currentGrid by coreManager.gridStateManager.displayedGrid.collectAsState()
                    val currentCursor by coreManager.cursorStateManager.cursorState.collectAsState()
                    currentGrid?.takeIf { currentCursor == null }?.let { activeGrid ->
                        GridOverlay(
                            grid = activeGrid,
                            dimensions = dimensions,
                            settings = currentSettings,
                            orientation = currentOrientation,
                            useRotatedNumbers = currentSettings.rotateButtonsWithOrientation
                        )
                    }

                    currentCursor?.let { activeCursor ->
                        CursorOverlay(
                            cursorState = activeCursor,
                            settings = currentSettings,
                            dimensions = dimensions
                        )
                    }

                    if (currentSettings.showGestureVisualization) {
                        val swipe by coreManager.pendingSwipe.collectAsState()
                        swipe?.let { SwipePreview(it, dimensions, currentSettings.visualSize) }
                    }

                    if (currentSettings.showGestureVisualization && currentGesturePaths.isNotEmpty()) {
                        GestureVisualization(
                            gesturePaths = currentGesturePaths,
                            settings = currentSettings,
                            dimensions = dimensions
                        )
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun fitToPhysicalScreen(view: View) {
        if (closed || view !== overlayView) return
        val display = view.display ?: return
        val params =
            view.layoutParams as? WindowManager.LayoutParams ?: return

        val location = IntArray(2)
        view.getLocationOnScreen(location)

        val size = Point()
        display.getRealSize(size)

        val newX = params.x - location[0]
        val newY = params.y - location[1]
        val newWidth = size.x
        val newHeight = size.y

        if (
            params.x == newX &&
            params.y == newY &&
            params.width == newWidth &&
            params.height == newHeight
        ) {
            return
        }

        params.x = newX
        params.y = newY
        params.width = newWidth
        params.height = newHeight

        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            // View may have been removed
        }
    }

    private val fitWindow = Runnable { overlayView?.let { fitToPhysicalScreen(it) } }
    private val onLayout = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
        view.removeCallbacks(fitWindow)
        view.post(fitWindow)
    }

    private fun createOverlayView() {
        try {
            val view = ComposeView(context)
            view.setViewTreeLifecycleOwner(lifecycleOwner)
            view.setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
            view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            view.setOnApplyWindowInsetsListener { _, insets ->
                orientationHandler.onInsetsChanged(insets)
                insets
            }
            view.setContent { OverlayContent() }
            overlayView = view
            windowManager.addView(view, createOverlayLayoutParams())
            view.addOnLayoutChangeListener(onLayout)
            view.post(fitWindow)
            Logger.d("Overlay view created and added to window manager")
        } catch (e: Exception) {
            Logger.e("Failed to add overlay view", e)
            removeOverlayView()
        }
    }

    private fun removeOverlayView() {
        val view = overlayView ?: return
        overlayView = null
        held = false
        finishRequest(false)
        view.removeCallbacks(fitWindow)
        view.removeOnLayoutChangeListener(onLayout)
        view.setOnApplyWindowInsetsListener(null)
        try {
            view.disposeComposition()
        } finally {
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: Exception) {
                Logger.e("Failed to remove overlay view", e)
            }
        }
    }

    // Screen coordinates always start on the physical left, including RTL layouts.
    @Suppress("RtlHardcoded")
    private fun createOverlayLayoutParams() = WindowManager.LayoutParams().apply {
        type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (allowTouch) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        format = PixelFormat.TRANSLUCENT
        gravity = Gravity.TOP or Gravity.LEFT
        width = WindowManager.LayoutParams.MATCH_PARENT
        height = WindowManager.LayoutParams.MATCH_PARENT
    }

    fun cleanup() {
        closed = true
        finishRequest(false)
        removeOverlayView()
    }
}
