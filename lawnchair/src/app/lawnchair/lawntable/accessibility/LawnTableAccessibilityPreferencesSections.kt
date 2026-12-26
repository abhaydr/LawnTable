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

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lawnchair.lawnchairApp
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.LawnTableEdgeSliders
import com.android.launcher3.R

/**
 * Compact entry row shown on the LawnTable Extras page that opens the dedicated
 * [LawnTableEdgeSlidersPreferences] screen.
 */
@Composable
fun LawnTableAccessibilityPreferencesSections() {
    val navController = LocalNavController.current
    PreferenceGroup(heading = stringResource(id = R.string.lawntable_edge_sliders_section_label)) {
        ClickablePreference(
            label = stringResource(id = R.string.lawntable_edge_sliders_section_label),
            subtitle = stringResource(id = R.string.lawntable_edge_sliders_enabled_description),
            onClick = { navController.navigate(LawnTableEdgeSliders) },
        )
    }
}

/**
 * Dedicated settings page for LawnTable's Edge Sliders feature.
 */
@Composable
fun LawnTableEdgeSlidersPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isAccessibilityBound by remember(context) {
        mutableStateOf(context.lawnchairApp.isAccessibilityServiceBound())
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isAccessibilityBound = context.lawnchairApp.isAccessibilityServiceBound()
    }

    PreferenceLayout(
        label = stringResource(id = R.string.lawntable_edge_sliders_section_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        EdgeSlidersPreferenceSection(
            context = context,
            isAccessibilityBound = isAccessibilityBound,
        )
    }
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

    PreferenceGroup {
        SwitchPreference(
            checked = enabled,
            onCheckedChange = {
                enabled = it
                LawnTablePreferences.setEdgeSlidersEnabled(context, it)
                if (it) {
                    if (!context.lawnchairApp.isAccessibilityServiceBound()) {
                        openAccessibilitySettings(context)
                    } else if (usesBrightness && !Settings.System.canWrite(context)) {
                        openWriteSettings(context)
                    } else {
                        LawnTableAccessibilityDispatcher.flashEdgeSliderPreviewIfConnected()
                    }
                }
            },
            label = stringResource(id = R.string.lawntable_edge_sliders_enabled_label),
            description = stringResource(id = R.string.lawntable_edge_sliders_enabled_description),
        )
    }

    if (enabled) {
        PreferenceGroup {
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
            if (!isAccessibilityBound) {
                WarningPreference(
                    text = stringResource(id = R.string.lawntable_clipboard_clear_on_lock_accessibility_warning),
                    modifier = Modifier.clickable { openAccessibilitySettings(context) },
                )
            }
            if (usesBrightness && !canWriteSettings) {
                WarningPreference(
                    text = stringResource(id = R.string.lawntable_edge_brightness_warning),
                    modifier = Modifier.clickable { openWriteSettings(context) },
                )
            }
        }
    }
}

private fun openAccessibilitySettings(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
}

private fun openWriteSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_WRITE_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )
    runCatching { context.startActivity(intent) }
}
