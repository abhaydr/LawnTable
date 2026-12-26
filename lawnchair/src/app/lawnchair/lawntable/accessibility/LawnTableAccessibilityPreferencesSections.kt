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

package app.lawnchair.lawntable.accessibility

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lawnchair.lawnchairApp
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import com.android.launcher3.R

/**
 * Isolated, modular preference sections for LawnTable's accessibility-powered features:
 * - Volume / Brightness Edge Sliders
 * - Universal Text Copy / Select Mode
 * - Privacy-Safe Quick Screenshot
 */
@Composable
fun LawnTableAccessibilityPreferencesSections() {
    val context = LocalContext.current
    val isAccessibilityBound = remember(context) {
        context.lawnchairApp.isAccessibilityServiceBound()
    }

    EdgeSlidersPreferenceSection(
        context = context,
        isAccessibilityBound = isAccessibilityBound,
    )
    UniversalCopyPreferenceSection(
        context = context,
        isAccessibilityBound = isAccessibilityBound,
    )
    QuickScreenshotPreferenceSection(
        context = context,
        isAccessibilityBound = isAccessibilityBound,
    )
}

@Composable
private fun EdgeSlidersPreferenceSection(
    context: Context,
    isAccessibilityBound: Boolean,
) {
    var enabled by remember(context) { mutableStateOf(LawnTablePreferences.isEdgeSlidersEnabled(context)) }
    var leftAction by remember(context) { mutableStateOf(LawnTablePreferences.getEdgeLeftAction(context)) }
    var rightAction by remember(context) { mutableStateOf(LawnTablePreferences.getEdgeRightAction(context)) }
    var widthPercent by remember(context) { mutableIntStateOf(LawnTablePreferences.getEdgeSliderWidthPercent(context)) }
    var heightPercent by remember(context) { mutableIntStateOf(LawnTablePreferences.getEdgeSliderHeightPercent(context)) }
    var verticalPosition by remember(context) { mutableStateOf(LawnTablePreferences.getEdgeVerticalPosition(context)) }
    var haptics by remember(context) { mutableStateOf(LawnTablePreferences.isEdgeSliderHapticsEnabled(context)) }
    var canWriteSettings by remember(context) { mutableStateOf(Settings.System.canWrite(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canWriteSettings = Settings.System.canWrite(context)
    }

    val actionEntries = remember {
        listOf(
            ListPreferenceEntry(value = EdgeSliderAction.NONE.prefValue) { stringResource(id = R.string.lawntable_edge_action_none) },
            ListPreferenceEntry(value = EdgeSliderAction.BRIGHTNESS.prefValue) { stringResource(id = R.string.lawntable_edge_action_brightness) },
            ListPreferenceEntry(value = EdgeSliderAction.VOLUME.prefValue) { stringResource(id = R.string.lawntable_edge_action_volume) },
        )
    }
    val widthEntries = remember {
        listOf(
            ListPreferenceEntry(value = 4) { stringResource(id = R.string.lawntable_edge_width_small) },
            ListPreferenceEntry(value = 5) { stringResource(id = R.string.lawntable_edge_width_medium) },
            ListPreferenceEntry(value = 8) { stringResource(id = R.string.lawntable_edge_width_wide) },
        )
    }
    val heightEntries = remember {
        listOf(
            ListPreferenceEntry(value = 30) { stringResource(id = R.string.lawntable_edge_height_compact) },
            ListPreferenceEntry(value = 45) { stringResource(id = R.string.lawntable_edge_height_medium) },
            ListPreferenceEntry(value = 65) { stringResource(id = R.string.lawntable_edge_height_tall) },
        )
    }
    val positionEntries = remember {
        listOf(
            ListPreferenceEntry(value = EdgeVerticalPosition.TOP.prefValue) { stringResource(id = R.string.lawntable_edge_position_top) },
            ListPreferenceEntry(value = EdgeVerticalPosition.CENTER.prefValue) { stringResource(id = R.string.lawntable_edge_position_center) },
            ListPreferenceEntry(value = EdgeVerticalPosition.BOTTOM.prefValue) { stringResource(id = R.string.lawntable_edge_position_bottom) },
        )
    }

    val usesBrightness = leftAction == EdgeSliderAction.BRIGHTNESS.prefValue ||
        rightAction == EdgeSliderAction.BRIGHTNESS.prefValue

    PreferenceGroup(heading = stringResource(id = R.string.lawntable_edge_sliders_section_label)) {
        SwitchPreference(
            checked = enabled,
            onCheckedChange = {
                enabled = it
                LawnTablePreferences.setEdgeSlidersEnabled(context, it)
                if (it && usesBrightness && !Settings.System.canWrite(context)) {
                    openWriteSettings(context)
                } else if (it) {
                    LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                }
            },
            label = stringResource(id = R.string.lawntable_edge_sliders_enabled_label),
            description = stringResource(id = R.string.lawntable_edge_sliders_enabled_description),
        )
        if (enabled) {
            ListPreference(
                entries = actionEntries,
                value = leftAction,
                onValueChange = {
                    leftAction = it
                    LawnTablePreferences.setEdgeLeftAction(context, it)
                    if (it == EdgeSliderAction.BRIGHTNESS.prefValue && !Settings.System.canWrite(context)) {
                        openWriteSettings(context)
                    } else {
                        LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                    }
                },
                label = stringResource(id = R.string.lawntable_edge_left_action_label),
            )
            ListPreference(
                entries = actionEntries,
                value = rightAction,
                onValueChange = {
                    rightAction = it
                    LawnTablePreferences.setEdgeRightAction(context, it)
                    if (it == EdgeSliderAction.BRIGHTNESS.prefValue && !Settings.System.canWrite(context)) {
                        openWriteSettings(context)
                    } else {
                        LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                    }
                },
                label = stringResource(id = R.string.lawntable_edge_right_action_label),
            )
            ListPreference(
                entries = widthEntries,
                value = widthPercent,
                onValueChange = {
                    widthPercent = it
                    LawnTablePreferences.setEdgeSliderWidthPercent(context, it)
                    LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                },
                label = stringResource(id = R.string.lawntable_edge_width_label),
            )
            ListPreference(
                entries = heightEntries,
                value = heightPercent,
                onValueChange = {
                    heightPercent = it
                    LawnTablePreferences.setEdgeSliderHeightPercent(context, it)
                    LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                },
                label = stringResource(id = R.string.lawntable_edge_height_label),
            )
            ListPreference(
                entries = positionEntries,
                value = verticalPosition,
                onValueChange = {
                    verticalPosition = it
                    LawnTablePreferences.setEdgeVerticalPosition(context, it)
                    LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                },
                label = stringResource(id = R.string.lawntable_edge_position_label),
            )
            SwitchPreference(
                checked = haptics,
                onCheckedChange = {
                    haptics = it
                    LawnTablePreferences.setEdgeSliderHapticsEnabled(context, it)
                },
                label = stringResource(id = R.string.lawntable_edge_haptics_label),
            )
            if (usesBrightness && !canWriteSettings) {
                WarningPreference(
                    text = stringResource(id = R.string.lawntable_edge_brightness_warning),
                    modifier = Modifier.clickable { openWriteSettings(context) },
                )
            }
            if (!isAccessibilityBound) {
                WarningPreference(
                    text = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_accessibility_warning),
                )
            }
        }
    }
}

private fun openWriteSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_WRITE_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )
    runCatching { context.startActivity(intent) }
}

