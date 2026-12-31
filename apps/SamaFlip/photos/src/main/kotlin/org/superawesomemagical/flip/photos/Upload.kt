// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Sends this phone's own camera photos and videos (the DCIM folder) to Immich. It never deletes or
// changes anything, here or there. The server is told each file's checksum first, so a photo it
// already has isn't stored twice.
package org.superawesomemagical.flip.photos

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.FileNotFoundException
import kotlin.concurrent.thread

class Shot(val key: String, val uri: Uri, val name: String, val size: Long, val taken: Long)

class Uploads(private val context: Context) {
    private val prefs = context.getSharedPreferences("uploads", Context.MODE_PRIVATE)

    var automatic: Boolean
        get() = prefs.getBoolean("automatic", false)
        set(on) { prefs.edit().putBoolean("automatic", on).apply(); UploadJob.plan(context, on) }

    fun forget() { automatic = false; prefs.edit().clear().apply() }

    /** The camera's photos and videos not sent yet, oldest first. */
    fun waiting(): List<Shot> {
        val sent = prefs.getStringSet("sent", emptySet())!!
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val c = MediaStore.Files.FileColumns._ID
        val columns = arrayOf(c, MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN, MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.Files.FileColumns.MEDIA_TYPE)
        val out = mutableListOf<Shot>()
        context.contentResolver.query(files, columns,
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE},${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO})" +
                " AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE 'DCIM/%'", null, "${MediaStore.MediaColumns.DATE_MODIFIED} ASC")?.use { q ->
            while (q.moveToNext()) {
                val id = q.getLong(0); val volume = q.getString(1); val modified = q.getLong(5) * 1000
                val key = "$volume/$id/${q.getLong(3)}"
                if (key in sent || q.getLong(3) <= 0) continue
                val base = if (q.getInt(6) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) MediaStore.Video.Media.getContentUri(volume)
                    else MediaStore.Images.Media.getContentUri(volume)
                out += Shot(key, ContentUris.withAppendedId(base, id), q.getString(2) ?: "photo", q.getLong(3), q.getLong(4).takeIf { it > 0 } ?: modified)
            }
        }
        return out
    }

    /** Sends them one by one; [each] hears how many are done. Returns how many were new to the server. */
    fun send(immich: Immich, stop: () -> Boolean, each: (done: Int, of: Int) -> Unit = { _, _ -> }): Int = synchronized(lock) {
        val list = waiting()
        var fresh = 0
        list.forEachIndexed { i, shot ->
            if (stop()) return fresh
            each(i, list.size)
            try {
                val open = { context.contentResolver.openInputStream(shot.uri) ?: throw FileNotFoundException() }
                val sha1 = open().use(Immich::sha1)
                if (immich.upload(shot.name, shot.taken, shot.size, sha1, open, stop)) fresh++
                prefs.edit().putStringSet("sent", prefs.getStringSet("sent", emptySet())!! + shot.key).apply()
            } catch (e: FileNotFoundException) { /* deleted meanwhile */ }
        }
        each(list.size, list.size)
        fresh
    }

    private companion object { val lock = Any() }
}

/** Every few hours on Wi-Fi, if it's turned on. */
class UploadJob : JobService() {
    @Volatile private var stopped = false

    override fun onStartJob(params: JobParameters): Boolean {
        val immich = Immich(this)
        if (!immich.signedIn) return false
        thread {
            val again = try { Uploads(this).send(immich, { stopped }); false } catch (e: Exception) { true }
            if (!stopped) jobFinished(params, again)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean { stopped = true; return true }

    companion object {
        fun plan(context: Context, on: Boolean) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (!on) { jobs.cancel(1); return }
            jobs.schedule(JobInfo.Builder(1, ComponentName(context, UploadJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setRequiresBatteryNotLow(true)
                .setPeriodic(3 * 60 * 60 * 1000L).setPersisted(true).build())
        }
    }
}
