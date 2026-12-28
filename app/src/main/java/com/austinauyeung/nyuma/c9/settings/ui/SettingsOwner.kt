package com.austinauyeung.nyuma.c9.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.ui.AppTheme
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState

internal fun ComponentActivity.obtainSettings(): SettingsState {
    val app = C9.getInstance()
    val factory = SettingsState.Factory(app.settingsRepository, app.settingsState)
    return ViewModelProvider(this, factory)[SettingsState::class.java]
}

@Composable
internal fun SettingsContent(settingsState: SettingsState, content: @Composable () -> Unit) {
    val state by settingsState.uiState.collectAsState()
    val load = state.load
    AppTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            if (load.settings == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val label = if (load is SettingsLoadState.Error) R.string.settings_read_failed
                    else R.string.settings_loading
                    Text(stringResource(label))
                }
            } else {
                Column {
                    val notice = when {
                        load is SettingsLoadState.Error -> R.string.settings_using_previous
                        load is SettingsLoadState.Ready && OverlaySettings.DUPLICATE_KEY in load.warnings ->
                            R.string.settings_stored_conflict
                        load is SettingsLoadState.Ready && load.warnings.isNotEmpty() -> R.string.settings_recovered
                        else -> null
                    }
                    notice?.let { SettingsNotice(it) }
                    state.message?.let { SettingsNotice(it, settingsState::dismissMessage) }
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsNotice(label: Int, dismiss: (() -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.errorContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(label), modifier = Modifier.weight(1f))
            if (dismiss != null) {
                TextButton(onClick = dismiss) { Text(stringResource(R.string.settings_dismiss)) }
            }
        }
    }
}
