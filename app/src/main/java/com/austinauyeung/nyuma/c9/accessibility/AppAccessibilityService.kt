package com.austinauyeung.nyuma.c9.accessibility

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import androidx.core.content.ContextCompat
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.core.control.CoreManager
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator
import com.austinauyeung.nyuma.c9.core.control.OverlayManager
import com.austinauyeung.nyuma.c9.core.domain.OrientationHandler
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Receives key events, displays overlays, and performs gestures.
 */
class AppAccessibilityService : AccessibilityService(), LifecycleOwner,
    SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var ownerRestored = false
    @Volatile private var connection: Connection? = null

    /** Only expose a connection after settings and all its managers are ready. */
    private inner class Connection {
        val job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, failure ->
            Logger.e("Accessibility service coroutine failed", failure)
        })
        val settings = C9.getInstance().getSettingsFlow()
        val orientation = OrientationHandler(this@AppAccessibilityService, settings)
        lateinit var overlay: OverlayManager
        val core = CoreManager(this@AppAccessibilityService, settings, orientation, scope) { held ->
            ::overlay.isInitialized && overlay.applyTouch(held)
        }
        var receiverRegistered = false
        @Volatile var ready = false
        var lastMode = ModeCoordinator.OverlayMode.OFF
        var previousHide: Boolean? = null
        @Volatile var lastApp: String? = null
        var hideJob: Job? = null

        fun start() {
            val filter = IntentFilter().apply {
                addAction(ACTION_ACTIVATE_GRID)
                addAction(ACTION_RESET_GRID)
                addAction(ACTION_ACTIVATE_CURSOR)
                addAction(ACTION_TOGGLE_CURSOR)
                if (Build.VERSION.SDK_INT >= 28) {
                    addAction(android.app.NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED)
                    addAction(android.app.NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED)
                }
            }
            ContextCompat.registerReceiver(this@AppAccessibilityService, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
            scope.launch {
                C9.getInstance().settingsState.first { it.settings != null }
                if (connection !== this@Connection) return@launch
                try {
                    orientation.initialize(scope)
                    core.initialize()
                    overlay = OverlayManager(
                        this@AppAccessibilityService, scope, getSystemService(WINDOW_SERVICE) as WindowManager,
                        settings, orientation, core, this@AppAccessibilityService, this@AppAccessibilityService,
                    )
                    overlay.initialize()
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                    ready = true
                    instance = this@AppAccessibilityService
                    Logger.i("Overlay accessibility service connected")
                } catch (error: Exception) {
                    Logger.e("Error initializing service", error)
                    disconnect()
                    return@launch
                }
                settings.map { AutoHidePolicy.from(it) }.distinctUntilChanged().collect { refreshConditions() }
            }
        }

        fun close() {
            ready = false
            if (receiverRegistered) safely("unregister receiver") { unregisterReceiver(receiver) }
            receiverRegistered = false
            hideJob?.cancel()
            safely("release input") { core.cleanup() }
            safely("release orientation") { orientation.cleanup() }
            if (::overlay.isInitialized) safely("remove overlay") { overlay.cleanup() }
            job.cancel()
        }
    }

    private val keyguardManager by lazy { getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    private val imm by lazy { getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager }
    // Some Android 7 devices do not report an IME window. Hidden APIs are optional.
    private val windowHeightMethod by lazy {
        runCatching { InputMethodManager::class.java.getMethod("getInputMethodWindowVisibleHeight") }.getOrNull()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val active = connection ?: return
            val action = intent.action
            active.scope.launch {
                if (!active.ready) {
                    C9.getInstance().settingsState.first { it !is SettingsLoadState.Loading }
                    if (!active.ready) return@launch
                }
                when (action) {
                    ACTION_ACTIVATE_GRID -> active.core.activateGridMode(true)
                    ACTION_RESET_GRID -> active.core.resetGrid()
                    ACTION_ACTIVATE_CURSOR -> active.core.activateCursorMode(true)
                    ACTION_TOGGLE_CURSOR -> active.core.toggleCursorScroll()
                    else -> active.core.refreshNotification()
                }
            }
        }
    }

    companion object {
        @Volatile private var instance: AppAccessibilityService? = null

        fun getInstance(): AppAccessibilityService? {
            return instance
        }

        const val ACTION_ACTIVATE_GRID = "com.austinauyeung.nyuma.c9.ACTION_ACTIVATE_GRID"
        const val ACTION_RESET_GRID = "com.austinauyeung.nyuma.c9.ACTION_RESET_GRID"
        const val ACTION_ACTIVATE_CURSOR = "com.austinauyeung.nyuma.c9.ACTION_ACTIVATE_CURSOR"
        const val ACTION_TOGGLE_CURSOR = "com.austinauyeung.nyuma.c9.ACTION_TOGGLE_CURSOR"

        fun activateGridCursor(context: Context) = context.sendCursorCommand(ACTION_ACTIVATE_GRID)
        fun resetGrid(context: Context) = context.sendCursorCommand(ACTION_RESET_GRID)
        fun activateStandardCursor(context: Context) = context.sendCursorCommand(ACTION_ACTIVATE_CURSOR)
        fun toggleCursorScroll(context: Context) = context.sendCursorCommand(ACTION_TOGGLE_CURSOR)

        private fun Context.sendCursorCommand(action: String) {
            val intent = Intent(action).setPackage(packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sendBroadcast(intent, null)
            } else {
                sendBroadcast(intent)
            }
        }
    }

    fun isNodeClickable(pos: Offset?): Boolean {
        val active = connection?.takeIf { it.ready } ?: return false
        val point = active.orientation.screenDimensions.value.toScreen(pos ?: return false)
        val root = applicationWindow()?.root ?: rootInActiveWindow ?: return false
        return containsClick(root, point.x.toInt(), point.y.toInt(), Rect())
    }

    private fun containsClick(node: AccessibilityNodeInfo, x: Int, y: Int, bounds: Rect): Boolean {
        node.getBoundsInScreen(bounds)

        if (!bounds.contains(x, y)) {
            return false
        }

        val isClickable = node.isClickable ||
                node.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
        if (isClickable) {
            return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (containsClick(child, x, y, bounds)) {
                return true
            }
        }

        return false
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        disconnect()
        try {
            if (!ownerRestored) {
                savedStateRegistryController.performRestore(null)
                ownerRestored = true
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            }
            val session = Connection()
            connection = session
            session.start()
        } catch (error: Exception) {
            Logger.e("Could not connect accessibility service", error)
            disconnect()
        }
    }

    private fun Connection.hideForPolicy() {
        val mode = core.modeCoordinator.activeMode.value
        if (mode != ModeCoordinator.OverlayMode.GRID && mode != ModeCoordinator.OverlayMode.CURSOR) return
        lastMode = mode
        if (mode == ModeCoordinator.OverlayMode.CURSOR) {
            core.cursorStateManager.setLastCursorPosition(core.cursorStateManager.cursorState.value?.position)
        }
        forceHideAllOverlays(true)
    }

    private fun Connection.restoreIfHidden() {
        if (core.modeCoordinator.activeMode.value != ModeCoordinator.OverlayMode.AUTOHIDDEN) return
        // A shortcut can activate either mode even when both internal keys are unmapped.
        when (lastMode) {
            ModeCoordinator.OverlayMode.GRID -> core.activateGridMode()
            ModeCoordinator.OverlayMode.CURSOR -> core.activateCursorMode()
            else -> Unit
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOWS_CHANGED, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ->
                connection?.takeIf { it.ready }?.refreshConditions()
            else -> Unit
        }
    }

    // Use the active application, then the focused app underneath an IME, then the top app.
    private fun applicationWindow(): AccessibilityWindowInfo? {
        val apps = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        return apps.firstOrNull { it.isActive } ?: apps.firstOrNull { it.isFocused } ?: apps.firstOrNull()
    }

    private fun keyboardVisible(): Boolean {
        if (windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) return true
        return runCatching { (windowHeightMethod?.invoke(imm) as? Int ?: 0) > 0 }.getOrDefault(false)
    }

    private fun Connection.refreshConditions() {
        try {
            val policy = AutoHidePolicy.from(settings.value)
            val currentApp = applicationWindow()?.root?.packageName?.toString() ?: lastApp
            val appChanged = lastApp != currentApp
            lastApp = currentApp
            val hide = policy.shouldHide(
                currentApp,
                imeVisible = policy.keyboard && keyboardVisible(),
                locked = policy.lock && keyguardManager.isKeyguardLocked,
            )
            if (hide == previousHide && !appChanged) return
            previousHide = hide
            hideJob?.cancel()
            hideJob = scope.launch {
                delay(100L)
                if (hide) hideForPolicy() else restoreIfHidden()
            }
        } catch (error: Exception) {
            Logger.e("Could not refresh auto-hide conditions", error)
        }
    }

    fun showClickableInCurrentApp(): Boolean {
        val active = connection ?: return false
        val settings = active.settings.value
        val pkg = applicationWindow()?.root?.packageName?.toString() ?: active.lastApp
        return (pkg in settings.clickableApps) == (settings.clickableListType == AppListType.ALLOW_LIST)
    }

    override fun onInterrupt() {
        connection?.takeIf { it.ready }?.core?.interruptInput()
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val active = connection?.takeIf { it.ready } ?: return false
        return try {
            active.core.handleKeyEvent(event)
        } catch (error: Exception) {
            Logger.e("Error processing key event", error)
            active.core.interruptInput()
            false
        }
    }

    fun forceHideAllOverlays(fromAutoHide: Boolean) {
        val active = connection?.takeIf { it.ready } ?: return
        active.core.forceHideAllOverlays(fromAutoHide)
        active.overlay.updateOverlayUI()
    }

    fun refreshNotification() {
        connection?.takeIf { it.ready }?.core?.refreshNotification()
    }

    private inline fun safely(operation: String, action: () -> Unit) {
        try {
            action()
        } catch (failure: Exception) {
            Logger.e("Could not $operation", failure)
        }
    }

    private fun disconnect() {
        val previous = connection ?: return
        connection = null
        if (instance === this) instance = null
        previous.close()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            safely("stop lifecycle") { lifecycleRegistry.currentState = Lifecycle.State.CREATED }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        try {
            disconnect()
        } finally {
            try {
                if (ownerRestored) lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            } finally {
                super.onDestroy()
            }
        }
    }
}

internal data class AutoHidePolicy(
    val keyboard: Boolean,
    val lock: Boolean,
    val apps: Set<String>,
    val listType: AppListType,
) {
    fun shouldHide(app: String?, imeVisible: Boolean, locked: Boolean): Boolean =
        (keyboard && imeVisible) || (lock && locked) ||
            (app != null && ((app in apps) == (listType == AppListType.DENY_LIST)))

    companion object {
        fun from(settings: OverlaySettings) = AutoHidePolicy(
            settings.hideOnKeyboardOpen, settings.hideOnLockScreen, settings.autoHideApps, settings.applicationListType
        )
    }
}
