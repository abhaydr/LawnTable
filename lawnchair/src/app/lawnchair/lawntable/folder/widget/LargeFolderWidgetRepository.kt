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

package app.lawnchair.lawntable.folder.widget

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Abstraction for persisting serialized widget configs, enabling pure JVM unit tests.
 */
interface LargeFolderWidgetKeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

private class SharedPrefsKeyValueStore(
    private val prefs: SharedPreferences,
) : LargeFolderWidgetKeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit { putString(key, value) }
    }

    override fun remove(key: String) {
        prefs.edit { remove(key) }
    }
}

class LargeFolderWidgetRepository(
    private val store: LargeFolderWidgetKeyValueStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun getConfigBlocking(appWidgetId: Int): LargeFolderWidgetConfig {
        val raw = store.getString(keyFor(appWidgetId)) ?: return LargeFolderWidgetConfig()
        return runCatching {
            json.decodeFromString<LargeFolderWidgetConfig>(raw)
        }.getOrElse { LargeFolderWidgetConfig() }
    }

    fun saveConfigBlocking(appWidgetId: Int, config: LargeFolderWidgetConfig) {
        store.putString(keyFor(appWidgetId), json.encodeToString(config))
    }

    fun setSlotBlocking(appWidgetId: Int, slotIndex: Int, app: FolderSlotApp): LargeFolderWidgetConfig {
        val current = getConfigBlocking(appWidgetId)
        val updated = current.copy(slots = current.slots + (slotIndex to app))
        saveConfigBlocking(appWidgetId, updated)
        return updated
    }

    fun clearSlotBlocking(appWidgetId: Int, slotIndex: Int): LargeFolderWidgetConfig {
        val current = getConfigBlocking(appWidgetId)
        val updated = current.copy(slots = current.slots - slotIndex)
        saveConfigBlocking(appWidgetId, updated)
        return updated
    }

    fun swapSlotsBlocking(appWidgetId: Int, firstIndex: Int, secondIndex: Int): LargeFolderWidgetConfig {
        if (firstIndex == secondIndex) return getConfigBlocking(appWidgetId)
        val current = getConfigBlocking(appWidgetId)
        val mutable = current.slots.toMutableMap()
        val first = mutable[firstIndex]
        val second = mutable[secondIndex]
        if (second != null) mutable[firstIndex] = second else mutable.remove(firstIndex)
        if (first != null) mutable[secondIndex] = first else mutable.remove(secondIndex)
        val updated = current.copy(slots = mutable)
        saveConfigBlocking(appWidgetId, updated)
        return updated
    }

    fun clearAllSlotsBlocking(appWidgetId: Int): LargeFolderWidgetConfig {
        val current = getConfigBlocking(appWidgetId)
        val updated = current.copy(slots = emptyMap())
        saveConfigBlocking(appWidgetId, updated)
        return updated
    }

    fun deleteConfigsBlocking(appWidgetIds: IntArray) {
        appWidgetIds.forEach { store.remove(keyFor(it)) }
    }

    suspend fun getConfig(appWidgetId: Int): LargeFolderWidgetConfig =
        withContext(Dispatchers.IO) { getConfigBlocking(appWidgetId) }

    suspend fun saveConfig(appWidgetId: Int, config: LargeFolderWidgetConfig) =
        withContext(Dispatchers.IO) { saveConfigBlocking(appWidgetId, config) }

    suspend fun setSlot(appWidgetId: Int, slotIndex: Int, app: FolderSlotApp): LargeFolderWidgetConfig =
        withContext(Dispatchers.IO) { setSlotBlocking(appWidgetId, slotIndex, app) }

    suspend fun clearSlot(appWidgetId: Int, slotIndex: Int): LargeFolderWidgetConfig =
        withContext(Dispatchers.IO) { clearSlotBlocking(appWidgetId, slotIndex) }

    suspend fun swapSlots(appWidgetId: Int, firstIndex: Int, secondIndex: Int): LargeFolderWidgetConfig =
        withContext(Dispatchers.IO) { swapSlotsBlocking(appWidgetId, firstIndex, secondIndex) }

    suspend fun clearAllSlots(appWidgetId: Int): LargeFolderWidgetConfig =
        withContext(Dispatchers.IO) { clearAllSlotsBlocking(appWidgetId) }

    suspend fun deleteConfigs(appWidgetIds: IntArray) =
        withContext(Dispatchers.IO) { deleteConfigsBlocking(appWidgetIds) }

    private fun keyFor(appWidgetId: Int): String = "widget_$appWidgetId"

    companion object {
        private const val PREFS_NAME = "lawntable_large_folder_widgets"

        @Volatile
        private var instance: LargeFolderWidgetRepository? = null

        fun getInstance(context: Context): LargeFolderWidgetRepository {
            return instance ?: synchronized(this) {
                instance ?: LargeFolderWidgetRepository(
                    SharedPrefsKeyValueStore(
                        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    ),
                ).also { instance = it }
            }
        }
    }
}
