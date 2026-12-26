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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import com.android.launcher3.R

/**
 * Material 3 Expressive overlay for Universal Text Copy.
 *
 * Uses only Material 3 theme tokens (colors, typography, shapes, and standard component
 * padding/elevation). Supports Spatial Tap mode and List mode.
 */
@Composable
fun UniversalCopyOverlay(
    state: UniversalCopyUiState,
    onToggleBlock: (Int) -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectAll: () -> Unit,
    onCopySelected: () -> Unit,
    onCleanAndCopyUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (state.listMode) {
                UniversalCopyListSheet(
                    state = state,
                    onToggleBlock = onToggleBlock,
                    onCleanAndCopyUrl = onCleanAndCopyUrl,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(ButtonDefaults.ContentPadding),
                )
            } else {
                UniversalCopySpatialCanvas(
                    state = state,
                    onToggleBlock = onToggleBlock,
                )
            }

            UniversalCopyActionBar(
                selectedCount = state.selectedIds.size,
                listMode = state.listMode,
                onToggleViewMode = onToggleViewMode,
                onSelectAll = onSelectAll,
                onCopySelected = onCopySelected,
                onDismiss = onDismiss,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(ButtonDefaults.ContentPadding),
            )
        }
    }
}

@Composable
private fun UniversalCopySpatialCanvas(
    state: UniversalCopyUiState,
    onToggleBlock: (Int) -> Unit,
) {
    val density = LocalDensity.current
    Box(modifier = Modifier.fillMaxSize()) {
        state.blocks.forEach { block ->
            val selected = block.id in state.selectedIds
            val widthDp = with(density) { block.bounds.width().toDp() }
            val heightDp = with(density) { block.bounds.height().toDp() }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.25f)
                },
                border = BorderStroke(
                    width = ListItemDefaults.Elevation,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier
                    .offset { IntOffset(block.bounds.left, block.bounds.top) }
                    .size(width = widthDp, height = heightDp)
                    .clickable { onToggleBlock(block.id) },
            ) {}
        }
    }
}

@Composable
private fun UniversalCopyListSheet(
    state: UniversalCopyUiState,
    onToggleBlock: (Int) -> Unit,
    onCleanAndCopyUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = ListItemDefaults.Elevation,
        modifier = modifier,
    ) {
        SelectionContainer {
            LazyColumn(
                contentPadding = ButtonDefaults.ContentPadding,
            ) {
                items(items = state.blocks, key = { it.id }) { block ->
                    val selected = block.id in state.selectedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleBlock(block.id) },
                    ) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { onToggleBlock(block.id) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (block.isUrl) {
                                AssistChip(
                                    onClick = { onCleanAndCopyUrl(block.text) },
                                    label = {
                                        Text(
                                            text = stringResource(id = R.string.lawntable_universal_copy_clean_url),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.LinkOff,
                                            contentDescription = null,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversalCopyActionBar(
    selectedCount: Int,
    listMode: Boolean,
    onToggleViewMode: () -> Unit,
    onSelectAll: () -> Unit,
    onCopySelected: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = ListItemDefaults.Elevation,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(ButtonDefaults.TextButtonContentPadding),
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = android.R.string.cancel),
                )
            }
            IconButton(onClick = onToggleViewMode) {
                Icon(
                    imageVector = if (listMode) {
                        Icons.Rounded.ViewQuilt
                    } else {
                        Icons.AutoMirrored.Rounded.List
                    },
                    contentDescription = stringResource(id = R.string.lawntable_universal_copy_toggle_view),
                )
            }
            IconButton(onClick = onSelectAll) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = stringResource(id = android.R.string.selectAll),
                )
            }
            TextButton(
                onClick = onCopySelected,
                enabled = selectedCount > 0,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                )
                Text(
                    text = stringResource(id = R.string.lawntable_universal_copy_copy_count, selectedCount),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
