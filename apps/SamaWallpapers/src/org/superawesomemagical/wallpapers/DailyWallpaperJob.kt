/*
 * Copyright (C) 2026 SuperAwesomeMagicalMobile
 * SPDX-License-Identifier: Apache-2.0
 */

package org.superawesomemagical.wallpapers

import android.app.job.JobParameters
import android.app.job.JobService
import kotlin.concurrent.thread

/** Runs about hourly while the daily spotlight is on; sets a new wallpaper once a day. */
class DailyWallpaperJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            Spotlight.changeIfNewDay(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
