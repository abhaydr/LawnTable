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

package app.lawnchair.lawntable.clipboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.lawntable.accessibility.AccessibilityFeatureModule

/**
 * Silently clears the primary clipboard when the device locks / screen turns off.
 *
 * Never displays a toast notification and only registers its broadcast receiver while
 * the user has explicitly enabled "Clear clipboard when locked" in LawnTable Extras.
 */
class ClearClipboardOnLockReceiver(
    private val context: Context,
    private val silentClearAction: () -> Unit,
) : AccessibilityFeatureModule {

    private var isRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            if (!isEnabled()) return
            silentClearAction()
        }
    }

    override fun isEnabled(): Boolean = LawnTablePreferences.isClearClipboardOnLock(context)

    override fun onPreferencesChanged() {
        if (isEnabled()) {
            register()
        } else {
            unregister()
        }
    }

    override fun onDestroy() {
        unregister()
    }

    private fun register() {
        if (isRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            isRegistered = true
        }
    }

    private fun unregister() {
        if (!isRegistered) return
        runCatching {
            context.unregisterReceiver(receiver)
        }
        isRegistered = false
    }

    companion object {
        @Volatile
        private var notificationListenerHost: ClearClipboardOnLockReceiver? = null

        @JvmStatic
        fun onNotificationListenerConnected(context: Context) {
            val host = notificationListenerHost
                ?: ClearClipboardOnLockReceiver(
                    context = context.applicationContext,
                    silentClearAction = { ClipboardCleaner.clear(context.applicationContext) },
                ).also { notificationListenerHost = it }
            host.onPreferencesChanged()
        }

        @JvmStatic
        fun onNotificationListenerDisconnected() {
            notificationListenerHost?.onDestroy()
            notificationListenerHost = null
        }

        @JvmStatic
        fun isNotificationListenerConnected(): Boolean = notificationListenerHost != null

        @JvmStatic
        fun notifyPreferencesChangedIfConnected() {
            notificationListenerHost?.onPreferencesChanged()
        }
    }
}