@Composable
private fun UniversalCopyPreferenceSection(
    context: Context,
    isAccessibilityBound: Boolean,
) {
    var enabled by remember(context) { mutableStateOf(LawnTablePreferences.isUniversalCopyEnabled(context)) }
    var tileEnabled by remember(context) {
        mutableStateOf(isTileEnabled(context, UniversalCopyTileService::class.java))
    }

    PreferenceGroup(heading = stringResource(id = R.string.lawntable_universal_copy_section_label)) {
        SwitchPreference(
            checked = enabled,
            onCheckedChange = {
                enabled = it
                LawnTablePreferences.setUniversalCopyEnabled(context, it)
            },
            label = stringResource(id = R.string.lawntable_universal_copy_enabled_label),
            description = stringResource(id = R.string.lawntable_universal_copy_enabled_description),
        )
        SwitchPreference(
            checked = tileEnabled,
            onCheckedChange = {
                tileEnabled = it
                setTileEnabled(
                    context = context,
                    serviceClass = UniversalCopyTileService::class.java,
                    enabled = it,
                    labelResId = R.string.lawntable_universal_copy_tile_label,
                    iconResId = android.R.drawable.ic_menu_edit,
                )
            },
            label = stringResource(id = R.string.lawntable_universal_copy_tile_enabled_label),
            description = stringResource(id = R.string.lawntable_universal_copy_tile_enabled_description),
        )
        if ((enabled || tileEnabled) && !isAccessibilityBound) {
            WarningPreference(
                text = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_accessibility_warning),
            )
        }
    }
}

