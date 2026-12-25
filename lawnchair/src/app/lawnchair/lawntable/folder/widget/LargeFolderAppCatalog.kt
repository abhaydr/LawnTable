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

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LargeFolderAppEntry(
    val label: String,
    val slotApp: FolderSlotApp,
    val isWorkProfile: Boolean,
    val icon: Bitmap?,
)

object LargeFolderAppCatalog {
    /**
     * Loads launchable apps across unlocked user profiles off the main thread.
     * Profiles in quiet mode (locked Work/Private Space) are skipped so private
     * app names and icons are never surfaced while locked.
     */
    suspend fun loadApps(
        context: Context,
        iconSizePx: Int,
    ): List<LargeFolderAppEntry> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
        val userManager = context.getSystemService(UserManager::class.java) ?: return@withContext emptyList()
        val primaryUser = Process.myUserHandle()
        val densityDpi = context.resources.displayMetrics.densityDpi

        val entries = mutableListOf<LargeFolderAppEntry>()
        for (user in userManager.userProfiles) {
            if (userManager.isQuietModeEnabled(user)) continue
            val isSecondary = user != primaryUser
            val userSerial = userManager.getSerialNumberForUser(user)
            val activities = runCatching { launcherApps.getActivityList(null, user) }.getOrNull().orEmpty()
            for (info in activities) {
                val component = info.componentName
                entries += LargeFolderAppEntry(
                    label = info.label?.toString().orEmpty().ifBlank { component.packageName },
                    slotApp = FolderSlotApp(
                        packageName = component.packageName,
                        activityName = component.className,
                        userSerial = userSerial,
                    ),
                    isWorkProfile = isSecondary,
                    icon = runCatching {
                        drawableToBitmap(info.getBadgedIcon(densityDpi), iconSizePx)
                    }.getOrNull(),
                )
            }
        }
        entries.sortedWith(
            compareBy<LargeFolderAppEntry> { it.label.lowercase() }
                .thenBy { it.isWorkProfile },
        )
    }

    fun resolveActivityInfo(
        context: Context,
        slotApp: FolderSlotApp,
    ): Pair<LauncherActivityInfo, UserHandle>? {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return null
        val userManager = context.getSystemService(UserManager::class.java) ?: return null
        val user = userManager.getUserForSerialNumber(slotApp.userSerial) ?: return null
        if (userManager.isQuietModeEnabled(user)) return null
        val component = ComponentName(slotApp.packageName, slotApp.activityName)
        val info = runCatching {
            launcherApps.getActivityList(slotApp.packageName, user)
                .firstOrNull { it.componentName == component }
        }.getOrNull() ?: return null
        return info to user
    }

    fun renderIconBitmap(
        context: Context,
        info: LauncherActivityInfo,
        iconSizePx: Int,
    ): Bitmap? = runCatching {
        drawableToBitmap(info.getBadgedIcon(context.resources.displayMetrics.densityDpi), iconSizePx)
    }.getOrNull()

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val safeSize = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, safeSize, safeSize)
        drawable.draw(canvas)
        return bitmap
    }
}
