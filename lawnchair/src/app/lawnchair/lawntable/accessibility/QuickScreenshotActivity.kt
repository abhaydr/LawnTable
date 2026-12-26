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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.FileProvider
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Privacy-safe in-memory screenshot editor.
 *
 * Allows cropping, blackout/pixelate redaction, copying via `FileProvider`, sharing, or
 * explicitly saving to Gallery (`MediaStore`). Recycles bitmaps promptly on finish.
 */
class QuickScreenshotActivity : ComponentActivity() {

    private var sourceBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bitmap = ScreenshotEditorState.takePendingBitmap()
        if (bitmap == null || bitmap.isRecycled) {
            finish()
            return
        }
        sourceBitmap = bitmap
        val defaultStyle = RedactionStyle.fromPref(LawnTablePreferences.getScreenshotRedactionStyle(this))
        val initialTool = when (defaultStyle) {
            RedactionStyle.SOLID_BLACK -> EditorTool.REDACT_SOLID
            RedactionStyle.PIXELATE -> EditorTool.REDACT_PIXELATE
        }

        setContent {
            LawnchairTheme {
                var state by remember { mutableStateOf(ScreenshotEditorUiState(activeTool = initialTool)) }
                QuickScreenshotEditorScreen(
                    bitmap = bitmap,
                    state = state,
                    onToolSelected = { tool -> state = state.copy(activeTool = tool) },
                    onUndo = {
                        if (state.redactions.isNotEmpty()) {
                            state = state.copy(redactions = state.redactions.dropLast(1))
                        }
                    },
                    onResetCrop = { state = state.copy(cropRect = NormalizedRect.Full) },
                    onDragStart = { start ->
                        state = state.copy(draftRect = NormalizedRect(start.x, start.y, start.x, start.y))
                    },
                    onDragUpdate = { current ->
                        val draft = state.draftRect ?: return@QuickScreenshotEditorScreen
                        state = state.copy(draftRect = draft.copy(right = current.x, bottom = current.y))
                    },
                    onDragEnd = {
                        val completed = state.draftRect?.normalized()
                        state = if (completed != null) {
                            when (state.activeTool) {
                                EditorTool.CROP -> state.copy(cropRect = completed, draftRect = null)
                                EditorTool.REDACT_SOLID -> state.copy(
                                    redactions = state.redactions + RedactionBox(completed, RedactionStyle.SOLID_BLACK),
                                    draftRect = null,
                                )
                                EditorTool.REDACT_PIXELATE -> state.copy(
                                    redactions = state.redactions + RedactionBox(completed, RedactionStyle.PIXELATE),
                                    draftRect = null,
                                )
                            }
                        } else {
                            state.copy(draftRect = null)
                        }
                    },
                    onCopy = { copyResult(bitmap, state) },
                    onShare = { shareResult(bitmap, state) },
                    onSave = { saveToGallery(bitmap, state) },
                    onDiscard = { finish() },
                )
            }
        }
    }

    override fun onDestroy() {
        sourceBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        sourceBitmap = null
        ScreenshotEditorState.clearPendingBitmap()
        super.onDestroy()
    }

    private fun writeTempUri(bitmap: Bitmap, state: ScreenshotEditorUiState): Uri? {
        val rendered = ScreenshotEditorState.renderFinalBitmap(bitmap, state.cropRect, state.redactions)
        return try {
            val file = ScreenshotEditorState.tempShotFile(this)
            FileOutputStream(file).use { out ->
                rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        } catch (_: Exception) {
            null
        } finally {
            rendered.recycle()
        }
    }

    private fun copyResult(bitmap: Bitmap, state: ScreenshotEditorUiState) {
        val uri = writeTempUri(bitmap, state) ?: return
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        runCatching {
            cm.setPrimaryClip(ClipData.newUri(contentResolver, "Screenshot", uri))
            Toast.makeText(this, R.string.lawntable_quick_screenshot_copied_toast, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    private fun shareResult(bitmap: Bitmap, state: ScreenshotEditorUiState) {
        val uri = writeTempUri(bitmap, state) ?: return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.lawntable_quick_screenshot_share)))
    }

    private fun saveToGallery(bitmap: Bitmap, state: ScreenshotEditorUiState) {
        val rendered = ScreenshotEditorState.renderFinalBitmap(bitmap, state.cropRect, state.redactions)
        try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "LawnTable_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LawnTable")
                }
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                contentResolver.openOutputStream(uri)?.use { out ->
                    rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Toast.makeText(this, R.string.lawntable_quick_screenshot_saved_toast, Toast.LENGTH_SHORT).show()
                finish()
            }
        } finally {
            rendered.recycle()
        }
    }
}

