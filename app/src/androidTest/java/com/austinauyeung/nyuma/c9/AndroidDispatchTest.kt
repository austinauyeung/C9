package com.austinauyeung.nyuma.c9

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.gesture.api.FingerPath
import com.austinauyeung.nyuma.c9.gesture.api.MotionGesture
import com.austinauyeung.nyuma.c9.gesture.standard.DefaultGestureStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidDispatchTest {
    @Test
    fun disconnectedServiceRefusesDispatchWithoutWaitingForACallback() = runBlocking {
        // Android 14 looks up system services even when there is no accessibility connection.
        val backend = withContext(Dispatchers.Main) {
            val service = object : AccessibilityService() {
                init {
                    attachBaseContext(InstrumentationRegistry.getInstrumentation().targetContext)
                }

                override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
                override fun onInterrupt() = Unit
            }
            DefaultGestureStrategy(service)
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
