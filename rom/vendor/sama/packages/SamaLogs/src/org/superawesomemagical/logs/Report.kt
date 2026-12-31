// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.logs

import android.app.ApplicationErrorReport
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.DropBoxManager
import java.text.DateFormat
import java.util.Date

/** One crash or freeze. [details] is the technical text, without the header [text] adds. */
class Report(
    val packageName: String?,
    val process: String,
    val time: Long,
    val anr: Boolean,
    private val details: String,
) {
    val cause: Cause get() = Explain.cause(details, anr)

    fun appName(ctx: Context): String {
        val pm = ctx.packageManager
        return packageName?.let {
            try {
                pm.getApplicationInfo(it, PackageManager.MATCH_ANY_USER).loadLabel(pm).toString()
            } catch (e: PackageManager.NameNotFoundException) {
                null
            }
        } ?: packageName ?: process
    }

    /** What gets copied, shared and saved. */
    fun text(ctx: Context): String = buildString {
        append(if (anr) "App not responding: " else "App crash: ").append(appName(ctx)).append('\n')
        packageName?.let { pkg ->
            append("Package: ").append(pkg)
            try {
                val info = ctx.packageManager.getPackageInfo(pkg, PackageManager.MATCH_ANY_USER)
                append(' ').append(info.versionName).append(" (").append(info.longVersionCode).append(')')
            } catch (e: PackageManager.NameNotFoundException) {
                // Uninstalled since.
            }
            append('\n')
        }
        append("Process: ").append(process).append('\n')
        append("Time: ").append(DateFormat.getDateTimeInstance().format(Date(time))).append('\n')
        append("System: Android ").append(Build.VERSION.RELEASE).append(", ")
            .append(Build.DISPLAY).append(", ").append(Build.MODEL).append("\n\n")
        append(details.trim()).append('\n')
    }

    companion object {
        private const val MAX_BYTES = 512 * 1024
        private const val MAX_RECENT = 50

        private val tags = mapOf(
            "data_app_crash" to false, "system_app_crash" to false,
            "data_app_native_crash" to false, "system_app_native_crash" to false,
            "data_app_anr" to true, "system_app_anr" to true,
            "system_server_crash" to false,
        )

        fun from(r: ApplicationErrorReport): Report {
            val anr = r.type == ApplicationErrorReport.TYPE_ANR
            val details = if (anr) {
                listOfNotNull(r.anrInfo?.activity, r.anrInfo?.cause, r.anrInfo?.info).joinToString("\n")
            } else {
                r.crashInfo?.stackTrace ?: r.crashInfo?.exceptionMessage ?: ""
            }
            return Report(r.packageName, r.processName ?: r.packageName ?: "?", r.time, anr, details)
        }

        /** Earlier problems Android kept, newest first. */
        fun recent(ctx: Context): List<Report> {
            val box = ctx.getSystemService(DropBoxManager::class.java) ?: return emptyList()
            val found = ArrayList<Report>()
            for ((tag, anr) in tags) {
                var after = 0L
                while (true) {
                    val entry = box.getNextEntry(tag, after) ?: break
                    entry.use {
                        after = it.timeMillis
                        it.getText(MAX_BYTES)?.let { text -> found.add(parse(text, it.timeMillis, anr)) }
                    }
                }
            }
            return found.sortedByDescending { it.time }.take(MAX_RECENT)
        }

        /** Android's own format: "Name: value" lines, an empty line, then the details. */
        private fun parse(text: String, time: Long, anr: Boolean): Report {
            val header = HashMap<String, String>()
            for (line in text.lineSequence()) {
                if (line.isBlank()) break
                val colon = line.indexOf(": ")
                if (colon > 0) header.putIfAbsent(line.substring(0, colon), line.substring(colon + 2))
            }
            val body = text.indexOf("\n\n").let { if (it >= 0) text.substring(it + 2) else text }
            // "Package: org.example v12 (1.2)"
            val pkg = header["Package"]?.substringBefore(' ')
            return Report(pkg, header["Process"] ?: pkg ?: "?", time, anr, body)
        }
    }
}
