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
    val isSoftwareDim: Boolean = false,
)

/**
 * Attaches configurable left/right vertical edge strips via `TYPE_ACCESSIBILITY_OVERLAY`
 * to adjust media volume or screen brightness smoothly from inside any app.
 *
 * Falls back to a local software dim overlay when `WRITE_SETTINGS` is not granted.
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
    private var dimOverlayView: View? = null
    private var hudWindow: AccessibilityOverlayWindow? = null
    private var isScreenReceiverRegistered = false
    private var screenDimAlpha = 0f
    private var hudState by mutableStateOf(EdgeSliderHudState())

    private val hideHudRunnable = Runnable {
        hudState = hudState.copy(visible = false)
        hudWindow?.dismiss()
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
            removeDimOverlay()
            hudWindow?.dismiss()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideHudRunnable)
        unregisterScreenReceiver()
        detachStrips()
        removeDimOverlay()
        hudWindow?.dismiss()
        hudWindow = null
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

        val view = View(service)
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = (if (side == EdgeSide.LEFT) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        }

        var downY = 0f
        var dragging = false
        var startProgress = 0f
        var lastHapticBucket = -1

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    dragging = false
                    startProgress = readCurrentProgress(action)
                    lastHapticBucket = (startProgress * HAPTIC_BUCKETS).roundToInt()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaY = downY - event.rawY
                    if (!dragging && abs(deltaY) > touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        val travel = heightPx.toFloat().coerceAtLeast(1f)
                        val updated = (startProgress + deltaY / travel).coerceIn(0f, 1f)
                        val isSoftwareDim = applyProgress(action, updated)
                        val bucket = (updated * HAPTIC_BUCKETS).roundToInt()
                        if (bucket != lastHapticBucket && LawnTablePreferences.isEdgeSliderHapticsEnabled(service)) {
                            lastHapticBucket = bucket
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                        showHud(side, action, updated, isSoftwareDim)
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

    private fun readCurrentProgress(action: EdgeSliderAction): Float = when (action) {
        EdgeSliderAction.VOLUME -> {
            val am = audioManager ?: return 0f
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
        }

        EdgeSliderAction.BRIGHTNESS -> {
            if (Settings.System.canWrite(service)) {
                val current = runCatching {
                    Settings.System.getInt(service.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
                }.getOrDefault(MAX_BRIGHTNESS / 2)
                current.toFloat() / MAX_BRIGHTNESS.toFloat()
            } else {
                (1f - (screenDimAlpha / MAX_DIM_ALPHA)).coerceIn(0f, 1f)
            }
        }

        EdgeSliderAction.NONE -> 0f
    }

    /**
     * Applies [progress] (`0f..1f`) and returns `true` when brightness fell back to software dimming.
     */
    private fun applyProgress(action: EdgeSliderAction, progress: Float): Boolean = when (action) {
        EdgeSliderAction.VOLUME -> {
            val am = audioManager ?: return false
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = (progress * max).roundToInt().coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            false
        }

        EdgeSliderAction.BRIGHTNESS -> {
            if (Settings.System.canWrite(service)) {
                removeDimOverlay()
                val target = (progress * MAX_BRIGHTNESS).roundToInt().coerceIn(1, MAX_BRIGHTNESS)
                runCatching {
                    Settings.System.putInt(
                        service.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        target,
                    )
                }
                false
            } else {
                screenDimAlpha = ((1f - progress) * MAX_DIM_ALPHA).coerceIn(0f, MAX_DIM_ALPHA)
                updateDimOverlay(screenDimAlpha)
                true
            }
        }

        EdgeSliderAction.NONE -> false
    }

    private fun updateDimOverlay(alpha: Float) {
        val wm = windowManager ?: return
        if (alpha <= 0.01f) {
            removeDimOverlay()
            return
        }
        val view = dimOverlayView ?: View(service).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
        }.also { newView ->
            val params = AccessibilityOverlayWindow.fullScreenPassThroughParams()
            val attached = runCatching {
                wm.addView(newView, params)
                true
            }.getOrDefault(false)
            if (attached) {
                dimOverlayView = newView
            } else {
                return
            }
        }
        view.alpha = alpha
    }

    private fun removeDimOverlay() {
        val view = dimOverlayView ?: return
        dimOverlayView = null
        runCatching { windowManager?.removeViewImmediate(view) }
    }

    private fun showHud(
        side: EdgeSide,
        action: EdgeSliderAction,
        progress: Float,
        isSoftwareDim: Boolean,
    ) {
        mainHandler.removeCallbacks(hideHudRunnable)
        hudState = EdgeSliderHudState(
            visible = true,
            side = side,
            action = action,
            progress = progress,
            isSoftwareDim = isSoftwareDim,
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
        const val MAX_DIM_ALPHA = 0.85f
        const val HAPTIC_BUCKETS = 16
        const val HUD_HIDE_DELAY_MS = 800L
    }
}
