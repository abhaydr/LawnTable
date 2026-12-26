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

import android.view.accessibility.AccessibilityEvent

/**
 * Contract for isolated, opt-in LawnTable features hosted by [LawnTableAccessibilityDispatcher].
 *
 * Modules declare only the minimum event types and flags they need while enabled so that
 * `LawnchairAccessibilityService` stays at zero unnecessary overhead when features are turned off.
 */
interface AccessibilityFeatureModule {
    fun isEnabled(): Boolean
    fun requiredEventTypes(): Int = 0
    fun requiredFlags(): Int = 0
    fun onPreferencesChanged()
    fun onAccessibilityEvent(event: AccessibilityEvent) {}
    fun onDestroy() {}
}
