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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import com.android.launcher3.R

object ClipboardCleaner {
    /**
     * Clears the system primary clipboard using standard Android APIs.
     * On Android 10+, the caller must have window focus for clearing to succeed reliably.
     */
    fun clear(context: Context): Boolean {
        val clipboardManager = context.getSystemService(ClipboardManager::class.java) ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboardManager.clearPrimaryClip()
                if (clipboardManager.hasPrimaryClip()) {
                    clipboardManager.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            } else {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("", ""))
            }
            true
        }.getOrDefault(false)
    }

    fun clearAndNotify(context: Context): Boolean {
        val cleared = clear(context)
        if (cleared) {
            Toast.makeText(
                context.applicationContext,
                R.string.clipboard_cleaned,
                Toast.LENGTH_SHORT,
            ).show()
        }
        return cleared
    }
}
