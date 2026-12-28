package com.austinauyeung.nyuma.c9.settings.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.settings.domain.Defaults
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Bridges settings with UI.
 */
class SettingsState(
    private val settingsRepository: SettingsRepository,
    loads: StateFlow<SettingsLoadState>,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState(load = loads.value))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            loads.collect { load -> _uiState.update { it.copy(load = load) } }
        }
    }

    private fun save(failureMessage: Int, operation: suspend () -> Int?) {
        viewModelScope.launch {
            val message = try {
                operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Logger.e("Failed to save settings", failure)
                failureMessage
            }
            // An unrelated successful edit must not hide a failure before it can be read.
            if (message != null) _uiState.update { it.copy(message = message) }
        }
    }

    private fun updateSettings(transform: (OverlaySettings) -> OverlaySettings) {
        save(R.string.settings_save_failed) {
            val result = settingsRepository.editSettings(transform)
            when {
                result.isValid -> null
                OverlaySettings.DUPLICATE_KEY in result.errors -> R.string.settings_conflicting_keys
                else -> R.string.settings_adjusted
            }
        }
    }

    fun replaceIcon(role: IconRole, context: Context, uri: Uri?) {
        val app = context.applicationContext
        save(R.string.settings_icon_failed) {
            settingsRepository.replaceIcon(role, app, uri)
            null
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun <T> updatePreference(value: T, updater: (OverlaySettings, T) -> OverlaySettings) {
        updateSettings { settings -> updater(settings, value) }
    }

    fun updateAccessibilityServiceStatus(isEnabled: Boolean) {
        _uiState.update { it.copy(isAccessibilityServiceEnabled = isEnabled) }
    }

    fun updateGridActivationKey(keyCode: Int) {
        updateSettings { it.copy(gridActivationKey = keyCode) }
    }

    fun updateCursorActivationKey(keyCode: Int) {
        updateSettings { it.copy(cursorActivationKey = keyCode) }
    }

    fun updateScrollUpKey(keyCode: Int) {
        updateSettings { it.copy(scrollUpKey = keyCode) }
    }

    fun updateScrollDownKey(keyCode: Int) {
        updateSettings { it.copy(scrollDownKey = keyCode) }
    }

    fun updateScrollLeftKey(keyCode: Int) {
        updateSettings { it.copy(scrollLeftKey = keyCode) }
    }

    fun updateScrollRightKey(keyCode: Int) {
        updateSettings { it.copy(scrollRightKey = keyCode) }
    }

    fun resetScrollKeys() {
        updateSettings {
            it.copy(
                scrollUpKey = Defaults.Settings.SCROLL_UP_KEY,
                scrollDownKey = Defaults.Settings.SCROLL_DOWN_KEY,
                scrollLeftKey = Defaults.Settings.SCROLL_LEFT_KEY,
                scrollRightKey = Defaults.Settings.SCROLL_RIGHT_KEY,
            )
        }
    }

    fun requestHideAllOverlays() {
        val serviceInstance = AppAccessibilityService.getInstance()
        serviceInstance?.forceHideAllOverlays(false)
    }

    fun updateAllowPassthrough(allow: Boolean) {
        updateSettings { it.copy(allowPassthrough = allow) }
    }

    fun updateDisableTouchscreen(disable: Boolean) {
        updateSettings { it.copy(disableTouchscreen = disable) }
    }

    fun updateEnableShizukuIntegration(integrate: Boolean) {
        updateSettings { it.copy(enableShizukuIntegration = integrate) }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val loads: StateFlow<SettingsLoadState>,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsState::class.java)) {
                return SettingsState(settingsRepository, loads) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

data class SettingsUiState(
    val load: SettingsLoadState = SettingsLoadState.Loading,
    val isAccessibilityServiceEnabled: Boolean = false,
    val message: Int? = null,
) {
    val settings: OverlaySettings get() = load.settings ?: OverlaySettings.DEFAULT
}
