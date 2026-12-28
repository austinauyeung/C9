package com.austinauyeung.nyuma.c9

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.shortcuts.GridCursorActivity
import com.austinauyeung.nyuma.c9.shortcuts.GridCursorCreateShortcutActivity
import com.austinauyeung.nyuma.c9.shortcuts.ResetGridActivity
import com.austinauyeung.nyuma.c9.shortcuts.ResetGridCreateShortcutActivity
import com.austinauyeung.nyuma.c9.shortcuts.StandardCursorActivity
import com.austinauyeung.nyuma.c9.shortcuts.StandardCursorCreateShortcutActivity
import com.austinauyeung.nyuma.c9.shortcuts.ToggleCursorActivity
import com.austinauyeung.nyuma.c9.shortcuts.ToggleCursorCreateShortcutActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompatibilityTest {
    @Test
    fun unknownEnumNamesFallBackWithoutDiscardingOtherSettings() {
        // This path logs an Android warning for each unknown enum.
        val prefs = preferencesOf(
            stringPreferencesKey("control_scheme") to "FUTURE_SCHEME",
            stringPreferencesKey("cursor_edge_behavior") to "FUTURE_EDGE",
            stringPreferencesKey("gesture_style") to "FUTURE_STYLE",
            stringPreferencesKey("cursor_image_alignment") to "FUTURE_ALIGNMENT",
            intPreferencesKey("grid_levels") to 4,
        )
        assertEquals(OverlaySettings.DEFAULT.copy(gridLevels = 4), SettingsCodec.decode(prefs))
    }

    @Test
    @Suppress("DEPRECATION")
    fun launcherShortcutsKeepTheirNamesIconsAndViewTargets() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val shortcuts = listOf(
            Triple(GridCursorCreateShortcutActivity::class.java, GridCursorActivity::class.java, "Activate Grid Cursor"),
            Triple(ResetGridCreateShortcutActivity::class.java, ResetGridActivity::class.java, "Reset Grid"),
            Triple(StandardCursorCreateShortcutActivity::class.java, StandardCursorActivity::class.java, "Activate Standard Cursor"),
            Triple(ToggleCursorCreateShortcutActivity::class.java, ToggleCursorActivity::class.java, "Toggle Cursor Scroll"),
        )
        for ((creator, target, label) in shortcuts) {
            val request = Intent(context, creator).setAction(Intent.ACTION_CREATE_SHORTCUT)
            ActivityScenario.launchActivityForResult<Activity>(request).use { scenario ->
                val result = scenario.result
                assertEquals(Activity.RESULT_OK, result.resultCode)
                val data = result.resultData
                assertEquals(label, data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME))
                val shortcut = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
                assertEquals(Intent.ACTION_VIEW, shortcut?.action)
                assertEquals(ComponentName(context, target), shortcut?.component)
                val icon = data.getParcelableExtra<Intent.ShortcutIconResource>(Intent.EXTRA_SHORTCUT_ICON_RESOURCE)
                assertEquals(context.packageName, icon?.packageName)
                assertEquals(context.resources.getResourceName(R.mipmap.ic_launcher), icon?.resourceName)
            }
        }
    }
}
