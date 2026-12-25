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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeFolderWidgetTest {
    private class InMemoryStore : LargeFolderWidgetKeyValueStore {
        private val data = mutableMapOf<String, String>()
        override fun getString(key: String): String? = data[key]
        override fun putString(key: String, value: String) {
            data[key] = value
        }
        override fun remove(key: String) {
            data.remove(key)
        }
    }

    @Test
    fun calculate_missingOrZeroBounds_defaultsTo3x3() {
        val zero = LargeFolderGridCalculator.calculate(0, 0)
        assertEquals(3, zero.columns)
        assertEquals(3, zero.rows)
        assertEquals(9, zero.slotCount)

        val negative = LargeFolderGridCalculator.calculate(-10, 200)
        assertEquals(3, negative.columns)
        assertEquals(3, negative.rows)
    }

    @Test
    fun calculate_commonWidgetSizes_returnsExpectedGrid() {
        assertEquals(LargeFolderGridSize(2, 2), LargeFolderGridCalculator.calculate(110, 110))
        assertEquals(LargeFolderGridSize(2, 3), LargeFolderGridCalculator.calculate(110, 180))
        assertEquals(LargeFolderGridSize(3, 3), LargeFolderGridCalculator.calculate(180, 180))
        assertEquals(LargeFolderGridSize(4, 4), LargeFolderGridCalculator.calculate(250, 250))
    }

    @Test
    fun calculate_withTitleHeader_reservesHeaderHeight() {
        val withoutTitle = LargeFolderGridCalculator.calculate(180, 180, showTitle = false)
        val withTitle = LargeFolderGridCalculator.calculate(180, 180, showTitle = true)
        assertTrue(withTitle.rows <= withoutTitle.rows)
        assertEquals(withoutTitle.columns, withTitle.columns)
    }

    @Test
    fun calculate_clampsExtremeSizes() {
        val tiny = LargeFolderGridCalculator.calculate(10, 10)
        assertEquals(1, tiny.columns)
        assertEquals(1, tiny.rows)

        val huge = LargeFolderGridCalculator.calculate(1000, 1000)
        assertEquals(6, huge.columns)
        assertEquals(6, huge.rows)
    }

    @Test
    fun repository_setSwapClearAndDeleteSlots_persistsCorrectly() {
        val repo = LargeFolderWidgetRepository(InMemoryStore())
        val appA = FolderSlotApp("com.example.a", "com.example.a.Main", userSerial = 0L)
        val appB = FolderSlotApp("com.example.b", "com.example.b.Main", userSerial = 10L)

        repo.setSlotBlocking(42, 0, appA)
        repo.setSlotBlocking(42, 8, appB)

        val loaded = repo.getConfigBlocking(42)
        assertEquals(appA, loaded.slots[0])
        assertEquals(appB, loaded.slots[8])
        assertEquals(2, loaded.slots.size)

        // Swap occupied with empty slot
        val swapped = repo.swapSlotsBlocking(42, 0, 1)
        assertNull(swapped.slots[0])
        assertEquals(appA, swapped.slots[1])
        assertEquals(appB, swapped.slots[8])

        // Clearing one slot preserves other slots (e.g. hidden overflow slots when shrunk)
        val afterClear = repo.clearSlotBlocking(42, 1)
        assertNull(afterClear.slots[1])
        assertEquals(appB, afterClear.slots[8])

        // Deleting widget removes its config cleanly
        repo.deleteConfigsBlocking(intArrayOf(42))
        assertTrue(repo.getConfigBlocking(42).slots.isEmpty())
    }

    @Test
    fun repository_corruptedJson_fallsBackToDefaultConfig() {
        val store = InMemoryStore()
        store.putString("widget_99", "{not-valid-json")
        val repo = LargeFolderWidgetRepository(store)
        val config = repo.getConfigBlocking(99)
        assertEquals(LargeFolderWidgetConfig(), config)
    }
}
