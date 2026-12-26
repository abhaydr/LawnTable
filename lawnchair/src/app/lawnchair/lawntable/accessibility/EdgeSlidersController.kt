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
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.lawnchair.lawntable.LawnTablePreferences
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EdgeSliderAction(val prefValue: String) {
    NONE("none"),
    BRIGHTNESS("brightness"),
    VOLUME("volume"),
    ;

    companion object {
        fun fromPref(value: String): EdgeSliderAction =
            entries.firstOrNull { it.prefValue == value } ?: NONE
    }
}

enum class EdgeVerticalPosition(val prefValue: String, val gravity: Int) {
    TOP("top", Gravity.TOP),
    CENTER("center", Gravity.CENTER_VERTICAL),
    BOTTOM("bottom", Gravity.BOTTOM),
    ;

    companion object {
        fun fromPref(value: String): EdgeVerticalPosition =
            entries.firstOrNull { it.prefValue == value } ?: CENTER
    }
}

enum class EdgeSide {
    LEFT,
    RIGHT,
}

@Immutable
data class EdgeSliderHudState(
    val visible: Boolean = false,
    val side: EdgeSide = EdgeSide.RIGHT,
    val action: EdgeSliderAction = EdgeSliderAction.VOLUME,
    val progress: Float = 0f,
)

@Immutable
data class EdgeSliderPreviewState(
    val visible: Boolean = false,
    val showLeft: Boolean = false,
    val showRight: Boolean = false,
    val widthPercent: Int = 5,
    val heightPercent: Int = 45,
    val position: EdgeVerticalPosition = EdgeVerticalPosition.CENTER,
)

/**
 * Attaches configurable left/right vertical edge strips via `TYPE_ACCESSIBILITY_OVERLAY`
 * to adjust media volume or real hardware screen brightness smoothly from inside any app.
 *
 * Brightness requires `Settings.System.canWrite(context)` (`WRITE_SETTINGS`); when not granted,
 * the brightness slider does nothing instead of applying a fake overlay.
 */
