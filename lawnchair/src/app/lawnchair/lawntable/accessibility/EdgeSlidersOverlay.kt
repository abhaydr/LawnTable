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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.launcher3.R
import kotlin.math.roundToInt

/**
 * Declarative Material 3 Expressive indicator pill shown during an active edge-slider drag.
 * Uses only theme tokens (colors, typography, shapes, and standard component sizing).
 */
@Composable
fun EdgeSlidersOverlay(
    state: EdgeSliderHudState,
    modifier: Modifier = Modifier,
) {
    val alignment = when (state.side) {
        EdgeSide.LEFT -> Alignment.CenterStart
        EdgeSide.RIGHT -> Alignment.CenterEnd
    }
    val icon = when {
        state.action == EdgeSliderAction.VOLUME -> Icons.Rounded.VolumeUp
        state.isSoftwareDim -> Icons.Rounded.BrightnessLow
        else -> Icons.Rounded.BrightnessMedium
    }
    val contentDescription = when (state.action) {
        EdgeSliderAction.VOLUME -> stringResource(id = R.string.lawntable_edge_action_volume)
        EdgeSliderAction.BRIGHTNESS -> stringResource(id = R.string.lawntable_edge_action_brightness)
        EdgeSliderAction.NONE -> null
    }
    val percentage = (state.progress * 100f).roundToInt()

    Box(
        contentAlignment = alignment,
        modifier = modifier.fillMaxSize(),
    ) {
        AnimatedVisibility(
            visible = state.visible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = androidx.compose.material3.ListItemDefaults.Elevation,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(androidx.compose.material3.ButtonDefaults.ContentPadding),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { state.progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Text(
                        text = "$percentage%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
