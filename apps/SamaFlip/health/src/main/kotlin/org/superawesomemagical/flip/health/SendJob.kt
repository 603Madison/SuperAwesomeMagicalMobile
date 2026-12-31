// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Sends what was logged without a connection, once there is one.
package org.superawesomemagical.flip.health

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlin.concurrent.thread

class SendJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            val again = try { Health(this).send(); false } catch (e: Exception) { true }
            jobFinished(params, again)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        fun plan(context: Context) {
            context.getSystemService(JobScheduler::class.java).schedule(JobInfo.Builder(1, ComponentName(context, SendJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
        }
    }
}
