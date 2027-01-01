package com.austinauyeung.nyuma.c9.core.control

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.core.domain.OrientationHandler
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.notification.NotificationManager
import com.austinauyeung.nyuma.c9.cursor.control.CursorActionHandler
import com.austinauyeung.nyuma.c9.cursor.control.CursorStateManager
import com.austinauyeung.nyuma.c9.gesture.api.GestureManager
import com.austinauyeung.nyuma.c9.gesture.shizuku.ShizukuGestureStrategy
import com.austinauyeung.nyuma.c9.gesture.standard.DefaultGestureStrategy
import com.austinauyeung.nyuma.c9.gesture.ui.GesturePath
import com.austinauyeung.nyuma.c9.grid.control.GridActionHandler
import com.austinauyeung.nyuma.c9.grid.control.GridStateManager
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** All button routing, mode changes and overlay state transitions run on the service main scope. */
class CoreManager(
    private val service: AccessibilityService,
    private val settingsFlow: StateFlow<OverlaySettings>,
    private val orientationHandler: OrientationHandler,
    private val mainScope: CoroutineScope,
    private val refreshInputPriority: (checkApp: Boolean) -> Unit,
    private val applyTouch: suspend (Boolean) -> Boolean,
) {
    private lateinit var gestureManager: GestureManager
    private lateinit var cursorActions: CursorActionHandler
    private lateinit var gridActions: GridActionHandler
    private lateinit var notificationManager: NotificationManager
    private lateinit var input: InputQueue
    private val buttons = ButtonRouting()
    private var activation: Job? = null
    private var activationMode: OverlayMode? = null
    private var displayObserver: Job? = null
    private var notificationObserver: Job? = null
    private var installedStrategy = false
    private var closed = false

    val modeCoordinator = ModeCoordinator()
    private val dimensions = orientationHandler.screenDimensions
    val cursorStateManager = CursorStateManager(settingsFlow, dimensions)
    lateinit var gridStateManager: GridStateManager
        private set

    fun initialize() {
        try {
            notificationManager = NotificationManager(service)
            val shizuku = ShizukuGestureStrategy()
            C9.getInstance().setShizukuGestureStrategy(shizuku)
            installedStrategy = true
            gestureManager = GestureManager(
                DefaultGestureStrategy(service), shizuku, settingsFlow, dimensions, mainScope,
                touchSlopPx = { ViewConfiguration.get(service).scaledTouchSlop },
                longPressTimeoutMs = ViewConfiguration::getLongPressTimeout,
                onBackendChanged = { backend -> Logger.d { "Gesture backend: $backend" } },
            )
            gridStateManager = GridStateManager(gestureManager, settingsFlow, dimensions) {
                modeCoordinator.deactivate(OverlayMode.GRID, fromAutoHide = false)
                interruptInput()
            }
            val beforeRepeat = { refreshInputPriority(true) }
            gridActions = GridActionHandler(
                gridStateManager, gestureManager, settingsFlow, mainScope, beforeRepeat,
                orientationHandler::getCurrentOrientation
            )
            cursorActions = CursorActionHandler(
                cursorStateManager, gestureManager, settingsFlow, mainScope,
                orientationHandler::getCurrentOrientation, dimensions, beforeRepeat
            )
            input = InputQueue(mainScope, applyTouch, ::processButton) { error ->
                Logger.e("Could not process button, clearing active input", error)
                interruptInput()
            }

            displayObserver = combine(dimensions, orientationHandler.currentOrientation) { size, rotation ->
                size to rotation
            }.drop(1).onEach { (size, _) -> onDisplayChanged(size) }.launchIn(mainScope)

            notificationObserver = combine(
                modeCoordinator.activeMode, settingsFlow.map { it.showNotification }.distinctUntilChanged()
            ) { mode, enabled -> if (enabled) mode else OverlayMode.OFF }
                .distinctUntilChanged()
                .onEach { updateNotification(it) }
                .launchIn(mainScope)

            Logger.i("CoreManager initialization complete")
        } catch (error: Exception) {
            cleanup()
            throw error
        }
    }

    private fun onDisplayChanged(size: ScreenDimensions) {
        interruptInput()
        if (gridStateManager.isGridVisible()) gridStateManager.resetToMainGrid(force = true)
        if (cursorStateManager.isCursorVisible()) {
            val (centerX, centerY) = size.center()
            cursorStateManager.updatePosition(Offset(centerX, centerY))
        }
    }

    fun activateGridMode(keymapToggle: Boolean = false): Boolean {
        if (closed || buttons.inputBlocked || (gridStateManager.isGridVisible() && !keymapToggle)) return false
        if (!modeCoordinator.requestActivation(OverlayMode.GRID)) return false
        if (gridStateManager.isGridVisible()) interruptInput()
        gridStateManager.toggleGridVisibility()
        return gridStateManager.isGridVisible()
    }

    fun activateCursorMode(keymapToggle: Boolean = false): Boolean {
        if (closed || buttons.inputBlocked || (cursorStateManager.isCursorVisible() && !keymapToggle)) return false
        if (!modeCoordinator.requestActivation(OverlayMode.CURSOR)) return false
        if (cursorStateManager.isCursorVisible()) interruptInput()
        cursorStateManager.toggleCursorVisibility()
        return cursorStateManager.isCursorVisible()
    }

    fun resetGrid(): Boolean {
        if (closed || !gridStateManager.isGridVisible()) return false
        gridStateManager.resetToMainGrid()
        return true
    }

    fun toggleCursorScroll(): Boolean =
        !closed && cursorStateManager.isCursorVisible() && cursorStateManager.toggleScrollMode()

    fun handleKeyEvent(event: KeyEvent?): Boolean {
        if (closed || event == null || !::input.isInitialized) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        if (!down && event.action != KeyEvent.ACTION_UP) return false

        try {
            val key = PhysicalButton(event.deviceId, event.keyCode)
            val repeating = event.repeatCount > 0
            // A release can commit a pending swipe, tap or grid selection.
            if (down && !repeating) refreshInputPriority(false)
            if (!down && buttons.isHeld(key)) refreshInputPriority(buttons.canStartGestureOnRelease(key))
            if (!buttons.inputBlocked) Logger.d { "Key event: $event" }
            // Android uptime excludes queue and overlay latency from a completed hold.
            val timeMs = if (down) event.downTime else event.eventTime
            if (buttons.isInterrupted(key, event.downTime, down, repeating, event.isCanceled)) interruptInput()
            val mode = modeCoordinator.activeMode.value
            val settings = settingsFlow.value
            if (mode == OverlayMode.CURSOR) cursorStateManager.updateClickable(false)
            return buttons.handle(
                key, event.downTime, down, repeating, mode, settings.allowPassthrough,
                resolve = {
                    resolveButton(
                        key.code, mode, settings, cursorStateManager.isInScrollMode(),
                        orientationHandler.getCurrentOrientation()
                    )
                },
                dispatch = { action, pressed -> dispatchButton(action, pressed, timeMs) },
            )
        } catch (error: Exception) {
            Logger.e("Error processing key event", error)
            interruptInput()
            return false
        }
    }

    private fun dispatchButton(action: ButtonAction, down: Boolean, timeMs: Long): Boolean {
        if (action !is ButtonAction.Activate) return input.enqueue(action, down, timeMs)
        // Activation never changes touch flags. Its timer starts inside the callback, even
        // when the activating DOWN is allowed through to the foreground application.
        if (down) {
            activation?.cancel()
            gridActions.cancelContinuousGesture()
            cursorActions.cancelContinuousGesture()
            activationMode = action.mode
            activation = mainScope.launch {
                delay(action.duration)
                if (action.duration > 0) {
                    // The key can launch another app before its hold timer expires.
                    refreshInputPriority(true)
                    if (!isActive) return@launch
                }
                when (action.mode) {
                    OverlayMode.GRID -> activateGridMode(keymapToggle = true)
                    OverlayMode.CURSOR -> activateCursorMode(keymapToggle = true)
                    else -> Unit
                }
            }
        } else if (activationMode == action.mode) {
            val shortPress = activation?.isActive == true
            cancelActivation()
            if (shortPress) {
                when (action.mode) {
                    OverlayMode.GRID -> resetGrid()
                    OverlayMode.CURSOR -> toggleCursorScroll()
                    else -> Unit
                }
            }
        }
        return true
    }

    private fun cancelActivation() {
        activation?.cancel()
        activation = null
        activationMode = null
    }

    private suspend fun processButton(action: ButtonAction, down: Boolean, timeMs: Long) {
        when (modeCoordinator.activeMode.value) {
            OverlayMode.GRID -> gridActions.handle(action, down, timeMs)
            OverlayMode.CURSOR -> cursorActions.handle(action, down, timeMs)
            else -> Unit
        }
    }

    fun refreshNotification() {
        if (!closed && ::notificationManager.isInitialized) {
            updateNotification(if (settingsFlow.value.showNotification) modeCoordinator.activeMode.value else OverlayMode.OFF)
        }
    }

    private fun updateNotification(mode: OverlayMode) {
        if (mode == OverlayMode.OFF) notificationManager.hideNotification()
        else notificationManager.showNotification(mode)
    }

    /** Apply an entry/restore action without toggling an already active cursor. */
    internal fun applyCursorMode(target: OverlayMode, blockInput: Boolean) {
        if (closed) return
        val active = modeCoordinator.activeMode.value
        // A delayed activation can be armed even when there is no visible overlay to hide.
        buttons.inputBlocked = blockInput
        if (blockInput) cancelActivation()
        if (active == target) return

        if (target == OverlayMode.OFF) {
            cursorStateManager.setLastCursorPosition(null)
        } else if (active == OverlayMode.CURSOR) {
            cursorStateManager.setLastCursorPosition(cursorStateManager.cursorState.value?.position)
        }

        val autoHidden = target == OverlayMode.AUTOHIDDEN
        if (active == OverlayMode.CURSOR || active == OverlayMode.GRID) {
            // Release held buttons and pending gestures before switching overlays.
            forceHideAllOverlays(autoHidden)
        } else if (target == OverlayMode.OFF || autoHidden) {
            // A different app may take focus while the keyboard or keyguard is up.
            modeCoordinator.deactivate(active, autoHidden)
        }
        when (target) {
            OverlayMode.CURSOR -> activateCursorMode()
            OverlayMode.GRID -> activateGridMode()
            else -> Unit
        }
    }

    fun forceHideAllOverlays(fromAutoHide: Boolean) {
        if (closed) return
        interruptInput()
        gridStateManager.hideGrid()
        cursorStateManager.hideCursor()
        modeCoordinator.deactivate(OverlayMode.GRID, fromAutoHide)
        modeCoordinator.deactivate(OverlayMode.CURSOR, fromAutoHide)
    }

    fun updateGestureVisualization(showGestures: Boolean) {
        gestureManager.updateGestureVisibility(showGestures)
    }

    internal val pendingSwipe get() = gestureManager.pendingSwipe

    fun getGesturePaths(): StateFlow<List<GesturePath>> = gestureManager.gesturePaths

    internal fun onForegroundAppChanged() {
        if (closed) return
        if (!gridStateManager.isGridVisible() && !cursorStateManager.isCursorVisible()) {
            // A hold can be armed even with both cursors off. Keep the original key-up pairing.
            cancelActivation()
            return
        }
        interruptInput()
        gridStateManager.resetToMainGrid()
    }

    fun interruptInput() {
        if (closed) return
        if (::input.isInitialized) input.interrupt()
        resetHolds()
    }

    private fun resetHolds() {
        buttons.interrupt()
        cancelActivation()
        if (::gestureManager.isInitialized) gestureManager.cancelActiveGestures()
        if (::gridActions.isInitialized) gridActions.cleanup()
        if (::cursorActions.isInitialized) cursorActions.cleanup()
    }

    fun cleanup() {
        if (closed) return
        closed = true
        displayObserver?.cancel()
        notificationObserver?.cancel()
        if (::input.isInitialized) input.close()
        resetHolds()
        if (::gestureManager.isInitialized) gestureManager.cleanup()
        if (installedStrategy) C9.getInstance().setShizukuGestureStrategy(null)
        if (::notificationManager.isInitialized) notificationManager.cleanup()
    }
}
