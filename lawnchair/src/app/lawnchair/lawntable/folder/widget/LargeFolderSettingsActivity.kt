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

package app.lawnchair.lawntable.folder.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LargeFolderSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_CANCELED, resultIntent)

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                LargeFolderSettingsScreen(
                    appWidgetId = appWidgetId,
                    onBack = ::finish,
                    onSaved = {
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        fun createIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, LargeFolderSettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LargeFolderSettingsScreen(
    appWidgetId: Int,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { LargeFolderWidgetRepository.getInstance(context) }

    var config by remember { mutableStateOf(LargeFolderWidgetConfig()) }
    var slotLabels by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var refreshKey by remember { mutableStateOf(0) }

    val mediumSpacing = dimensionResource(R.dimen.large_folder_ui_spacing_medium)
    val smallSpacing = dimensionResource(R.dimen.large_folder_ui_spacing_small)

    LaunchedEffect(appWidgetId, refreshKey) {
        val loaded = repository.getConfig(appWidgetId)
        config = loaded
        slotLabels = withContext(Dispatchers.IO) {
            loaded.slots.mapValues { (_, slotApp) ->
                val resolved = LargeFolderAppCatalog.resolveActivityInfo(context, slotApp)
                resolved?.first?.label?.toString().orEmpty().ifBlank { slotApp.packageName }
            }
        }
    }

    val sortedSlotEntries = remember(config.slots) {
        config.slots.entries.sortedBy { it.key }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.large_folder_settings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.large_folder_back_cd),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                repository.saveConfig(appWidgetId, config)
                                LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                onSaved()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.large_folder_save_cd),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = mediumSpacing),
            verticalArrangement = Arrangement.spacedBy(smallSpacing),
        ) {
            item {
                OutlinedTextField(
                    value = config.title,
                    onValueChange = { config = config.copy(title = it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.large_folder_title_label)) },
                    placeholder = { Text(stringResource(R.string.large_folder_widget_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(smallSpacing)) {
                    Text(
                        text = stringResource(R.string.large_folder_background_style_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(smallSpacing),
                    ) {
                        FolderBackgroundStyle.entries.forEach { style ->
                            FilterChip(
                                selected = config.backgroundStyle == style,
                                onClick = { config = config.copy(backgroundStyle = style) },
                                label = { Text(stringResource(styleLabelRes(style))) },
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column {
                        ToggleRow(
                            title = stringResource(R.string.large_folder_show_title),
                            checked = config.showTitle,
                            onCheckedChange = { config = config.copy(showTitle = it) },
                        )
                        HorizontalDivider()
                        ToggleRow(
                            title = stringResource(R.string.large_folder_show_labels),
                            checked = config.showLabels,
                            onCheckedChange = { config = config.copy(showLabels = it) },
                        )
                        HorizontalDivider()
                        ToggleRow(
                            title = stringResource(R.string.large_folder_show_empty_plus),
                            checked = config.showEmptyPlus,
                            onCheckedChange = { config = config.copy(showEmptyPlus = it) },
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.large_folder_manage_slots_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (sortedSlotEntries.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    config = repository.clearAllSlots(appWidgetId)
                                    LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                    refreshKey++
                                }
                            },
                        ) {
                            Text(stringResource(R.string.large_folder_clear_all))
                        }
                    }
                }
            }

            if (sortedSlotEntries.isEmpty()) {
                item {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.large_folder_no_slots_assigned),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            IconButton(
                                onClick = {
                                    context.startActivity(
                                        LargeFolderAppPickerActivity.createIntent(context, appWidgetId, 0),
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.large_folder_add_app_cd),
                                )
                            }
                        },
                    )
                }
            } else {
                items(
                    items = sortedSlotEntries,
                    key = { it.key },
                ) { (slotIndex, slotApp) ->
                    val label = slotLabels[slotIndex] ?: slotApp.packageName
                    ListItem(
                        headlineContent = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.large_folder_slot_number, slotIndex + 1),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            Row {
                                if (slotIndex > 0) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                config = repository.swapSlots(appWidgetId, slotIndex, slotIndex - 1)
                                                LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                                refreshKey++
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = stringResource(R.string.large_folder_move_up_cd),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            config = repository.swapSlots(appWidgetId, slotIndex, slotIndex + 1)
                                            LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                            refreshKey++
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = stringResource(R.string.large_folder_move_down_cd),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            config = repository.clearSlot(appWidgetId, slotIndex)
                                            LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                            refreshKey++
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.large_folder_remove_app_cd),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        },
    )
}

private fun styleLabelRes(style: FolderBackgroundStyle): Int = when (style) {
    FolderBackgroundStyle.DYNAMIC -> R.string.large_folder_style_dynamic
    FolderBackgroundStyle.TRANSLUCENT -> R.string.large_folder_style_translucent
    FolderBackgroundStyle.AMOLED_DARK -> R.string.large_folder_style_amoled
    FolderBackgroundStyle.OUTLINED -> R.string.large_folder_style_outlined
    FolderBackgroundStyle.TRANSPARENT -> R.string.large_folder_style_transparent
}
