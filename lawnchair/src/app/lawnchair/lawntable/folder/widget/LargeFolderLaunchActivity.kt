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
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserManager

/**
 * Transparent activity used to launch slot apps belonging to secondary profiles
 * (Work / Private Space) via [LauncherApps.startMainActivity] without using a
 * broadcast trampoline.
 */
class LargeFolderLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        val activityName = intent.getStringExtra(EXTRA_ACTIVITY_NAME)
        val userSerial = intent.getLongExtra(EXTRA_USER_SERIAL, 0L)

        if (!packageName.isNullOrBlank() && !activityName.isNullOrBlank()) {
            val userManager = getSystemService(UserManager::class.java)
            val launcherApps = getSystemService(LauncherApps::class.java)
            val user = userManager?.getUserForSerialNumber(userSerial)
            if (user != null && userManager.isQuietModeEnabled(user).not()) {
                val component = ComponentName(packageName, activityName)
                runCatching {
                    launcherApps?.startMainActivity(component, user, null, null)
                }
            }
        }
        finish()
    }

    companion object {
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_ACTIVITY_NAME = "extra_activity_name"
        private const val EXTRA_USER_SERIAL = "extra_user_serial"

        fun createIntent(context: Context, slotApp: FolderSlotApp): Intent =
            Intent(context, LargeFolderLaunchActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_PACKAGE_NAME, slotApp.packageName)
                putExtra(EXTRA_ACTIVITY_NAME, slotApp.activityName)
                putExtra(EXTRA_USER_SERIAL, slotApp.userSerial)
            }
    }
}
