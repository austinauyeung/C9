package com.austinauyeung.nyuma.c9.settings.ui.autohide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.ui.AppInfo
import com.austinauyeung.nyuma.c9.settings.ui.AppRow
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SettingsTopBar
import com.austinauyeung.nyuma.c9.settings.ui.SimplePreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.loadInstalledApps

@Composable
fun AutoHideAppsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    val manager = LocalContext.current.packageManager
    val installed by produceState<List<AppInfo>?>(null, manager) { value = loadInstalledApps(manager) }
    val settings = settingsState.uiState.collectAsState().value.settings
    val rules = settings.cursorRules
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val ordered = remember(installed, rules.exceptions) { cursorApps(installed.orEmpty(), rules.exceptions.keys) }
    val visible = remember(ordered, query) { ordered.matchingApps(query) }

    Scaffold(topBar = { SettingsTopBar(R.string.cursor_behavior_exceptions, onNavigateBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding()) {
            // Let the search field scroll out of the way on short displays.
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.cursor_behavior_search)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            when {
                installed == null -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                visible.isEmpty() -> item {
                    Text(stringResource(R.string.cursor_behavior_no_results), modifier = Modifier.padding(16.dp))
                }
                else -> items(visible, key = { it.packageName }) { app ->
                    val label = rules.exceptions[app.packageName]?.label()
                        ?: stringResource(R.string.cursor_behavior_inherited, rules.defaultBehavior.label())
                    val edit = {
                        focus.clearFocus()
                        selectedPackage = app.packageName
                    }
                    if (app.appName == app.packageName) {
                        SimplePreferenceItem(title = app.packageName, subtitle = label, onClick = edit)
                    } else {
                        AppRow(app = app, onClick = edit, detail = label)
                    }
                }
            }
        }
    }

    selectedPackage?.let { name ->
        val app = installed?.find { it.packageName == name } ?: AppInfo(name, name)
        CursorBehaviorDialog(
            settings = settings,
            app = app,
            onDismiss = { selectedPackage = null },
            onSelect = { behavior ->
                if (behavior != rules.exceptions[name]) {
                    settingsState.updatePreference(behavior) { current, value ->
                        current.copy(cursorRules = current.cursorRules.withException(name, value))
                    }
                }
                selectedPackage = null
            },
        )
    }
}

internal fun cursorApps(installed: List<AppInfo>, exceptions: Set<String>): List<AppInfo> {
    val (configured, other) = installed.partition { it.packageName in exceptions }
    // Keep rules editable even if an app has since been disabled, removed or lost its launcher icon.
    val missing = exceptions - configured.map { it.packageName }.toSet()
    return configured + missing.sorted().map { AppInfo(it, it) } + other
}

internal fun List<AppInfo>.matchingApps(query: String): List<AppInfo> {
    val term = query.trim()
    return if (term.isEmpty()) this else filter {
        it.appName.contains(term, ignoreCase = true) || it.packageName.contains(term, ignoreCase = true)
    }
}
