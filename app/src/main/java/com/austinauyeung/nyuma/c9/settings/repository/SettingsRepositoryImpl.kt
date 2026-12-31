package com.austinauyeung.nyuma.c9.settings.repository

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    private val edits = Mutex()
    private val icons = IconStorage(dataStore)

    override fun observeSettings(): Flow<SettingsLoadState> = flow {
        var confirmed: OverlaySettings? = null
        var retryDelay = 1_000L
        emitAll(
            dataStore.data.map<Preferences, SettingsLoadState> { preferences ->
                val warnings = mutableListOf<String>()
                val raw = SettingsCodec.decode(preferences) { warnings.add(it) }
                val next = raw.sanitized { warnings.add(it) }
                confirmed = next
                retryDelay = 1_000L
                SettingsLoadState.Ready(next, warnings)
            }.retryWhen { cause, _ ->
                if (cause is CancellationException || cause !is Exception) throw cause
                emit(SettingsLoadState.Error(confirmed))
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(30_000L)
                true
            }
        )
    }.flowOn(Dispatchers.IO)

    override suspend fun editSettings(
        transform: (OverlaySettings) -> OverlaySettings,
    ): OverlaySettings.ValidationResult = edits.withLock {
        // Enter in submission order before switching dispatchers for decoding and writing.
        withContext(Dispatchers.IO) {
            val errors = mutableListOf<String>()
            dataStore.edit { preferences ->
                val current = SettingsCodec.decode(preferences).sanitized()
                val candidate = transform(current)
                check(IconRole.entries.all { it.path(current) == it.path(candidate) }) {
                    "Change icon paths through replaceIcon"
                }
                val normalized = candidate.sanitized { errors.add(it) }
                if (!candidate.hasKeyConflict) SettingsCodec.write(preferences, normalized)
            }
            OverlaySettings.ValidationResult(errors.isEmpty(), errors)
        }
    }

    override suspend fun replaceIcon(role: IconRole, context: Context, uri: Uri?) {
        icons.replace(role, { context.filesDir }) { directory ->
            uri?.let { stageIcon(directory, context.contentResolver, it) }
        }
    }

    override suspend fun exportSettings(): String = withContext(Dispatchers.IO) {
        val values = dataStore.data.first().asMap()
        buildString {
            for ((key, value) in values.entries.sortedBy { it.key.name }) {
                appendLine("${key.name}=$value")
            }
        }
    }
}