@Composable
private fun QuickScreenshotPreferenceSection(
    context: Context,
    isAccessibilityBound: Boolean,
) {
    var tileEnabled by remember(context) {
        mutableStateOf(isTileEnabled(context, QuickScreenshotTileService::class.java))
    }
    var redactionStyle by remember(context) {
        mutableStateOf(LawnTablePreferences.getScreenshotRedactionStyle(context))
    }
    var clearCacheOnLock by remember(context) {
        mutableStateOf(LawnTablePreferences.isScreenshotClearCacheOnLock(context))
    }

    val styleEntries = remember {
        listOf(
            ListPreferenceEntry(value = RedactionStyle.SOLID_BLACK.prefValue) { stringResource(id = R.string.lawntable_quick_screenshot_style_solid) },
            ListPreferenceEntry(value = RedactionStyle.PIXELATE.prefValue) { stringResource(id = R.string.lawntable_quick_screenshot_style_pixelate) },
        )
    }

    PreferenceGroup(heading = stringResource(id = R.string.lawntable_quick_screenshot_section_label)) {
        SwitchPreference(
            checked = tileEnabled,
            onCheckedChange = {
                tileEnabled = it
                setTileEnabled(
                    context = context,
                    serviceClass = QuickScreenshotTileService::class.java,
                    enabled = it,
                    labelResId = R.string.lawntable_quick_screenshot_tile_label,
                    iconResId = android.R.drawable.ic_menu_camera,
                )
            },
            label = stringResource(id = R.string.lawntable_quick_screenshot_tile_enabled_label),
            description = stringResource(id = R.string.lawntable_quick_screenshot_tile_enabled_description),
        )
        ListPreference(
            entries = styleEntries,
            value = redactionStyle,
            onValueChange = {
                redactionStyle = it
                LawnTablePreferences.setScreenshotRedactionStyle(context, it)
            },
            label = stringResource(id = R.string.lawntable_quick_screenshot_default_style_label),
        )
        SwitchPreference(
            checked = clearCacheOnLock,
            onCheckedChange = {
                clearCacheOnLock = it
                LawnTablePreferences.setScreenshotClearCacheOnLock(context, it)
            },
            label = stringResource(id = R.string.lawntable_quick_screenshot_clear_cache_label),
        )
        if (tileEnabled && !isAccessibilityBound) {
            WarningPreference(
                text = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_accessibility_warning),
            )
        }
    }
}

private fun isTileEnabled(context: Context, serviceClass: Class<*>): Boolean {
    val componentName = ComponentName(context, serviceClass)
    return context.packageManager.getComponentEnabledSetting(componentName) ==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
}

private fun setTileEnabled(
    context: Context,
    serviceClass: Class<*>,
    enabled: Boolean,
    labelResId: Int,
    iconResId: Int,
) {
    val componentName = ComponentName(context, serviceClass)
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
    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        statusBarManager?.requestAddTileService(
            componentName,
            context.getString(labelResId),
            Icon.createWithResource(context, iconResId),
            ContextCompat.getMainExecutor(context),
        ) { }
    }
}
