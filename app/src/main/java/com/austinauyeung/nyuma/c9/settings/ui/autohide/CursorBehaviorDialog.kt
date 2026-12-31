package com.austinauyeung.nyuma.c9.settings.ui.autohide

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.suggestedCursorBehavior
import com.austinauyeung.nyuma.c9.settings.ui.AppInfo

@Composable
internal fun CursorBehavior.label(): String = stringResource(
    when (this) {
        CursorBehavior.MANUAL -> R.string.cursor_behavior_manual
        CursorBehavior.HIDE_ON_ENTRY -> R.string.cursor_behavior_hide
        CursorBehavior.SHOW_STANDARD -> R.string.cursor_behavior_standard
        CursorBehavior.SHOW_GRID -> R.string.cursor_behavior_grid
    },
)

@Composable
internal fun CursorBehaviorDialog(
    settings: OverlaySettings,
    app: AppInfo? = null,
    onDismiss: () -> Unit,
    onSelect: (CursorBehavior?) -> Unit,
) {
    val rules = settings.cursorRules
    val selected = if (app == null) rules.defaultBehavior else rules.exceptions[app.packageName]
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 400.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            // Keep all choices reachable on short screens and with large system text.
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                Text(
                    text = app?.appName ?: stringResource(R.string.cursor_behavior_default),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                Column(Modifier.selectableGroup()) {
                    if (app != null) {
                        BehaviorOption(
                            title = stringResource(R.string.cursor_behavior_use_default),
                            description = rules.defaultBehavior.label(),
                            selected = selected == null,
                            onClick = { onSelect(null) },
                        )
                    }
                    for (behavior in CursorBehavior.entries) {
                        val hint = when (behavior) {
                            CursorBehavior.MANUAL -> R.string.cursor_behavior_manual_hint
                            CursorBehavior.HIDE_ON_ENTRY -> R.string.cursor_behavior_hide_hint
                            CursorBehavior.SHOW_STANDARD, CursorBehavior.SHOW_GRID -> {
                                val key = if (behavior == CursorBehavior.SHOW_STANDARD) settings.cursorActivationKey
                                else settings.gridActivationKey
                                if (key == OverlaySettings.KEY_NONE) R.string.cursor_behavior_shortcut
                                else R.string.cursor_behavior_show_hint
                            }
                        }
                        BehaviorOption(
                            title = behavior.label(),
                            description = stringResource(hint),
                            selected = selected == behavior,
                            suggested = selected?.autoShows != true && behavior == settings.suggestedCursorBehavior,
                            onClick = { onSelect(behavior) },
                        )
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text(stringResource(R.string.general_cancel))
                }
            }
        }
    }
}

@Composable
private fun BehaviorOption(
    title: String,
    description: String,
    selected: Boolean,
    suggested: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (suggested) {
                Text(
                    stringResource(R.string.cursor_behavior_suggested),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
