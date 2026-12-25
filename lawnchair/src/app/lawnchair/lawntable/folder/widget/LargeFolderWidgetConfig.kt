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
import android.os.Bundle
import kotlinx.serialization.Serializable

@Serializable
enum class FolderBackgroundStyle {
    DYNAMIC,
    TRANSLUCENT,
    AMOLED_DARK,
    OUTLINED,
    TRANSPARENT,
}

@Serializable
data class FolderSlotApp(
    val packageName: String,
    val activityName: String,
    val userSerial: Long = 0L,
)

@Serializable
data class LargeFolderWidgetConfig(
    val title: String = "",
    val showTitle: Boolean = false,
    val showLabels: Boolean = false,
    val showEmptyPlus: Boolean = true,
    val backgroundStyle: FolderBackgroundStyle = FolderBackgroundStyle.DYNAMIC,
    val slots: Map<Int, FolderSlotApp> = emptyMap(),
)

data class LargeFolderGridSize(
    val columns: Int,
    val rows: Int,
) {
    val slotCount: Int get() = columns * rows
}

object LargeFolderGridCalculator {
    const val DEFAULT_COLUMNS = 3
    const val DEFAULT_ROWS = 3
    private const val MIN_SPAN = 1
    private const val MAX_SPAN = 6
    private const val HEADER_HEIGHT_DP = 32
    private const val TARGET_CELL_SIZE_DP = 66

    /**
     * Converts widget bounds (in dp) into a column × row grid size.
     * Defaults to 3×3 when bounds are missing or zero.
     */
    fun calculate(
        widthDp: Int,
        heightDp: Int,
        showTitle: Boolean = false,
    ): LargeFolderGridSize {
        if (widthDp <= 0 || heightDp <= 0) {
            return LargeFolderGridSize(DEFAULT_COLUMNS, DEFAULT_ROWS)
        }
        val effectiveHeight = if (showTitle) {
            (heightDp - HEADER_HEIGHT_DP).coerceAtLeast(TARGET_CELL_SIZE_DP)
        } else {
            heightDp
        }
        // Standard Android formula: cellCount = (sizeDp + 30) / 70, refined for compact folder icons.
        val columns = ((widthDp + 24) / TARGET_CELL_SIZE_DP).coerceIn(MIN_SPAN, MAX_SPAN)
        val rows = ((effectiveHeight + 24) / TARGET_CELL_SIZE_DP).coerceIn(MIN_SPAN, MAX_SPAN)
        return LargeFolderGridSize(columns = columns, rows = rows)
    }

    fun fromWidgetOptions(
        options: Bundle?,
        showTitle: Boolean = false,
    ): LargeFolderGridSize {
        if (options == null) {
            return LargeFolderGridSize(DEFAULT_COLUMNS, DEFAULT_ROWS)
        }
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val fallbackHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return calculate(
            widthDp = widthDp,
            heightDp = if (heightDp > 0) heightDp else fallbackHeight,
            showTitle = showTitle,
        )
    }
}
