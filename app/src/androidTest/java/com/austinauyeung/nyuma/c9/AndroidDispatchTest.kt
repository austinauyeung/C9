package com.austinauyeung.nyuma.c9

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.austinauyeung.nyuma.c9.core.control.CoreManager
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.OrientationHandler
import com.austinauyeung.nyuma.c9.gesture.api.FingerPath
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.standard.DefaultGestureStrategy
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidDispatchTest {
    private fun testService() = object : AccessibilityService() {
        init {
            attachBaseContext(InstrumentationRegistry.getInstrumentation().targetContext)
        }

        override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
        override fun onInterrupt() = Unit
    }

    @Test
    fun delayedActivationCannotOverrideTheDestinationApp() = runBlocking {
        withContext(Dispatchers.Main.immediate) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            val service = testService()
            val settings = MutableStateFlow(
                OverlaySettings(
                    activationDuration = 50L, showNotification = false,
                    cursorActivationKey = KeyEvent.KEYCODE_1, gridActivationKey = KeyEvent.KEYCODE_2,
                )
            )
            var changeAtTimeout = false
            lateinit var core: CoreManager
            core = CoreManager(service, settings, OrientationHandler(service, settings), scope, { checkApp ->
                if (checkApp && changeAtTimeout) core.onForegroundAppChanged()
            }) { true }
            try {
                core.initialize()
                val mode = core.modeCoordinator.activeMode

                // The old key must not toggle off an automatically shown cursor.
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_1))
                core.onForegroundAppChanged()
                core.applyCursorMode(OverlayMode.CURSOR, false)
                delay(130)
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_1))
                assertEquals(OverlayMode.CURSOR, mode.value)
                core.applyCursorMode(OverlayMode.OFF, false)

                // The foreground change may only be detected by the timer itself.
                changeAtTimeout = true
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_2))
                delay(130)
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_2))
                assertEquals(OverlayMode.OFF, mode.value)

                changeAtTimeout = false
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_2))
                delay(130)
                core.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_2))
                assertEquals(OverlayMode.GRID, mode.value)
            } finally {
                core.cleanup()
                scope.cancel()
            }
        }
    }

    @Test
    fun disconnectedServiceRefusesDispatchWithoutWaitingForACallback() = runBlocking {
        // Android 14 looks up system services even when there is no accessibility connection.
        val backend = withContext(Dispatchers.Main) {
            DefaultGestureStrategy(testService())
        }
        assertEquals(Build.VERSION.SDK_INT >= 26, backend.supportsMotion)
        val path = FingerPath(Offset(100f, 150f), Offset(100f, 350f))
        withTimeout(2000) {
            repeat(2) {
                val tap = backend.createTap()
                assertFalse(tap.start(path.start))
                tap.cancel()
                val scroll = MotionGesture(path, null, 200L, GestureStyle.FIXED_2, smooth = true)
                assertFalse(backend.performGesture(scroll) { error("Unexpectedly accepted input") })
            }
        }
    }
}
