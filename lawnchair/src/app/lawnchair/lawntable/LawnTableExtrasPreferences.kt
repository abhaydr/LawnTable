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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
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

    LawnTableExtrasPreferencesContent(
        hidePrivateSpaceWhenLocked = hidePrivateSpaceWhenLocked,
        onHidePrivateSpaceWhenLockedChange = { hidden ->
            hidePrivateSpaceWhenLocked = hidden
            LawnTablePreferences.setHidePrivateSpaceWhenLocked(context, hidden)
        },
        modifier = modifier,
    )
}

@Composable
private fun LawnTableExtrasPreferencesContent(
    hidePrivateSpaceWhenLocked: Boolean,
    onHidePrivateSpaceWhenLockedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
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
    }
}
