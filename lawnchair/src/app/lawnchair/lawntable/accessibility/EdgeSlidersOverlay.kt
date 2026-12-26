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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.android.launcher3.R
import kotlin.math.roundToInt

/**
 * Declarative Material 3 Expressive vertical pill indicator shown during an active edge-slider drag.
 * Uses only theme tokens (colors, typography, shapes, and standard component padding/elevation).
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
    val slideOffset: (Int) -> Int = when (state.side) {
        EdgeSide.LEFT -> { fullWidth -> -fullWidth }
        EdgeSide.RIGHT -> { fullWidth -> fullWidth }
    }
    val icon = when (state.action) {
        EdgeSliderAction.VOLUME -> Icons.Rounded.VolumeUp
        else -> Icons.Rounded.BrightnessMedium
    }
    val contentDescription = when (state.action) {
        EdgeSliderAction.VOLUME -> stringResource(id = R.string.lawntable_edge_action_volume)
        EdgeSliderAction.BRIGHTNESS -> stringResource(id = R.string.lawntable_edge_action_brightness)
        EdgeSliderAction.NONE -> null
    }
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        label = "edge_slider_progress",
    )
    val percentage = (animatedProgress * 100f).roundToInt()

    Box(
        contentAlignment = alignment,
        modifier = modifier
            .fillMaxSize()
            .padding(ButtonDefaults.ContentPadding),
    ) {
        AnimatedVisibility(
            visible = state.visible,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = slideOffset),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = slideOffset),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = ListItemDefaults.Elevation,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(ButtonDefaults.IconSpacing),
                    modifier = Modifier.padding(ButtonDefaults.TextButtonContentPadding),
                ) {
                    Text(
                        text = "$percentage%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Vertical capsule track filling bottom-to-top to match vertical swipe direction.
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxHeight(fraction = TRACK_HEIGHT_FRACTION)
                            .fillMaxWidth(fraction = TRACK_WIDTH_FRACTION)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction = animatedProgress)
                                .clip(MaterialTheme.shapes.extraLarge)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * Brief live preview overlay flashed when the user adjusts edge width, height, or vertical position.
 */
@Composable
fun EdgeSliderPreviewOverlay(
    state: EdgeSliderPreviewState,
    modifier: Modifier = Modifier,
) {
    val leftAlignment: Alignment = when (state.position) {
        EdgeVerticalPosition.TOP -> Alignment.TopStart
        EdgeVerticalPosition.CENTER -> Alignment.CenterStart
        EdgeVerticalPosition.BOTTOM -> Alignment.BottomStart
    }
    val rightAlignment: Alignment = when (state.position) {
        EdgeVerticalPosition.TOP -> Alignment.TopEnd
        EdgeVerticalPosition.CENTER -> Alignment.CenterEnd
        EdgeVerticalPosition.BOTTOM -> Alignment.BottomEnd
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.showLeft) {
            EdgePreviewStrip(
                visible = state.visible,
                widthFraction = state.widthPercent / 100f,
                heightFraction = state.heightPercent / 100f,
                side = EdgeSide.LEFT,
                modifier = Modifier.align(leftAlignment),
            )
        }
        if (state.showRight) {
            EdgePreviewStrip(
                visible = state.visible,
                widthFraction = state.widthPercent / 100f,
                heightFraction = state.heightPercent / 100f,
                side = EdgeSide.RIGHT,
                modifier = Modifier.align(rightAlignment),
            )
        }
    }
}

@Composable
private fun EdgePreviewStrip(
    visible: Boolean,
    widthFraction: Float,
    heightFraction: Float,
    side: EdgeSide,
    modifier: Modifier = Modifier,
) {
    val slideOffset: (Int) -> Int = when (side) {
        EdgeSide.LEFT -> { fullWidth -> -fullWidth }
        EdgeSide.RIGHT -> { fullWidth -> fullWidth }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(initialOffsetX = slideOffset),
        exit = fadeOut() + slideOutHorizontally(targetOffsetX = slideOffset),
        modifier = modifier,
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primary.copy(alpha = PREVIEW_FILL_ALPHA),
            border = BorderStroke(
                width = ListItemDefaults.Elevation,
                color = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth(fraction = widthFraction.coerceIn(0.02f, 0.25f))
                .fillMaxHeight(fraction = heightFraction.coerceIn(0.15f, 0.9f)),
        ) {}
    }
}

private const val TRACK_HEIGHT_FRACTION = 0.22f
private const val TRACK_WIDTH_FRACTION = 0.06f
private const val PREVIEW_FILL_ALPHA = 0.22f
