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

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import android.view.View
import android.widget.RemoteViews
import com.android.launcher3.R

object LargeFolderWidgetRenderer {
    fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: LargeFolderWidgetConfig,
        gridSize: LargeFolderGridSize,
    ): RemoteViews {
        val packageName = context.packageName
        val root = RemoteViews(packageName, R.layout.large_folder_widget)

        root.setInt(R.id.large_folder_root, "setBackgroundResource", backgroundDrawableFor(config.backgroundStyle))

        // Header / Title
        if (config.showTitle) {
            root.setViewVisibility(R.id.large_folder_header, View.VISIBLE)
            val titleText = config.title.ifBlank { context.getString(R.string.large_folder_widget_label) }
            root.setTextViewText(R.id.large_folder_title, titleText)
            val settingsIntent = createSettingsPendingIntent(context, appWidgetId)
            root.setOnClickPendingIntent(R.id.large_folder_header, settingsIntent)
            root.setOnClickPendingIntent(R.id.large_folder_settings_btn, settingsIntent)
        } else {
            root.setViewVisibility(R.id.large_folder_header, View.GONE)
        }

        // Grid rows
        root.removeAllViews(R.id.large_folder_grid)
        val iconSizePx = context.resources.getDimensionPixelSize(R.dimen.large_folder_icon_size)
        val primaryUser = Process.myUserHandle()

        var slotIndex = 0
        for (row in 0 until gridSize.rows) {
            val rowView = RemoteViews(packageName, R.layout.large_folder_widget_row)
            for (col in 0 until gridSize.columns) {
                val slotApp = config.slots[slotIndex]
                val resolved = slotApp?.let { LargeFolderAppCatalog.resolveActivityInfo(context, it) }
                val slotView = if (slotApp != null && resolved != null) {
                    val (info, user) = resolved
                    RemoteViews(packageName, R.layout.large_folder_widget_slot_app).apply {
                        val iconBitmap = LargeFolderAppCatalog.renderIconBitmap(context, info, iconSizePx)
                        if (iconBitmap != null) {
                            setImageViewBitmap(R.id.large_folder_slot_icon, iconBitmap)
                        }
                        val label = info.label?.toString().orEmpty().ifBlank { slotApp.packageName }
                        setContentDescription(R.id.large_folder_slot_app_root, label)
                        if (config.showLabels) {
                            setViewVisibility(R.id.large_folder_slot_label, View.VISIBLE)
                            setTextViewText(R.id.large_folder_slot_label, label)
                        } else {
                            setViewVisibility(R.id.large_folder_slot_label, View.GONE)
                        }
                        val launchPendingIntent = createLaunchPendingIntent(
                            context = context,
                            appWidgetId = appWidgetId,
                            slotIndex = slotIndex,
                            slotApp = slotApp,
                            isPrimaryUser = user == primaryUser,
                        )
                        setOnClickPendingIntent(R.id.large_folder_slot_app_root, launchPendingIntent)
                    }
                } else {
                    RemoteViews(packageName, R.layout.large_folder_widget_slot_empty).apply {
                        if (config.showEmptyPlus) {
                            setViewVisibility(R.id.large_folder_slot_add_icon, View.VISIBLE)
                            setInt(
                                R.id.large_folder_slot_empty_root,
                                "setBackgroundResource",
                                R.drawable.bg_large_folder_slot_empty,
                            )
                            val addDescription = context.getString(R.string.large_folder_add_app_cd)
                            setContentDescription(R.id.large_folder_slot_empty_root, addDescription)
                            setOnClickPendingIntent(
                                R.id.large_folder_slot_empty_root,
                                createPickerPendingIntent(context, appWidgetId, slotIndex),
                            )
                        } else {
                            setViewVisibility(R.id.large_folder_slot_add_icon, View.INVISIBLE)
                            setInt(R.id.large_folder_slot_empty_root, "setBackgroundResource", 0)
                        }
                    }
                }
                rowView.addView(R.id.large_folder_row_container, slotView)
                slotIndex++
            }
            root.addView(R.id.large_folder_grid, rowView)
        }

        return root
    }

    private fun backgroundDrawableFor(style: FolderBackgroundStyle): Int = when (style) {
        FolderBackgroundStyle.DYNAMIC -> R.drawable.bg_large_folder_dynamic
        FolderBackgroundStyle.TRANSLUCENT -> R.drawable.bg_large_folder_translucent
        FolderBackgroundStyle.AMOLED_DARK -> R.drawable.bg_large_folder_amoled
        FolderBackgroundStyle.OUTLINED -> R.drawable.bg_large_folder_outlined
        FolderBackgroundStyle.TRANSPARENT -> android.R.color.transparent
    }

    private fun createPickerPendingIntent(
        context: Context,
        appWidgetId: Int,
        slotIndex: Int,
    ): PendingIntent {
        val intent = LargeFolderAppPickerActivity.createIntent(context, appWidgetId, slotIndex)
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, slotIndex, TYPE_PICKER),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createSettingsPendingIntent(
        context: Context,
        appWidgetId: Int,
    ): PendingIntent {
        val intent = LargeFolderSettingsActivity.createIntent(context, appWidgetId)
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, 0, TYPE_SETTINGS),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createLaunchPendingIntent(
        context: Context,
        appWidgetId: Int,
        slotIndex: Int,
        slotApp: FolderSlotApp,
        isPrimaryUser: Boolean,
    ): PendingIntent {
        val intent = if (isPrimaryUser) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(slotApp.packageName, slotApp.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        } else {
            LargeFolderLaunchActivity.createIntent(context, slotApp)
        }
        return PendingIntent.getActivity(
            context,
            requestCode(appWidgetId, slotIndex, TYPE_LAUNCH),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCode(appWidgetId: Int, slotIndex: Int, type: Int): Int {
        var result = appWidgetId
        result = 31 * result + slotIndex
        result = 31 * result + type
        return result
    }

    private const val TYPE_PICKER = 1
    private const val TYPE_LAUNCH = 2
    private const val TYPE_SETTINGS = 3
}