@Composable
private fun QuickScreenshotEditorScreen(
    bitmap: Bitmap,
    state: ScreenshotEditorUiState,
    onToolSelected: (EditorTool) -> Unit,
    onUndo: () -> Unit,
    onResetCrop: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragUpdate: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val scrimColor = MaterialTheme.colorScheme.scrim

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ButtonDefaults.ContentPadding),
            ) {
                IconButton(onClick = onDiscard) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(id = android.R.string.cancel),
                    )
                }
                Row {
                    IconButton(
                        onClick = onUndo,
                        enabled = state.redactions.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(id = R.string.lawntable_quick_screenshot_undo),
                        )
                    }
                    IconButton(
                        onClick = onResetCrop,
                        enabled = state.cropRect != NormalizedRect.Full,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(id = R.string.lawntable_quick_screenshot_reset_crop),
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ButtonDefaults.ContentPadding),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = ListItemDefaults.Elevation,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(ButtonDefaults.TextButtonContentPadding),
                    ) {
                        Row(horizontalArrangement = Arrangement.SpaceEvenly) {
                            FilterChip(
                                selected = state.activeTool == EditorTool.CROP,
                                onClick = { onToolSelected(EditorTool.CROP) },
                                label = { Text(stringResource(id = R.string.lawntable_quick_screenshot_tool_crop)) },
                                leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null) },
                            )
                            FilterChip(
                                selected = state.activeTool == EditorTool.REDACT_SOLID,
                                onClick = { onToolSelected(EditorTool.REDACT_SOLID) },
                                label = { Text(stringResource(id = R.string.lawntable_quick_screenshot_tool_blackout)) },
                                leadingIcon = { Icon(Icons.Rounded.GridOn, contentDescription = null) },
                            )
                            FilterChip(
                                selected = state.activeTool == EditorTool.REDACT_PIXELATE,
                                onClick = { onToolSelected(EditorTool.REDACT_PIXELATE) },
                                label = { Text(stringResource(id = R.string.lawntable_quick_screenshot_tool_pixelate)) },
                                leadingIcon = { Icon(Icons.Rounded.BlurOn, contentDescription = null) },
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(onClick = onCopy) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(id = android.R.string.copy),
                                )
                            }
                            IconButton(onClick = onShare) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(id = R.string.lawntable_quick_screenshot_share),
                                )
                            }
                            IconButton(onClick = onSave) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = stringResource(id = R.string.lawntable_quick_screenshot_save),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            var imgOrigin by remember { mutableStateOf(Offset.Zero) }
            var imgSize by remember { mutableStateOf(Size.Zero) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(state.activeTool) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                if (imgSize.width > 0f && imgSize.height > 0f) {
                                    onDragStart(toNormalized(pos, imgOrigin, imgSize))
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (imgSize.width > 0f && imgSize.height > 0f) {
                                    onDragUpdate(toNormalized(change.position, imgOrigin, imgSize))
                                }
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                        )
                    },
            ) {
                val scale = min(size.width / imageBitmap.width, size.height / imageBitmap.height)
                val drawW = imageBitmap.width * scale
                val drawH = imageBitmap.height * scale
                val left = (size.width - drawW) / 2f
                val top = (size.height - drawH) / 2f
                imgOrigin = Offset(left, top)
                imgSize = Size(drawW, drawH)

                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                )

                // Draw committed redactions
                state.redactions.forEach { box ->
                    val r = box.rect.normalized()
                    drawRect(
                        color = if (box.style == RedactionStyle.SOLID_BLACK) Color.Black else scrimColor.copy(alpha = 0.72f),
                        topLeft = Offset(left + r.left * drawW, top + r.top * drawH),
                        size = Size((r.right - r.left) * drawW, (r.bottom - r.top) * drawH),
                    )
                }

                // Draw active crop frame
                val c = state.cropRect.normalized()
                drawRect(
                    color = primaryColor,
                    topLeft = Offset(left + c.left * drawW, top + c.top * drawH),
                    size = Size((c.right - c.left) * drawW, (c.bottom - c.top) * drawH),
                    style = Stroke(width = 3f),
                )

                // Draw in-progress drag box
                state.draftRect?.normalized()?.let { d ->
                    drawRect(
                        color = outlineColor,
                        topLeft = Offset(left + d.left * drawW, top + d.top * drawH),
                        size = Size((d.right - d.left) * drawW, (d.bottom - d.top) * drawH),
                        style = Stroke(width = 2f),
                    )
                }
            }
        }
    }
}

private fun toNormalized(
    point: Offset,
    origin: Offset,
    size: Size,
): Offset = Offset(
    x = ((point.x - origin.x) / size.width).coerceIn(0f, 1f),
    y = ((point.y - origin.y) / size.height).coerceIn(0f, 1f),
)
