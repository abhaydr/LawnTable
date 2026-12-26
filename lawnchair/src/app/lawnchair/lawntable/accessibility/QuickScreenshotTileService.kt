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

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Opt-in Quick Settings tile to trigger [QuickScreenshotController] on demand.
 * Disabled by default in AndroidManifest.xml.
 */
class QuickScreenshotTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        LawnTableAccessibilityDispatcher.triggerQuickScreenshotIfConnected()
    }
}
