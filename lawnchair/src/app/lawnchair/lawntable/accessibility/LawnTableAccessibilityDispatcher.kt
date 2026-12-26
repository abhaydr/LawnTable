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

package app.lawnchair.lawntable.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import app.lawnchair.lawntable.clipboard.ClearClipboardOnLockReceiver
import app.lawnchair.lawntable.clipboard.ClipboardAutoExpireController
import app.lawnchair.lawntable.clipboard.ClipboardCleaner

/**
 * Central, lightweight dispatcher attached to `LawnchairAccessibilityService`.
 *
 * Keeps upstream `LawnchairAccessibilityService.kt` as a thin forwarding stub while
 * computing `serviceInfo` dynamically so `eventTypes` stays `0` unless an enabled
 * LawnTable module explicitly requests events.
 */
class LawnTableAccessibilityDispatcher(
    private val service: AccessibilityService,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val clipboardAutoExpireController = ClipboardAutoExpireController(
        context = service,
        silentClearAction = ::clearClipboardSilently,
    )
    private val edgeSlidersController = EdgeSlidersController(service)
    private val universalCopyController = UniversalCopyController(service)
    private val quickScreenshotController = QuickScreenshotController(service)
    private val modules: List<AccessibilityFeatureModule> = listOf(
        ClearClipboardOnLockReceiver(
            context = service,
            silentClearAction = {
                clipboardAutoExpireController.cancelPendingExpire()
                clearClipboardSilently()
                if (app.lawnchair.lawntable.LawnTablePreferences.isScreenshotClearCacheOnLock(service)) {
                    ScreenshotEditorState.clearTempCache(service)
                }
            },
        ),
        clipboardAutoExpireController,
        edgeSlidersController,
        universalCopyController,
    )

    fun onServiceConnected() {
        activeDispatcher = this
        notifyPreferencesChanged()
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        modules.forEach { module ->
            if (module.isEnabled()) {
                module.onAccessibilityEvent(event)
            }
        }
    }

    fun onDestroy() {
        modules.forEach { it.onDestroy() }
        if (activeDispatcher === this) {
            activeDispatcher = null
        }
    }

    fun notifyPreferencesChanged() {
        reconfigureServiceInfo()
        modules.forEach { it.onPreferencesChanged() }
    }

    private fun reconfigureServiceInfo() {
        var eventTypesMask = 0
        var flagsMask = 0
        modules.forEach { module ->
            if (module.isEnabled()) {
                eventTypesMask = eventTypesMask or module.requiredEventTypes()
                flagsMask = flagsMask or module.requiredFlags()
            }
        }
        val info = (service.serviceInfo ?: AccessibilityServiceInfo()).apply {
            eventTypes = eventTypesMask
            flags = flagsMask
            packageNames = emptyArray()
        }
        service.serviceInfo = info
    }

    /**
     * Silently clears the primary clipboard without showing any toast.
     *
     * On Android 10+ (API 29+), clearing from background requires window focus; when available,
     * briefly attaches a 1x1 invisible focusable `TYPE_ACCESSIBILITY_OVERLAY` to satisfy the
     * focus requirement and removes it immediately.
     */
    fun clearClipboardSilently() {
        val runClear = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                clearClipboardWithTransientFocusOverlay()
            } else {
                ClipboardCleaner.clear(service)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runClear()
        } else {
            mainHandler.post { runClear() }
        }
    }

    private fun clearClipboardWithTransientFocusOverlay() {
        val windowManager = service.getSystemService(WindowManager::class.java)
        if (windowManager == null) {
            ClipboardCleaner.clear(service)
            return
        }
        val focusView = View(service).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0f
        }
        val attached = runCatching {
            windowManager.addView(focusView, params)
            true
        }.getOrDefault(false)

        if (!attached) {
            ClipboardCleaner.clear(service)
            return
        }

        focusView.post {
            try {
                ClipboardCleaner.clear(service)
            } finally {
                runCatching { windowManager.removeViewImmediate(focusView) }
            }
        }
    }

    companion object {
        @Volatile
        private var activeDispatcher: LawnTableAccessibilityDispatcher? = null

        fun notifyPreferencesChangedIfConnected() {
            activeDispatcher?.notifyPreferencesChanged()
        }

        fun triggerUniversalCopyIfConnected() {
            activeDispatcher?.universalCopyController?.trigger()
        }

        fun triggerQuickScreenshotIfConnected() {
            activeDispatcher?.quickScreenshotController?.capture()
        }
    }
}
