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
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.widget.Toast
import com.android.launcher3.R

/**
 * Captures the screen strictly into memory via [AccessibilityService.takeScreenshot] (API 30+)
 * and opens [QuickScreenshotActivity] without writing to MediaStore or Gallery.
 */
class QuickScreenshotController(
    private val service: AccessibilityService,
) {
    fun capture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(
                service.applicationContext,
                R.string.lawntable_quick_screenshot_unsupported_toast,
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    val hardwareBuffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    val softwareBitmap = try {
                        val wrapped = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                        wrapped?.copy(Bitmap.Config.ARGB_8888, false).also {
                            wrapped?.recycle()
                        }
                    } finally {
                        hardwareBuffer.close()
                    }

                    if (softwareBitmap == null) {
                        showCaptureFailed()
                        return
                    }

                    ScreenshotEditorState.setPendingBitmap(softwareBitmap)
                    val intent = Intent(service, QuickScreenshotActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                        )
                    }
                    service.startActivity(intent)
                }

                override fun onFailure(errorCode: Int) {
                    showCaptureFailed()
                }
            },
        )
    }

    private fun showCaptureFailed() {
        Toast.makeText(
            service.applicationContext,
            R.string.lawntable_quick_screenshot_failed_toast,
            Toast.LENGTH_SHORT,
        ).show()
    }
}
