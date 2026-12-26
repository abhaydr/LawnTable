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

package app.lawnchair.lawntable

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.lawnchair.lawntable.accessibility.LawnTableAccessibilityDispatcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.util.SettingsCache
import com.android.launcher3.util.SettingsCache.PRIVATE_SPACE_HIDE_WHEN_LOCKED_URI

/**
 * Isolated preferences store for LawnTable-specific settings so upstream
 * Lawnchair preference managers stay untouched during upstream syncs.
 */
object LawnTablePreferences {
    private const val PREFS_NAME = "lawntable_extras_prefs"
    private const val KEY_HIDE_PRIVATE_SPACE_WHEN_LOCKED = "hide_private_space_when_locked"
    private const val KEY_CLEAR_CLIPBOARD_ON_LOCK = "clear_clipboard_on_lock"
    private const val KEY_CLIPBOARD_AUTO_EXPIRE_ENABLED = "clipboard_auto_expire_enabled"
    private const val KEY_CLIPBOARD_AUTO_EXPIRE_SECONDS = "clipboard_auto_expire_seconds"
    private const val KEY_CLIPBOARD_AUTO_EXPIRE_NOTIFY = "clipboard_auto_expire_notify"
    private const val KEY_URL_CLEANER_ENABLED = "url_cleaner_enabled"
    private const val KEY_URL_CLEANER_CUSTOM_PARAMS = "url_cleaner_custom_params"
    private const val KEY_URL_CLEANER_NOTIFY = "url_cleaner_notify"

    private const val DEFAULT_CLIPBOARD_AUTO_EXPIRE_SECONDS = 60

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @JvmStatic
    fun isHidePrivateSpaceWhenLocked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDE_PRIVATE_SPACE_WHEN_LOCKED, false)

    @JvmStatic
    fun setHidePrivateSpaceWhenLocked(context: Context, hidden: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_HIDE_PRIVATE_SPACE_WHEN_LOCKED, hidden)
        }
        LauncherAppState.getInstance(context.applicationContext).model.forceReload()
    }

    @JvmStatic
    fun isClearClipboardOnLock(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLEAR_CLIPBOARD_ON_LOCK, false)

    @JvmStatic
    fun setClearClipboardOnLock(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_CLEAR_CLIPBOARD_ON_LOCK, enabled)
        }
        LawnTableAccessibilityDispatcher.notifyPreferencesChangedIfConnected()
    }

    @JvmStatic
    fun isClipboardAutoExpireEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLIPBOARD_AUTO_EXPIRE_ENABLED, false)

    @JvmStatic
    fun setClipboardAutoExpireEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_CLIPBOARD_AUTO_EXPIRE_ENABLED, enabled)
        }
        LawnTableAccessibilityDispatcher.notifyPreferencesChangedIfConnected()
    }

    @JvmStatic
    fun getClipboardAutoExpireSeconds(context: Context): Int =
        prefs(context).getInt(KEY_CLIPBOARD_AUTO_EXPIRE_SECONDS, DEFAULT_CLIPBOARD_AUTO_EXPIRE_SECONDS)

    @JvmStatic
    fun setClipboardAutoExpireSeconds(context: Context, seconds: Int) {
        prefs(context).edit {
            putInt(KEY_CLIPBOARD_AUTO_EXPIRE_SECONDS, seconds)
        }
        LawnTableAccessibilityDispatcher.notifyPreferencesChangedIfConnected()
    }

    @JvmStatic
    fun isClipboardAutoExpireNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLIPBOARD_AUTO_EXPIRE_NOTIFY, false)

    @JvmStatic
    fun setClipboardAutoExpireNotifyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_CLIPBOARD_AUTO_EXPIRE_NOTIFY, enabled)
        }
    }

    @JvmStatic
    fun isUrlCleanerEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_URL_CLEANER_ENABLED, false)

    @JvmStatic
    fun setUrlCleanerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_URL_CLEANER_ENABLED, enabled)
        }
        LawnTableAccessibilityDispatcher.notifyPreferencesChangedIfConnected()
    }

    @JvmStatic
    fun getUrlCleanerCustomParams(context: Context): String =
        prefs(context).getString(KEY_URL_CLEANER_CUSTOM_PARAMS, "") ?: ""

    @JvmStatic
    fun setUrlCleanerCustomParams(context: Context, params: String) {
        prefs(context).edit {
            putString(KEY_URL_CLEANER_CUSTOM_PARAMS, params)
        }
    }

    @JvmStatic
    fun isUrlCleanerNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_URL_CLEANER_NOTIFY, true)

    @JvmStatic
    fun setUrlCleanerNotifyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_URL_CLEANER_NOTIFY, enabled)
        }
    }

    /**
     * Returns whether Private Space should be hidden while locked.
     *
     * Respects LawnTable's explicit toggle first (since non-system launchers receive a
     * SecurityException reading Android's hidden `hide_privatespace_entry_point` key),
     * and falls back to the system setting when it is readable.
     */
    @JvmStatic
    fun isPrivateSpaceHiddenWhenLocked(context: Context): Boolean {
        if (isHidePrivateSpaceWhenLocked(context)) {
            return true
        }
        return runCatching {
            SettingsCache.INSTANCE.get(context).getValue(PRIVATE_SPACE_HIDE_WHEN_LOCKED_URI, 0)
        }.getOrDefault(false)
    }
}
