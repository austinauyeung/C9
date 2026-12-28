package com.austinauyeung.nyuma.c9.settings.repository

import android.content.Context
import android.net.Uri
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.flow.Flow

sealed interface SettingsLoadState {
    val settings: OverlaySettings?

    data object Loading : SettingsLoadState {
        override val settings: OverlaySettings? = null
    }

    data class Ready(
        override val settings: OverlaySettings,
        val warnings: List<String> = emptyList(),
    ) : SettingsLoadState

    data class Error(override val settings: OverlaySettings?) : SettingsLoadState
}

interface SettingsRepository {
    fun observeSettings(): Flow<SettingsLoadState>

    /** The transform runs against the latest stored value, inside a single transaction. */
    suspend fun editSettings(transform: (OverlaySettings) -> OverlaySettings): OverlaySettings.ValidationResult

    /** A null URI explicitly clears this role. A cancelled picker does not call this method. */
    suspend fun replaceIcon(role: IconRole, context: Context, uri: Uri?)

    suspend fun exportSettings(): String
}
