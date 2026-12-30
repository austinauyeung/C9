package com.austinauyeung.nyuma.c9

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.austinauyeung.nyuma.c9.grid.domain.Grid
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridPointerTest {
    @Test
    fun pointerDoesNotOverwriteLegacyNumberVisibility() {
        for (hidden in listOf(false, true)) {
            val prefs = mutablePreferencesOf(booleanPreferencesKey("hide_numbers") to hidden)
            val original = SettingsCodec.decode(prefs)
            assertFalse(original.showGridPointer)
            SettingsCodec.write(prefs, original.copy(showGridPointer = true))
            val enabled = SettingsCodec.decode(prefs)
            assertTrue(enabled.showGridPointer)
            assertEquals(hidden, enabled.hideNumbers)
            SettingsCodec.write(prefs, enabled.copy(showGridPointer = false))
            assertEquals(original, SettingsCodec.decode(prefs))
        }
    }

    @Test
    fun eachNewPointerDestinationIsTheSelectedCellCenter() {
        var grid = Grid(0f, 0f, 1080f, 1920f, 0)
        for (digit in listOf(3, 7, 5)) {
            val (x, y) = grid.getCellCenter(digit)
            val (w, h) = grid.getCellSize()
            grid = Grid(grid.x + (digit - 1) % 3 * w, grid.y + (digit - 1) / 3 * h, w, h, grid.level + 1)
            val center = grid.getBounds().center
            assertEquals(x, center.x, 0.001f)
            assertEquals(y, center.y, 0.001f)
        }
    }
}
