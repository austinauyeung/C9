package com.austinauyeung.nyuma.c9

import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.accessibility.AutoHidePolicy
import com.austinauyeung.nyuma.c9.core.domain.ScreenDimensions
import com.austinauyeung.nyuma.c9.core.logs.LogManager
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceBehaviorTest {
    @Test
    fun disablingOneHideRuleDoesNotOverrideAnother() {
        val both = AutoHidePolicy.from(OverlaySettings(hideOnKeyboardOpen = true, hideOnLockScreen = true))
        val keyboardOff = both.copy(keyboard = false)
        assertTrue(both.shouldHide("app", imeVisible = true, locked = false))
        assertTrue(keyboardOff.shouldHide("app", imeVisible = true, locked = true))
        assertFalse(keyboardOff.shouldHide("app", imeVisible = true, locked = false))
        assertFalse(keyboardOff.copy(lock = false).shouldHide("app", imeVisible = true, locked = true))
    }

    @Test
    fun changingTheListAffectsTheCurrentAppWithoutAnAppSwitch() {
        val denied = AutoHidePolicy.from(OverlaySettings(autoHideApps = setOf("app")))
        assertTrue(denied.shouldHide("app", false, false))
        assertFalse(denied.copy(apps = emptySet()).shouldHide("app", false, false))
        val allowed = denied.copy(listType = AppListType.ALLOW_LIST)
        assertFalse(allowed.shouldHide("app", false, false))
        assertTrue(allowed.copy(apps = emptySet()).shouldHide("app", false, false))
        assertFalse(allowed.shouldHide(null, false, false))
    }

    @Test
    fun localBoundsTranslateOnceWithoutTargetingSystemBars() {
        val full = ScreenDimensions(1200, 2400)
        for (space in listOf(full, full.inset(20, 90, 40, 150), ScreenDimensions(2400, 1200).inset(100, 0, 80, 20))) {
            val left = space.originX.toFloat()
            val top = space.originY.toFloat()
            val right = left + space.width - 1
            val bottom = top + space.height - 1
            assertEquals(Offset(left, top), space.toScreen(Offset.Zero))
            assertEquals(Offset(right, top), space.toScreen(Offset(space.width.toFloat(), 0f)))
            assertEquals(Offset(left, bottom), space.toScreen(Offset(0f, space.height.toFloat())))
            assertEquals(Offset(right, bottom), space.toScreen(Offset(space.width.toFloat(), space.height.toFloat())))
            val (x, y) = space.center()
            assertEquals(Offset(left + x, top + y), space.toScreen(Offset(x, y)))
        }
        assertEquals(ScreenDimensions(1140, 2160, 20, 90), full.inset(20, 90, 40, 150))
        assertEquals(full, full.inset(0, 2400, 0, 0))
    }

    @Test
    fun concurrentLogsKeepAllFiveHundredAndEvictExactlyOne() {
        LogManager.clear()
        try {
            runBlocking {
                repeat(5) { writer ->
                    launch(Dispatchers.Default) {
                        repeat(100) { index ->
                            LogManager.append(LogManager.LogEntry(level = Logger.Level.DEBUG, message = "$writer-$index"))
                        }
                    }
                }
            }
            val before = LogManager.logs.value
            assertEquals(500, before.map { it.message }.toSet().size)
            val last = LogManager.LogEntry(level = Logger.Level.ERROR, message = "last")
            LogManager.append(last)
            assertEquals(before.drop(1) + last, LogManager.logs.value)
        } finally {
            LogManager.clear()
        }
    }
}
