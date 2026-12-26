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

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * No-display trampoline activity launched via `TileService.startActivityAndCollapse()`
 * so the Quick Settings notification shade collapses before Universal Copy reads the
 * active window or Quick Screenshot captures the screen.
 */
class AccessibilityActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent?.getStringExtra(EXTRA_ACTION)
        finishAndRemoveTask()

        if (action == null) return
        // Wait for the Quick Settings collapse transition to finish so the target app
        // is visible and focused before capturing or reading its window tree.
        Handler(Looper.getMainLooper()).postDelayed({
            when (action) {
                ACTION_UNIVERSAL_COPY -> LawnTableAccessibilityDispatcher.triggerUniversalCopyIfConnected()
                ACTION_QUICK_SCREENSHOT -> LawnTableAccessibilityDispatcher.triggerQuickScreenshotIfConnected()
            }
        }, SHADE_COLLAPSE_DELAY_MS)
    }

    companion object {
        const val EXTRA_ACTION = "lawntable_accessibility_action"
        const val ACTION_UNIVERSAL_COPY = "universal_copy"
        const val ACTION_QUICK_SCREENSHOT = "quick_screenshot"
        private const val SHADE_COLLAPSE_DELAY_MS = 350L

        fun createIntent(context: Context, action: String): Intent =
            Intent(context, AccessibilityActionActivity::class.java).apply {
                putExtra(EXTRA_ACTION, action)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
            }
    }
}
