// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Copying out a report or log. Always something the person chose. */
object Sharing {
    fun fileName(what: String): String =
        what + SimpleDateFormat("-yyyyMMdd-HHmmss", Locale.ROOT).format(Date()) + ".txt"

    /** Shares as a file: a log is too long to share as text. */
    fun share(ctx: Context, name: String, text: String) {
        val dir = File(ctx.cacheDir, "shared")
        // Only the latest one is kept.
        dir.deleteRecursively()
        dir.mkdirs()
        val file = File(dir, name)
        try {
            file.writeText(text)
        } catch (e: IOException) {
            Toast.makeText(ctx, R.string.save_failed, Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "org.superawesomemagical.logs.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(name, uri)
        ctx.startActivity(Intent.createChooser(send, null))
    }

    fun save(ctx: Context, to: Uri, text: String) {
        val ok = try {
            ctx.contentResolver.openOutputStream(to, "wt")?.use { it.write(text.toByteArray()) } != null
        } catch (e: IOException) {
            false
        }
        Toast.makeText(ctx, if (ok) R.string.saved else R.string.save_failed, Toast.LENGTH_LONG).show()
    }
}
