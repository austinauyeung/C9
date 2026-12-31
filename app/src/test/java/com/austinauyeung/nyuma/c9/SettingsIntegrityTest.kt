package com.austinauyeung.nyuma.c9

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepositoryImpl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

internal class TestPreferences(var stored: Preferences = emptyPreferences()) : DataStore<Preferences> {
    private val lock = Mutex()
    var failBeforeCommit = false
    var failAfterCommit = false
    var failRead = false
    override val data: Flow<Preferences> = flow {
        if (failRead) throw IOException("read failure")
        emit(stored)
    }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        lock.withLock {
            val next = transform(stored)
            if (failBeforeCommit) throw IOException("write failure")
            stored = next
            if (failAfterCommit) throw IOException("confirmation failure")
            next
        }
}

class SettingsIntegrityTest {
    @Test
    fun wrongStorageTypeIsIsolatedToItsOwnPreference() = runBlocking {
        val stored = mutablePreferencesOf(
            stringPreferencesKey("cursor_speed") to "fast",
            intPreferencesKey("control_scheme") to 7,
            intPreferencesKey("grid_levels") to 4,
        )
        val result = SettingsRepositoryImpl(TestPreferences(stored)).observeSettings().first() as SettingsLoadState.Ready
        assertEquals(OverlaySettings.DEFAULT.copy(gridLevels = 4), result.settings)
        assertEquals(2, result.warnings.size)
    }

    @Test
    fun normalizationKeepsValidAccelerationAndClampsTheBaseBeforeItsDependents() {
        val s = OverlaySettings(cursorAcceleration = 3, scrollDuration = 100L, continuousScrollDuration = 300L)
        assertFalse(s.validate().isValid)
        assertEquals(3, s.sanitized().cursorAcceleration)
        assertEquals(100L, s.sanitized().continuousScrollDuration)
        val invalid = s.copy(
            activationDuration = -5L, gridLevels = 50, gridCursorFontSize = -5, gridCursorLineWidth = 7,
            visualSize = -1, cursorSpeed = 20, cursorSize = 1000, cursorAccelerationStart = 8000,
            cursorAccelerationDuration = -10L, continuousScrollAccelerationStart = -1L,
            continuousScrollAccelerationDuration = Long.MAX_VALUE, edgeScrollAccelerationStart = Long.MIN_VALUE,
            edgeScrollAccelerationDuration = -4L, scrollDuration = 0, scrollMultiplier = Float.NaN,
            continuousScrollDuration = Long.MIN_VALUE, continuousScrollMultiplier = Float.NEGATIVE_INFINITY,
            edgeScrollDuration = -10L, edgeScrollMultiplier = Float.POSITIVE_INFINITY,
            zoomDuration = Long.MAX_VALUE, zoomFactor = Float.NaN, gridCursorLinesHex = "ZZZZZZ",
            standardCursorHex = "ffAabb", gridCursorNumbersHex = "80AbCdEF", gridCursorBackgroundHex = "#123",
        )
        val fixed = invalid.sanitized()
        assertTrue(fixed.validate().isValid)
        assertEquals(fixed, fixed.sanitized())
        assertEquals(3, fixed.cursorAcceleration)
        assertEquals(OverlaySettings.DEFAULT.gridCursorLinesHex, fixed.gridCursorLinesHex)
        assertEquals("ffAabb", fixed.standardCursorHex)
        assertEquals("80AbCdEF", fixed.gridCursorNumbersHex)
        assertTrue(fixed.continuousScrollMultiplier >= fixed.scrollMultiplier)
        assertTrue(fixed.edgeScrollMultiplier <= fixed.scrollMultiplier)
        assertEquals(10, s.copy(cursorAcceleration = 99).sanitized().cursorAcceleration)
        assertEquals(0, s.copy(cursorAcceleration = -3).sanitized().cursorAcceleration)
    }

    @Test
    fun conflictingKeysAreRejectedWithoutRewritingEitherSavedBinding() = runBlocking {
        val original = mutablePreferencesOf(intPreferencesKey("cursor_activation_key") to 99)
        val store = TestPreferences(original)
        val repository = SettingsRepositoryImpl(store)
        val result = repository.editSettings { it.copy(gridActivationKey = it.cursorActivationKey) }
        assertFalse(result.isValid)
        assertTrue(OverlaySettings.DUPLICATE_KEY in result.errors)
        assertEquals(original, store.stored)
        assertTrue(repository.editSettings {
            it.copy(gridActivationKey = OverlaySettings.KEY_NONE, cursorActivationKey = OverlaySettings.KEY_NONE)
        }.isValid)
    }

