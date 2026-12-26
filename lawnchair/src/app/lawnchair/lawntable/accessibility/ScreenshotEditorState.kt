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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.runtime.Immutable
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class EditorTool {
    CROP,
    REDACT_SOLID,
    REDACT_PIXELATE,
}

enum class RedactionStyle(val prefValue: String) {
    SOLID_BLACK("solid"),
    PIXELATE("pixelate"),
    ;

    companion object {
        fun fromPref(value: String): RedactionStyle =
            entries.firstOrNull { it.prefValue == value } ?: SOLID_BLACK
    }
}

@Immutable
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun normalized(): NormalizedRect = NormalizedRect(
        left = min(left, right).coerceIn(0f, 1f),
        top = min(top, bottom).coerceIn(0f, 1f),
        right = max(left, right).coerceIn(0f, 1f),
        bottom = max(top, bottom).coerceIn(0f, 1f),
    )

    companion object {
        val Full = NormalizedRect(0f, 0f, 1f, 1f)
    }
}

@Immutable
data class RedactionBox(
    val rect: NormalizedRect,
    val style: RedactionStyle,
)

@Immutable
data class ScreenshotEditorUiState(
    val cropRect: NormalizedRect = NormalizedRect.Full,
    val redactions: List<RedactionBox> = emptyList(),
    val draftRect: NormalizedRect? = null,
    val activeTool: EditorTool = EditorTool.REDACT_SOLID,
)

/**
 * In-memory single-slot handoff and pure rendering helpers for Privacy-Safe Quick Screenshot.
 *
 * Avoids serializing bitmaps through Intent extras and avoids writing anything to shared
 * Gallery storage unless the user explicitly taps Save.
 */
object ScreenshotEditorState {
    private const val CACHE_SUBDIR = "lawntable_shots"
    private const val TEMP_FILE_NAME = "quick_shot.png"
    private const val PIXELATE_BLOCK_DIVISOR = 18

    private val pendingBitmap = AtomicReference<Bitmap?>(null)

    fun setPendingBitmap(bitmap: Bitmap) {
        val previous = pendingBitmap.getAndSet(bitmap)
        if (previous != null && previous !== bitmap && !previous.isRecycled) {
            previous.recycle()
        }
    }

    fun takePendingBitmap(): Bitmap? = pendingBitmap.getAndSet(null)

    fun clearPendingBitmap() {
        val previous = pendingBitmap.getAndSet(null)
        if (previous != null && !previous.isRecycled) {
            previous.recycle()
        }
    }

    fun cacheDir(context: Context): File = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }

    fun tempShotFile(context: Context): File = File(cacheDir(context), TEMP_FILE_NAME)

    fun clearTempCache(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, CACHE_SUBDIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    /**
     * Renders [redactions] and [cropRect] onto a fresh software bitmap copy.
     */
    fun renderFinalBitmap(
        source: Bitmap,
        cropRect: NormalizedRect,
        redactions: List<RedactionBox>,
    ): Bitmap {
        val working = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(working)
        val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }

        redactions.forEach { box ->
            val r = box.rect.normalized()
            val left = (r.left * working.width).roundToInt().coerceIn(0, working.width)
            val top = (r.top * working.height).roundToInt().coerceIn(0, working.height)
            val right = (r.right * working.width).roundToInt().coerceIn(left, working.width)
            val bottom = (r.bottom * working.height).roundToInt().coerceIn(top, working.height)
            if (right <= left || bottom <= top) return@forEach

            val pixelRect = Rect(left, top, right, bottom)
            when (box.style) {
                RedactionStyle.SOLID_BLACK -> canvas.drawRect(RectF(pixelRect), solidPaint)
                RedactionStyle.PIXELATE -> drawPixelatedRegion(canvas, working, pixelRect)
            }
        }

        val c = cropRect.normalized()
        val cropLeft = (c.left * working.width).roundToInt().coerceIn(0, working.width - 1)
        val cropTop = (c.top * working.height).roundToInt().coerceIn(0, working.height - 1)
        val cropWidth = ((c.right - c.left) * working.width).roundToInt()
            .coerceIn(1, working.width - cropLeft)
        val cropHeight = ((c.bottom - c.top) * working.height).roundToInt()
            .coerceIn(1, working.height - cropTop)

        if (cropLeft == 0 && cropTop == 0 && cropWidth == working.width && cropHeight == working.height) {
            return working
        }

        val cropped = Bitmap.createBitmap(working, cropLeft, cropTop, cropWidth, cropHeight)
        working.recycle()
        return cropped
    }

    private fun drawPixelatedRegion(
        canvas: Canvas,
        bitmap: Bitmap,
        region: Rect,
    ) {
        val sample = Bitmap.createBitmap(bitmap, region.left, region.top, region.width(), region.height())
        val smallW = (region.width() / PIXELATE_BLOCK_DIVISOR).coerceAtLeast(1)
        val smallH = (region.height() / PIXELATE_BLOCK_DIVISOR).coerceAtLeast(1)
        val downscaled = Bitmap.createScaledBitmap(sample, smallW, smallH, false)
        val pixelated = Bitmap.createScaledBitmap(downscaled, region.width(), region.height(), false)
        canvas.drawBitmap(pixelated, null, region, null)
        sample.recycle()
        downscaled.recycle()
        pixelated.recycle()
    }
}