class EdgeSlidersController(
    private val service: AccessibilityService,
) : AccessibilityFeatureModule {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager: WindowManager?
        get() = service.getSystemService(WindowManager::class.java)
    private val audioManager: AudioManager?
        get() = service.getSystemService(AudioManager::class.java)
    private val touchSlop: Int
        get() = ViewConfiguration.get(service).scaledTouchSlop

    private var leftStripView: View? = null
    private var rightStripView: View? = null
    private var hudWindow: AccessibilityOverlayWindow? = null
    private var previewWindow: AccessibilityOverlayWindow? = null
    private var isScreenReceiverRegistered = false
    private var hudState by mutableStateOf(EdgeSliderHudState())
    private var previewState by mutableStateOf(EdgeSliderPreviewState())

    private val dismissHudRunnable = Runnable {
        hudWindow?.dismiss()
    }

    private val hideHudRunnable = Runnable {
        hudState = hudState.copy(visible = false)
        // Wait for AnimatedVisibility exit transition to complete before removing the window.
        mainHandler.removeCallbacks(dismissHudRunnable)
        mainHandler.postDelayed(dismissHudRunnable, EXIT_ANIM_DELAY_MS)
    }

    private val dismissPreviewRunnable = Runnable {
        previewWindow?.dismiss()
    }

    private val hidePreviewRunnable = Runnable {
        previewState = previewState.copy(visible = false)
        mainHandler.removeCallbacks(dismissPreviewRunnable)
        mainHandler.postDelayed(dismissPreviewRunnable, EXIT_ANIM_DELAY_MS)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> detachStrips()
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_SCREEN_ON,
                -> if (isEnabled()) attachStrips()
            }
        }
    }

    override fun isEnabled(): Boolean = LawnTablePreferences.isEdgeSlidersEnabled(service)

    override fun onPreferencesChanged() {
        if (isEnabled()) {
            registerScreenReceiver()
            detachStrips()
            attachStrips()
        } else {
            unregisterScreenReceiver()
            detachStrips()
            dismissAllOverlaysNow()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        unregisterScreenReceiver()
        detachStrips()
        dismissAllOverlaysNow()
        hudWindow = null
        previewWindow = null
    }

    fun flashPreview() {
        if (!isEnabled()) return
        val leftEnabled = EdgeSliderAction.fromPref(LawnTablePreferences.getEdgeLeftAction(service)) != EdgeSliderAction.NONE
        val rightEnabled = EdgeSliderAction.fromPref(LawnTablePreferences.getEdgeRightAction(service)) != EdgeSliderAction.NONE
        if (!leftEnabled && !rightEnabled) return

        mainHandler.removeCallbacks(hidePreviewRunnable)
        mainHandler.removeCallbacks(dismissPreviewRunnable)
        previewState = EdgeSliderPreviewState(
            visible = true,
            showLeft = leftEnabled,
            showRight = rightEnabled,
            widthPercent = LawnTablePreferences.getEdgeSliderWidthPercent(service),
            heightPercent = LawnTablePreferences.getEdgeSliderHeightPercent(service),
            position = EdgeVerticalPosition.fromPref(LawnTablePreferences.getEdgeVerticalPosition(service)),
        )
        val window = previewWindow ?: AccessibilityOverlayWindow(
            service = service,
            layoutParams = AccessibilityOverlayWindow.fullScreenPassThroughParams(),
        ).also { previewWindow = it }
        window.show {
            EdgeSliderPreviewOverlay(state = previewState)
        }
        mainHandler.postDelayed(hidePreviewRunnable, PREVIEW_DURATION_MS)
    }

    private fun dismissAllOverlaysNow() {
        mainHandler.removeCallbacks(hideHudRunnable)
        mainHandler.removeCallbacks(dismissHudRunnable)
        mainHandler.removeCallbacks(hidePreviewRunnable)
        mainHandler.removeCallbacks(dismissPreviewRunnable)
        hudWindow?.dismiss()
        previewWindow?.dismiss()
    }

    private fun attachStrips() {
        val leftAction = EdgeSliderAction.fromPref(LawnTablePreferences.getEdgeLeftAction(service))
        val rightAction = EdgeSliderAction.fromPref(LawnTablePreferences.getEdgeRightAction(service))
        if (leftAction != EdgeSliderAction.NONE && leftStripView == null) {
            leftStripView = createAndAttachStrip(EdgeSide.LEFT, leftAction)
        }
        if (rightAction != EdgeSliderAction.NONE && rightStripView == null) {
            rightStripView = createAndAttachStrip(EdgeSide.RIGHT, rightAction)
        }
    }

    private fun detachStrips() {
        val wm = windowManager
        leftStripView?.let { runCatching { wm?.removeViewImmediate(it) } }
        rightStripView?.let { runCatching { wm?.removeViewImmediate(it) } }
        leftStripView = null
        rightStripView = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachStrip(
        side: EdgeSide,
        action: EdgeSliderAction,
    ): View? {
        val wm = windowManager ?: return null
        val metrics = service.resources.displayMetrics
        val widthPx = (LawnTablePreferences.getEdgeSliderWidthPercent(service) / 100f * metrics.widthPixels)
            .roundToInt()
            .coerceAtLeast(touchSlop)
        val heightPx = (LawnTablePreferences.getEdgeSliderHeightPercent(service) / 100f * metrics.heightPixels)
            .roundToInt()
            .coerceAtLeast(touchSlop * 2)
        val verticalPosition = EdgeVerticalPosition.fromPref(
            LawnTablePreferences.getEdgeVerticalPosition(service),
        )

        val view = View(service)
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = (if (side == EdgeSide.LEFT) Gravity.START else Gravity.END) or
                verticalPosition.gravity
        }

        var downX = 0f
        var downY = 0f
        var dragging = false
        var ignoredGesture = false
        var startProgress = 0f
        var lastHapticBucket = -1
        var hitBoundary = false

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    dragging = false
                    ignoredGesture = false
                    hitBoundary = false
                    startProgress = readCurrentProgress(action)
                    lastHapticBucket = (startProgress * STEP_COUNT).roundToInt()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (ignoredGesture) {
                        return@setOnTouchListener false
                    }
                    val deltaX = event.rawX - downX
                    val deltaY = downY - event.rawY
                    if (!dragging) {
                        val absX = abs(deltaX)
                        val absY = abs(deltaY)
                        if (absX > touchSlop && absX >= absY) {
                            ignoredGesture = true
                            return@setOnTouchListener false
                        }
                        if (absY > touchSlop && absY > absX * VERTICAL_LOCK_RATIO) {
                            dragging = true
                        }
                    }
                    if (dragging) {
                        if (action == EdgeSliderAction.BRIGHTNESS && !Settings.System.canWrite(service)) {
                            return@setOnTouchListener true
                        }
                        val travel = (heightPx * SWIPE_TRAVEL_FACTOR).coerceAtLeast(1f)
                        val rawProgress = (startProgress + deltaY / travel).coerceIn(0f, 1f)
                        val stepIndex = (rawProgress * STEP_COUNT).roundToInt().coerceIn(0, STEP_COUNT)
                        val steppedProgress = stepIndex / STEP_COUNT.toFloat()

                        if (stepIndex != lastHapticBucket) {
                            lastHapticBucket = stepIndex
                            applyProgress(action, steppedProgress)

                            val atBoundary = stepIndex == 0 || stepIndex == STEP_COUNT
                            if (LawnTablePreferences.isEdgeSliderHapticsEnabled(service)) {
                                if (atBoundary && !hitBoundary) {
                                    hitBoundary = true
                                    performBoundaryHaptic(v)
                                } else if (!atBoundary) {
                                    hitBoundary = false
                                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            }
                        }
                        showHud(side, action, steppedProgress)
                    }
                    true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL,
                -> {
                    if (dragging) {
                        scheduleHideHud()
                    }
                    dragging = false
                    ignoredGesture = false
                    hitBoundary = false
                    true
                }

                else -> false
            }
        }

        val attached = runCatching {
            wm.addView(view, params)
            true
        }.getOrDefault(false)
        return if (attached) view else null
    }

    private fun performBoundaryHaptic(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    private fun readCurrentProgress(action: EdgeSliderAction): Float = when (action) {
        EdgeSliderAction.VOLUME -> {
            val am = audioManager ?: return 0f
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
        }

        EdgeSliderAction.BRIGHTNESS -> {
            if (!Settings.System.canWrite(service)) return 0f
            val current = runCatching {
                Settings.System.getInt(service.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            }.getOrDefault(MAX_BRIGHTNESS / 2)
            current.toFloat() / MAX_BRIGHTNESS.toFloat()
        }

        EdgeSliderAction.NONE -> 0f
    }

    private fun applyProgress(action: EdgeSliderAction, progress: Float) {
        when (action) {
            EdgeSliderAction.VOLUME -> {
                val am = audioManager ?: return
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = (progress * max).roundToInt().coerceIn(0, max)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }

            EdgeSliderAction.BRIGHTNESS -> {
                if (!Settings.System.canWrite(service)) return
                val target = (progress * MAX_BRIGHTNESS).roundToInt().coerceIn(1, MAX_BRIGHTNESS)
                runCatching {
                    Settings.System.putInt(
                        service.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        target,
                    )
                }
            }

            EdgeSliderAction.NONE -> Unit
        }
    }

    private fun showHud(
        side: EdgeSide,
        action: EdgeSliderAction,
        progress: Float,
    ) {
        mainHandler.removeCallbacks(hideHudRunnable)
        mainHandler.removeCallbacks(dismissHudRunnable)
        hudState = EdgeSliderHudState(
            visible = true,
            side = side,
            action = action,
            progress = progress,
        )
        val window = hudWindow ?: AccessibilityOverlayWindow(
            service = service,
            layoutParams = AccessibilityOverlayWindow.fullScreenPassThroughParams(),
        ).also { hudWindow = it }
        window.show {
            EdgeSlidersOverlay(state = hudState)
        }
    }

    private fun scheduleHideHud() {
        mainHandler.removeCallbacks(hideHudRunnable)
        mainHandler.postDelayed(hideHudRunnable, HUD_HIDE_DELAY_MS)
    }

    private fun registerScreenReceiver() {
        if (isScreenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                service,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            isScreenReceiverRegistered = true
        }
    }

    private fun unregisterScreenReceiver() {
        if (!isScreenReceiverRegistered) return
        runCatching { service.unregisterReceiver(screenReceiver) }
        isScreenReceiverRegistered = false
    }

    private companion object {
        const val MAX_BRIGHTNESS = 255
        const val STEP_COUNT = 20
        const val VERTICAL_LOCK_RATIO = 1.5f
        const val SWIPE_TRAVEL_FACTOR = 0.45f
        const val HUD_HIDE_DELAY_MS = 800L
        const val EXIT_ANIM_DELAY_MS = 350L
        const val PREVIEW_DURATION_MS = 1500L
    }
}
