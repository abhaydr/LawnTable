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
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lawnchair.lawntable.LawnTablePreferences
import app.lawnchair.lawntable.clipboard.UrlTrackingCleaner
import com.android.launcher3.R

@Immutable
data class CopiedTextBlock(
    val id: Int,
    val text: String,
    val bounds: Rect,
    val isUrl: Boolean,
)

@Immutable
data class UniversalCopyUiState(
    val blocks: List<CopiedTextBlock> = emptyList(),
    val selectedIds: Set<Int> = emptySet(),
    val listMode: Boolean = false,
)

/**
 * On-demand Universal Text Copy controller.
 *
 * Declares `requiredEventTypes() = 0` so there is zero background overhead. Reads visible
 * text nodes only when explicitly triggered, skips all password fields (`isPassword`),
 * keeps text strictly in memory, and wipes references on dismiss.
 */
class UniversalCopyController(
    private val service: AccessibilityService,
) : AccessibilityFeatureModule {

    private var overlayWindow: AccessibilityOverlayWindow? = null
    private var uiState by mutableStateOf(UniversalCopyUiState())

    override fun isEnabled(): Boolean = LawnTablePreferences.isUniversalCopyEnabled(service)

    override fun onPreferencesChanged() {
        if (!isEnabled()) {
            dismiss()
        }
    }

    override fun onDestroy() {
        dismiss()
    }

    fun trigger() {
        if (!isEnabled()) {
            Toast.makeText(
                service.applicationContext,
                R.string.lawntable_universal_copy_disabled_toast,
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val root = service.rootInActiveWindow
        if (root == null) {
            Toast.makeText(
                service.applicationContext,
                R.string.lawntable_universal_copy_empty_toast,
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        val collected = mutableListOf<CopiedTextBlock>()
        try {
            collectTextNodes(root, collected, depth = 0)
        } finally {
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
        }

        if (collected.isEmpty()) {
            Toast.makeText(
                service.applicationContext,
                R.string.lawntable_universal_copy_empty_toast,
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        uiState = UniversalCopyUiState(blocks = collected)
        val window = overlayWindow ?: AccessibilityOverlayWindow(
            service = service,
            layoutParams = AccessibilityOverlayWindow.fullScreenInteractiveParams(focusable = true),
        ).also { overlayWindow = it }

        window.show {
            UniversalCopyOverlay(
                state = uiState,
                onToggleBlock = ::toggleBlock,
                onToggleViewMode = ::toggleViewMode,
                onSelectAll = ::selectAll,
                onCopySelected = ::copySelectedAndDismiss,
                onCleanAndCopyUrl = ::cleanAndCopyUrlAndDismiss,
                onDismiss = ::dismiss,
            )
        }
    }

    fun dismiss() {
        overlayWindow?.dismiss()
        overlayWindow = null
        uiState = UniversalCopyUiState()
    }

    private fun toggleBlock(id: Int) {
        val next = if (id in uiState.selectedIds) {
            uiState.selectedIds - id
        } else {
            uiState.selectedIds + id
        }
        uiState = uiState.copy(selectedIds = next)
    }

    private fun toggleViewMode() {
        uiState = uiState.copy(listMode = !uiState.listMode)
    }

    private fun selectAll() {
        val allIds = uiState.blocks.mapTo(mutableSetOf()) { it.id }
        val next = if (uiState.selectedIds.size == allIds.size) emptySet() else allIds
        uiState = uiState.copy(selectedIds = next)
    }

    private fun copySelectedAndDismiss() {
        val selectedText = uiState.blocks
            .filter { it.id in uiState.selectedIds }
            .joinToString(separator = "\n") { it.text }
        if (selectedText.isNotEmpty()) {
            copyPlainText(selectedText)
        }
        dismiss()
    }

    private fun cleanAndCopyUrlAndDismiss(rawText: String) {
        val customParams = UrlTrackingCleaner.parseCustomParams(
            LawnTablePreferences.getUrlCleanerCustomParams(service),
        )
        val cleaned = UrlTrackingCleaner.cleanText(rawText, customParams).cleaned
        copyPlainText(cleaned)
        dismiss()
    }

    private fun copyPlainText(text: String) {
        val cm = service.getSystemService(ClipboardManager::class.java) ?: return
        runCatching {
            cm.setPrimaryClip(ClipData.newPlainText("Copied text", text))
            Toast.makeText(
                service.applicationContext,
                R.string.lawntable_universal_copy_copied_toast,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun collectTextNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<CopiedTextBlock>,
        depth: Int,
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_NODES) return
        if (!node.isVisibleToUser || node.isPassword) return

        val candidate = node.text?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }

        if (candidate != null) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.isEmpty) {
                out.add(
                    CopiedTextBlock(
                        id = out.size,
                        text = candidate,
                        bounds = rect,
                        isUrl = UrlTrackingCleaner.containsUrl(candidate),
                    ),
                )
            }
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            if (out.size >= MAX_NODES) break
            val child = node.getChild(i) ?: continue
            try {
                collectTextNodes(child, out, depth + 1)
            } finally {
                @Suppress("DEPRECATION")
                runCatching { child.recycle() }
            }
        }
    }

    private companion object {
        const val MAX_DEPTH = 40
        const val MAX_NODES = 400
    }
}
