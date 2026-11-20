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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/** Runs the engine off the main thread. Used after a UI edit (the UI process stays alive). */
object Wellbeing {
    private val io = Executors.newSingleThreadExecutor()

    fun apply(context: Context) {
        val app = context.applicationContext
        io.execute {
            try {
                WellbeingEngine(app).apply()
            } catch (e: Exception) {
                android.util.Log.e("SamaWellbeing", "apply failed", e)
            }
        }
    }
}

/**
 * Base receiver that runs the engine while keeping the process alive. A plain receiver would be
 * killed as soon as onReceive returns, before background work runs, so we hold the broadcast open
 * with goAsync() and finish it when done.
 */
abstract class EngineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                WellbeingEngine(app).apply()
            } catch (e: Exception) {
                android.util.Log.e("SamaWellbeing", "receiver apply failed", e)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Re-apply schedules after a reboot (direct-boot aware, so blocks hold before first unlock). */
class BootReceiver : EngineReceiver()

/** Schedule-boundary alarms and daily-limit callbacks land here. */
class WellbeingReceiver : EngineReceiver()
