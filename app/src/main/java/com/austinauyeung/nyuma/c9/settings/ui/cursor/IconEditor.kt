package com.austinauyeung.nyuma.c9.settings.ui.cursor

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.cursor.domain.IconAlignment
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SimplePreferenceItem
import java.io.File

@Composable
internal fun IconEditor(
    @StringRes title: Int,
    @StringRes fallback: Int,
    path: String?,
    alignment: IconAlignment,
    enabled: Boolean,
    onIconChange: (Uri?) -> Unit,
    onAlign: (IconAlignment) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val picker = rememberUnifiedImagePickerLauncher(onIconChange)

    SettingsPage(title, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.settings_configure)) {
            val hasIcon = !path.isNullOrEmpty() && File(path).exists()
            SimplePreferenceItem(
                title = stringResource(if (hasIcon) R.string.settings_change_icon else R.string.settings_set_icon),
                subtitle = stringResource(R.string.settings_icon_formats),
                onClick = { picker.launch(context) },
                enabled = enabled,
            )
            DropdownPreferenceItem(
                title = stringResource(R.string.settings_icon_alignment),
                subtitle = when (alignment) {
                    IconAlignment.TOP_LEFT -> stringResource(R.string.settings_icon_align_top_left)
                    IconAlignment.CENTER -> stringResource(R.string.settings_icon_align_center)
                },
                selectedOption = alignment,
                options = listOf(
                    IconAlignment.TOP_LEFT to stringResource(R.string.settings_top_left),
                    IconAlignment.CENTER to stringResource(R.string.settings_center),
                ),
                onOptionSelected = onAlign,
                enabled = enabled,
            )
            SimplePreferenceItem(
                title = stringResource(R.string.settings_clear_icon),
                subtitle = stringResource(fallback),
                onClick = { onIconChange(null) },
                enabled = enabled,
            )
        }
    }
}
