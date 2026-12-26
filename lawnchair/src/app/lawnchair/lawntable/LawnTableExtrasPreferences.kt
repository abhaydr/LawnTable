/*
 * Copyright 2026, LawnTable
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.lawntable

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import app.lawnchair.lawnchairApp
import app.lawnchair.lawntable.clipboard.ClearClipboardTileService
import app.lawnchair.lawntable.folder.widget.LargeFolderWidgetProvider
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R

@Composable
fun LawnTableExtrasPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hidePrivateSpaceWhenLocked by remember(context) {
        mutableStateOf(LawnTablePreferences.isHidePrivateSpaceWhenLocked(context))
    }
    var clipboardTileEnabled by remember(context) {
        mutableStateOf(isClipboardTileEnabled(context))
    }
    var clearClipboardOnLock by remember(context) {
        mutableStateOf(LawnTablePreferences.isClearClipboardOnLock(context))
    }
    var clipboardAutoExpireEnabled by remember(context) {
        mutableStateOf(LawnTablePreferences.isClipboardAutoExpireEnabled(context))
    }
    var clipboardAutoExpireSeconds by remember(context) {
        mutableIntStateOf(LawnTablePreferences.getClipboardAutoExpireSeconds(context))
    }
    var clipboardAutoExpireNotify by remember(context) {
        mutableStateOf(LawnTablePreferences.isClipboardAutoExpireNotifyEnabled(context))
    }
    var urlCleanerEnabled by remember(context) {
        mutableStateOf(LawnTablePreferences.isUrlCleanerEnabled(context))
    }
    var urlCleanerNotify by remember(context) {
        mutableStateOf(LawnTablePreferences.isUrlCleanerNotifyEnabled(context))
    }
    var urlCleanerCustomParams by remember(context) {
        mutableStateOf(LawnTablePreferences.getUrlCleanerCustomParams(context))
    }
    var showCustomParamsDialog by remember { mutableStateOf(false) }
    val isAccessibilityServiceBound = remember(context) {
        context.lawnchairApp.isAccessibilityServiceBound()
    }
    var largeFolderWidgetEnabled by remember(context) {
        mutableStateOf(isLargeFolderWidgetEnabled(context))
    }

    if (showCustomParamsDialog) {
        UrlCleanerCustomParamsDialog(
            initialValue = urlCleanerCustomParams,
            onDismiss = { showCustomParamsDialog = false },
            onSave = { updated ->
                urlCleanerCustomParams = updated
                LawnTablePreferences.setUrlCleanerCustomParams(context, updated)
                showCustomParamsDialog = false
            },
        )
    }

    LawnTableExtrasPreferencesContent(
        hidePrivateSpaceWhenLocked = hidePrivateSpaceWhenLocked,
        onHidePrivateSpaceWhenLockedChange = { hidden ->
            hidePrivateSpaceWhenLocked = hidden
            LawnTablePreferences.setHidePrivateSpaceWhenLocked(context, hidden)
        },
        clipboardTileEnabled = clipboardTileEnabled,
        onClipboardTileEnabledChange = { enabled ->
            clipboardTileEnabled = enabled
            setClipboardTileEnabled(context, enabled)
        },
        clearClipboardOnLock = clearClipboardOnLock,
        onClearClipboardOnLockChange = { enabled ->
            clearClipboardOnLock = enabled
            LawnTablePreferences.setClearClipboardOnLock(context, enabled)
        },
        clipboardAutoExpireEnabled = clipboardAutoExpireEnabled,
        onClipboardAutoExpireEnabledChange = { enabled ->
            clipboardAutoExpireEnabled = enabled
            LawnTablePreferences.setClipboardAutoExpireEnabled(context, enabled)
        },
        clipboardAutoExpireSeconds = clipboardAutoExpireSeconds,
        onClipboardAutoExpireSecondsChange = { seconds ->
            clipboardAutoExpireSeconds = seconds
            LawnTablePreferences.setClipboardAutoExpireSeconds(context, seconds)
        },
        clipboardAutoExpireNotify = clipboardAutoExpireNotify,
        onClipboardAutoExpireNotifyChange = { enabled ->
            clipboardAutoExpireNotify = enabled
            LawnTablePreferences.setClipboardAutoExpireNotifyEnabled(context, enabled)
        },
        urlCleanerEnabled = urlCleanerEnabled,
        onUrlCleanerEnabledChange = { enabled ->
            urlCleanerEnabled = enabled
            LawnTablePreferences.setUrlCleanerEnabled(context, enabled)
        },
        urlCleanerNotify = urlCleanerNotify,
        onUrlCleanerNotifyChange = { enabled ->
            urlCleanerNotify = enabled
            LawnTablePreferences.setUrlCleanerNotifyEnabled(context, enabled)
        },
        urlCleanerCustomParams = urlCleanerCustomParams,
        onEditUrlCleanerCustomParams = { showCustomParamsDialog = true },
        isAccessibilityServiceBound = isAccessibilityServiceBound,
        largeFolderWidgetEnabled = largeFolderWidgetEnabled,
        onLargeFolderWidgetEnabledChange = { enabled ->
            largeFolderWidgetEnabled = enabled
            setLargeFolderWidgetEnabled(context, enabled)
        },
        modifier = modifier,
    )
}

@Composable
private fun LawnTableExtrasPreferencesContent(
    hidePrivateSpaceWhenLocked: Boolean,
    onHidePrivateSpaceWhenLockedChange: (Boolean) -> Unit,
    clipboardTileEnabled: Boolean,
    onClipboardTileEnabledChange: (Boolean) -> Unit,
    clearClipboardOnLock: Boolean,
    onClearClipboardOnLockChange: (Boolean) -> Unit,
    clipboardAutoExpireEnabled: Boolean,
    onClipboardAutoExpireEnabledChange: (Boolean) -> Unit,
    clipboardAutoExpireSeconds: Int,
    onClipboardAutoExpireSecondsChange: (Int) -> Unit,
    clipboardAutoExpireNotify: Boolean,
    onClipboardAutoExpireNotifyChange: (Boolean) -> Unit,
    urlCleanerEnabled: Boolean,
    onUrlCleanerEnabledChange: (Boolean) -> Unit,
    urlCleanerNotify: Boolean,
    onUrlCleanerNotifyChange: (Boolean) -> Unit,
    urlCleanerCustomParams: String,
    onEditUrlCleanerCustomParams: () -> Unit,
    isAccessibilityServiceBound: Boolean,
    largeFolderWidgetEnabled: Boolean,
    onLargeFolderWidgetEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val autoExpireEntries = remember {
        listOf(
            ListPreferenceEntry(value = 15) { stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_15s) },
            ListPreferenceEntry(value = 30) { stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_30s) },
            ListPreferenceEntry(value = 60) { stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_60s) },
            ListPreferenceEntry(value = 120) { stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_120s) },
            ListPreferenceEntry(value = 300) { stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_300s) },
        )
    }

    PreferenceLayout(
        label = stringResource(id = R.string.lawntable_extras_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = stringResource(id = R.string.lawntable_private_space_section_label),
        ) {
            SwitchPreference(
                checked = hidePrivateSpaceWhenLocked,
                onCheckedChange = onHidePrivateSpaceWhenLockedChange,
                label = stringResource(id = R.string.lawntable_hide_private_space_when_locked_label),
                description = stringResource(id = R.string.lawntable_hide_private_space_when_locked_description),
            )
        }

        PreferenceGroup(
            heading = stringResource(id = R.string.lawntable_clipboard_section_label),
        ) {
            SwitchPreference(
                checked = clipboardTileEnabled,
                onCheckedChange = onClipboardTileEnabledChange,
                label = stringResource(id = R.string.lawntable_clipboard_tile_enabled_label),
                description = stringResource(id = R.string.lawntable_clipboard_tile_enabled_description),
            )
            SwitchPreference(
                checked = clearClipboardOnLock,
                onCheckedChange = onClearClipboardOnLockChange,
                label = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_label),
                description = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_description),
            )
            SwitchPreference(
                checked = clipboardAutoExpireEnabled,
                onCheckedChange = onClipboardAutoExpireEnabledChange,
                label = stringResource(id = R.string.lawntable_clipboard_auto_expire_label),
                description = stringResource(id = R.string.lawntable_clipboard_auto_expire_description),
            )
            if (clipboardAutoExpireEnabled) {
                ListPreference(
                    entries = autoExpireEntries,
                    value = clipboardAutoExpireSeconds,
                    onValueChange = onClipboardAutoExpireSecondsChange,
                    label = stringResource(id = R.string.lawntable_clipboard_auto_expire_delay_label),
                )
                SwitchPreference(
                    checked = clipboardAutoExpireNotify,
                    onCheckedChange = onClipboardAutoExpireNotifyChange,
                    label = stringResource(id = R.string.lawntable_clipboard_auto_expire_notify_label),
                )
            }
            if ((clearClipboardOnLock || clipboardAutoExpireEnabled) && !isAccessibilityServiceBound) {
                WarningPreference(
                    text = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_accessibility_warning),
                )
            }
        }

        PreferenceGroup(
            heading = stringResource(id = R.string.lawntable_url_cleaner_section_label),
        ) {
            SwitchPreference(
                checked = urlCleanerEnabled,
                onCheckedChange = onUrlCleanerEnabledChange,
                label = stringResource(id = R.string.lawntable_url_cleaner_enabled_label),
                description = stringResource(id = R.string.lawntable_url_cleaner_enabled_description),
            )
            if (urlCleanerEnabled) {
                SwitchPreference(
                    checked = urlCleanerNotify,
                    onCheckedChange = onUrlCleanerNotifyChange,
                    label = stringResource(id = R.string.lawntable_url_cleaner_notify_label),
                )
                ClickablePreference(
                    label = stringResource(id = R.string.lawntable_url_cleaner_custom_params_label),
                    subtitle = urlCleanerCustomParams.ifBlank {
                        stringResource(id = R.string.lawntable_url_cleaner_custom_params_empty)
                    },
                    onClick = onEditUrlCleanerCustomParams,
                )
            }
        }

        app.lawnchair.lawntable.accessibility.LawnTableAccessibilityPreferencesSections()

        PreferenceGroup(
            heading = stringResource(id = R.string.lawntable_large_folder_section_label),
        ) {
            SwitchPreference(
                checked = largeFolderWidgetEnabled,
                onCheckedChange = onLargeFolderWidgetEnabledChange,
                label = stringResource(id = R.string.lawntable_large_folder_widget_enabled_label),
                description = stringResource(id = R.string.lawntable_large_folder_widget_enabled_description),
            )
        }
    }
}

private fun isClipboardTileEnabled(context: Context): Boolean {
    val componentName = ComponentName(context, ClearClipboardTileService::class.java)
    return context.packageManager.getComponentEnabledSetting(componentName) ==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
}

private fun setClipboardTileEnabled(context: Context, enabled: Boolean) {
    val componentName = ComponentName(context, ClearClipboardTileService::class.java)
    setComponentEnabled(context, componentName, enabled)
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        statusBarManager?.requestAddTileService(
            componentName,
            context.getString(R.string.clear_clipboard_tile_label),
            Icon.createWithResource(context, R.drawable.ic_clear_clipboard),
            ContextCompat.getMainExecutor(context),
        ) { }
    }
}

private fun isLargeFolderWidgetEnabled(context: Context): Boolean {
    val componentName = ComponentName(context, LargeFolderWidgetProvider::class.java)
    val state = context.packageManager.getComponentEnabledSetting(componentName)
    return state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ||
        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
}

private fun setLargeFolderWidgetEnabled(context: Context, enabled: Boolean) {
    val componentName = ComponentName(context, LargeFolderWidgetProvider::class.java)
    setComponentEnabled(context, componentName, enabled)
}

private fun setComponentEnabled(context: Context, componentName: ComponentName, enabled: Boolean) {
    val newState = if (enabled) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
    context.packageManager.setComponentEnabledSetting(
        componentName,
        newState,
        PackageManager.DONT_KILL_APP,
    )
}

@Composable
private fun UrlCleanerCustomParamsDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(id = R.string.lawntable_url_cleaner_custom_params_label))
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text(text = stringResource(id = R.string.lawntable_url_cleaner_custom_params_hint))
                    },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }) {
                Text(text = stringResource(id = R.string.lawntable_url_cleaner_custom_params_save))
            }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = { text = "" }) {
                    Text(text = stringResource(id = R.string.lawntable_url_cleaner_custom_params_reset))
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(id = R.string.lawntable_url_cleaner_custom_params_cancel))
                }
            }
        },
    )
}
