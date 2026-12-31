// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Runs requests off the main thread and brings the answer back, unless the screen has gone.
package org.superawesomemagical.flip.link

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

class Work(private val activity: Activity, threads: Int = 1) {
    private val pool = Executors.newFixedThreadPool(threads)
    private val main = Handler(Looper.getMainLooper())

    fun <T> run(job: () -> T, failed: (Exception) -> Unit = {}, done: (T) -> Unit = {}) {
        try {
            pool.execute {
                try {
                    val result = job()
                    back { done(result) }
                } catch (e: Exception) {
                    // Only the kind of problem: messages can hold addresses or what someone wrote.
                    Log.w("SamaFlip", "request failed: ${e.javaClass.simpleName} ${(e as? HttpError)?.code ?: ""}")
                    back { failed(e) }
                }
            }
        } catch (e: RejectedExecutionException) { /* the screen is closing */ }
    }

    private fun back(then: () -> Unit) = main.post { if (!activity.isDestroyed && !activity.isFinishing) then() }

    fun close() { pool.shutdownNow() }
}