    @Test
    fun unknownEnumsAndDuplicateStoredKeysHaveSafeFallbacksAndAVisibleWarning() = runBlocking {
        val stored = mutablePreferencesOf(
            stringPreferencesKey("control_scheme") to "FUTURE_SCHEME",
            stringPreferencesKey("grid_cursor_lines_hex") to "broken",
            intPreferencesKey("grid_activation_key") to 90,
            intPreferencesKey("cursor_activation_key") to 90,
        )
        val loaded = SettingsRepositoryImpl(TestPreferences(stored)).observeSettings().first() as SettingsLoadState.Ready
        assertEquals(OverlaySettings.DEFAULT.controlScheme, loaded.settings.controlScheme)
        assertEquals(90, loaded.settings.gridActivationKey)
        assertEquals(OverlaySettings.KEY_NONE, loaded.settings.cursorActivationKey)
        assertTrue(loaded.settings.validate().isValid)
        assertTrue(OverlaySettings.DUPLICATE_KEY in loaded.warnings)
        assertEquals(3, loaded.warnings.size)
    }

    @Test
    fun rapidEditsBeforeFirstReadPreserveNondefaultsAndBothPackageAdds() = runBlocking {
        val store = TestPreferences(mutablePreferencesOf(intPreferencesKey("grid_activation_key") to 85))
        val repository = SettingsRepositoryImpl(store)
        val first = launch { repository.editSettings { it.copy(cursorSpeed = 8) } }
        val second = launch {
            repository.editSettings { it.copy(cursorRules = it.cursorRules.withException("one", CursorBehavior.SHOW_GRID)) }
        }
        val third = launch {
            repository.editSettings { it.copy(cursorRules = it.cursorRules.withException("two", CursorBehavior.HIDE_ON_ENTRY)) }
        }
        first.join()
        second.join()
        third.join()
        val current = SettingsCodec.decode(store.stored)
        assertEquals(8, current.cursorSpeed)
        assertEquals(85, current.gridActivationKey)
        assertEquals(
            mapOf("one" to CursorBehavior.SHOW_GRID, "two" to CursorBehavior.HIDE_ON_ENTRY),
            current.cursorRules.exceptions,
        )
    }

    @Test
    fun failureDoesNotReportSuccessOrReplaceSettingsWithDefaults() = runBlocking {
        val store = TestPreferences(mutablePreferencesOf(intPreferencesKey("cursor_speed") to 7))
        val repository = SettingsRepositoryImpl(store)
        store.failBeforeCommit = true
        val failure = runCatching { repository.editSettings { it.copy(cursorSpeed = 8) } }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(7, SettingsCodec.decode(store.stored).cursorSpeed)
        store.failRead = true
        assertNull((repository.observeSettings().first() as SettingsLoadState.Error).settings)
        assertTrue(runCatching { repository.exportSettings() }.exceptionOrNull() is IOException)
        store.failBeforeCommit = false
        assertTrue(runCatching { repository.editSettings { throw CancellationException() } }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun readFailureRetainsConfirmedValuesAndRetries() = runBlocking {
        val store = object : DataStore<Preferences> by TestPreferences() {
            var attempts = 0
            override val data = flow<Preferences> {
                val speed = if (attempts++ == 0) 7 else 8
                emit(mutablePreferencesOf(intPreferencesKey("cursor_speed") to speed))
                if (speed == 7) throw IOException("temporarily unavailable")
            }
        }
        val states = withTimeout(5_000L) {
            SettingsRepositoryImpl(store).observeSettings().take(3).toList()
        }
        assertEquals(7, states.first().settings?.cursorSpeed)
        assertTrue(states[1] is SettingsLoadState.Error)
        assertEquals(states.first().settings, states[1].settings)
        assertEquals(8, states.last().settings?.cursorSpeed)
    }

    @Test
    fun exportRetainsSortedStoredValuesAndTrailingNewline() = runBlocking {
        val store = TestPreferences(mutablePreferencesOf(intPreferencesKey("z") to 3, stringPreferencesKey("a") to "test"))
        assertEquals("a=test\nz=3\n", SettingsRepositoryImpl(store).exportSettings())
    }
}
