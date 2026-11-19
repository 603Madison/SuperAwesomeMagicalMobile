/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.superawesomemagical.wellbeing

import android.os.SystemClock

/**
 * The time Wellbeing goes by. Setting the phone's clock forward must not skip a delayed loosening,
 * and setting it to an allowed hour must not open a blocked app, so this prefers network time
 * (NTP, kept by the system once it has synced since boot) over the clock the user can change.
 * Before the first sync it falls back to the phone's clock.
 */
object TrustedClock {
    fun now(): Long = try {
        SystemClock.currentNetworkTimeClock().millis()
    } catch (e: Exception) {
        System.currentTimeMillis()
    }

    /** Converts a trusted time to the phone's clock, for scheduling an RTC alarm. */
    fun toWallClock(trusted: Long): Long = System.currentTimeMillis() + (trusted - now())
}
