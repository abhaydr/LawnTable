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

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import kotlinx.coroutines.launch

class LargeFolderAppPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val slotIndex = intent.getIntExtra(EXTRA_SLOT_INDEX, -1)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || slotIndex < 0) {
            finish()
            return
        }

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                LargeFolderAppPickerScreen(
                    appWidgetId = appWidgetId,
                    slotIndex = slotIndex,
                    onBack = ::finish,
                    onCompleted = ::finish,
                )
            }
        }
    }

    companion object {
        private const val EXTRA_SLOT_INDEX = "extra_slot_index"

        fun createIntent(
            context: Context,
            appWidgetId: Int,
            slotIndex: Int,
        ): Intent = Intent(context, LargeFolderAppPickerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_SLOT_INDEX, slotIndex)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LargeFolderAppPickerScreen(
    appWidgetId: Int,
    slotIndex: Int,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { LargeFolderWidgetRepository.getInstance(context) }

    var isLoading by remember { mutableStateOf(true) }
    var allApps by remember { mutableStateOf<List<LargeFolderAppEntry>>(emptyList()) }
    var hasExistingSlot by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val horizontalPadding = dimensionResource(R.dimen.large_folder_ui_spacing_medium)
    val iconSize = dimensionResource(R.dimen.large_folder_picker_icon_size)

    LaunchedEffect(appWidgetId, slotIndex) {
        val config = repository.getConfig(appWidgetId)
        hasExistingSlot = config.slots.containsKey(slotIndex)
        val iconPx = context.resources.getDimensionPixelSize(R.dimen.large_folder_picker_icon_size)
        allApps = LargeFolderAppCatalog.loadApps(context, iconPx)
        isLoading = false
    }

    val filteredApps = remember(allApps, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            allApps
        } else {
            allApps.filter { entry ->
                entry.label.contains(trimmed, ignoreCase = true) ||
                    entry.slotApp.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.large_folder_pick_app_title),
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
                    if (hasExistingSlot) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.clearSlot(appWidgetId, slotIndex)
                                    LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                    onCompleted()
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
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                placeholder = {
                    Text(text = stringResource(R.string.large_folder_search_apps_hint))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.large_folder_clear_search_cd),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                filteredApps.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.large_folder_no_apps_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Top,
                    ) {
                        items(
                            items = filteredApps,
                            key = { "${it.slotApp.userSerial}:${it.slotApp.packageName}/${it.slotApp.activityName}" },
                        ) { entry ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                },
                                supportingContent = if (entry.isWorkProfile) {
                                    {
                                        Text(
                                            text = stringResource(R.string.large_folder_work_profile_label),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    null
                                },
                                leadingContent = {
                                    val bitmap = entry.icon
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(iconSize)
                                                .clip(MaterialTheme.shapes.medium),
                                        )
                                    }
                                },
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        repository.setSlot(appWidgetId, slotIndex, entry.slotApp)
                                        LargeFolderWidgetProvider.updateWidget(context, appWidgetId)
                                        onCompleted()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
