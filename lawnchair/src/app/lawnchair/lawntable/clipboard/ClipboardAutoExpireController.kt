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
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.lawntable.accessibility.AccessibilityFeatureModule
import com.android.launcher3.R

/**
 * Coordinates two opt-in, strictly offline clipboard utilities while the accessibility
 * service is active:
 * 1. **URL Tracking Parameter Cleaner**: strips `utm_*`, `fbclid`, `gclid`, and custom params on copy.
 * 2. **Clipboard Auto-Expire**: silently clears the clipboard X seconds after a copy action.
 *
 * Never logs clipboard text and stores only a generation counter in memory.
 */
class ClipboardAutoExpireController(
    private val context: Context,
    private val silentClearAction: () -> Unit,
) : AccessibilityFeatureModule {

    private val handler = Handler(Looper.getMainLooper())
    private val clipboardManager: ClipboardManager?
        get() = context.getSystemService(ClipboardManager::class.java)

    private var isListenerRegistered = false
    private var isSelfUpdating = false
    private var clipVersion = 0L
    private var pendingExpireRunnable: Runnable? = null

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (isSelfUpdating) return@OnPrimaryClipChangedListener
        handlePrimaryClipChanged()
    }

    override fun isEnabled(): Boolean =
        LawnTablePreferences.isClipboardAutoExpireEnabled(context)

    override fun onPreferencesChanged() {
        if (isEnabled()) {
            registerListener()
        } else {
            unregisterListener()
            cancelPendingExpire()
        }
    }

    override fun onDestroy() {
        unregisterListener()
        cancelPendingExpire()
    }

    fun cancelPendingExpire() {
        clipVersion++
        pendingExpireRunnable?.let { handler.removeCallbacks(it) }
        pendingExpireRunnable = null
    }

    private fun handlePrimaryClipChanged() {
        val manager = clipboardManager ?: return
        val description = runCatching { manager.primaryClipDescription }.getOrNull()
        if (description == null) {
            cancelPendingExpire()
            return
        }

        if (LawnTablePreferences.isClipboardAutoExpireEnabled(context)) {
            scheduleExpire()
        }
    }

    private fun scheduleExpire() {
        cancelPendingExpire()
        val timeoutSeconds = LawnTablePreferences.getClipboardAutoExpireSeconds(context)
        val expectedVersion = clipVersion
        val runnable = Runnable {
            if (expectedVersion != clipVersion) return@Runnable
            if (!LawnTablePreferences.isClipboardAutoExpireEnabled(context)) return@Runnable

            isSelfUpdating = true
            try {
                silentClearAction()
            } finally {
                isSelfUpdating = false
            }

            if (LawnTablePreferences.isClipboardAutoExpireNotifyEnabled(context)) {
                Toast.makeText(
                    context.applicationContext,
                    R.string.lawntable_clipboard_auto_expired_toast,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        pendingExpireRunnable = runnable
        handler.postDelayed(runnable, timeoutSeconds * 1000L)
    }

    private fun registerListener() {
        if (isListenerRegistered) return
        val manager = clipboardManager ?: return
        runCatching {
            manager.addPrimaryClipChangedListener(clipChangedListener)
            isListenerRegistered = true
        }
    }

    private fun unregisterListener() {
        if (!isListenerRegistered) return
        runCatching {
            clipboardManager?.removePrimaryClipChangedListener(clipChangedListener)
        }
        isListenerRegistered = false
    }
}
