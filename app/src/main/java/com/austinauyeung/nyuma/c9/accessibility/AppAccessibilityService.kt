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
        val core = CoreManager(
            this@AppAccessibilityService, settings, orientation, scope,
            refreshInputPriority = { checkApp -> refreshConditions(inputCheck = true, checkApp = checkApp) },
        ) { held ->
            ::overlay.isInitialized && overlay.applyTouch(held)
        }
        var receiverRegistered = false
        @Volatile var ready = false
        val cursorSession = CursorSession()
        var policy = CursorBehaviorPolicy.from(settings.value)
        @Volatile var conditions: CursorConditions? = null
        var behaviorJob: Job? = null

        fun start() {
            val filter = IntentFilter().apply {
                cursorCommands.forEach { addAction(it) }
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
                settings.map { CursorBehaviorPolicy.from(it) }.distinctUntilChanged().collect {
                    policy = it
                    refreshConditions()
                }
            }
        }

        fun close() {
            ready = false
            if (receiverRegistered) safely("unregister receiver") { unregisterReceiver(receiver) }
            receiverRegistered = false
            behaviorJob?.cancel()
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
                if (action in cursorCommands) {
                    active.refreshConditions(inputCheck = true)
                    if (active.conditions?.systemHasPriority == true) return@launch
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

        private val cursorCommands = setOf(
            ACTION_ACTIVATE_GRID, ACTION_RESET_GRID, ACTION_ACTIVATE_CURSOR, ACTION_TOGGLE_CURSOR,
        )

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

    private fun Connection.refreshConditions(inputCheck: Boolean = false, checkApp: Boolean = false) {
        try {
            // Input can arrive before Android reports a window change.
            val locked = policy.lock && keyguardManager.isKeyguardLocked
            val typing = policy.keyboard && !locked && keyboardVisible()
            val wasBlocked = conditions?.systemHasPriority == true
            if (inputCheck && !checkApp && (locked || typing) == wasBlocked) return
            // Don't wait for a foreground app's accessibility tree to start passing keys through.
            val currentApp = if (locked || (inputCheck && typing)) {
                conditions?.app
            } else {
                val observed = applicationWindow()?.root?.packageName?.toString()
                val previous = conditions?.app
                // The window list can still point to a detached app during a switch.
                // Use the active root to veto old input, never to select an app rule.
                if (checkApp && observed == null && previous != null &&
                    rootInActiveWindow?.packageName?.toString() != previous
                ) {
                    core.onForegroundAppChanged()
                }
                observed ?: previous
            }
            val next = policy.resolve(currentApp, imeVisible = typing, locked = locked)
            if (next == conditions) return
            // The destination may use the same cursor. Drop the old app's input before
            // the entry delay, including any swipe or final grid digit awaiting key-up.
            val previousApp = conditions?.app
            if (previousApp != null && previousApp != next.app) core.onForegroundAppChanged()
            conditions = next
            behaviorJob?.cancel()
            // A shortcut or key handler needs the new priority before it continues.
            if (next.systemHasPriority || wasBlocked) {
                applyConditions(next)
            } else {
                behaviorJob = scope.launch {
                    delay(100L)
                    applyConditions(next)
                }
            }
        } catch (error: Exception) {
            Logger.e("Could not refresh cursor behavior", error)
        }
    }

    private fun Connection.applyConditions(next: CursorConditions) {
        val target = cursorSession.update(next, core.modeCoordinator.activeMode.value)
        core.applyCursorMode(target, next.systemHasPriority)
    }

    fun showClickableInCurrentApp(): Boolean {
        val active = connection ?: return false
        val settings = active.settings.value
        val pkg = applicationWindow()?.root?.packageName?.toString() ?: active.conditions?.app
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
