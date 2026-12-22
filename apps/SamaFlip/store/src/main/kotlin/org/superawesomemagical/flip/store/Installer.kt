// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Installing (D85). Before Android sees the APK, it must match the signed catalog three ways:
// size, SHA-256, and the APK's signing certificate (the catalog's "signer"). Android then asks
// the person to confirm (its own screen, which works with the D-pad), and refuses an update
// signed by anyone other than the installed app's developer.
package org.superawesomemagical.flip.store

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

object Installer {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** What's happening with each package, for the screens to show. */
    val status = HashMap<String, String>()
    var onChange: (() -> Unit)? = null

    private fun set(pkg: String, s: String?) = main.post {
        if (s == null) status.remove(pkg) else status[pkg] = s
        onChange?.invoke()
    }

    fun install(activity: Activity, app: StoreApp) {
        val ctx = activity.applicationContext
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(activity, "Allow SAM Store to install apps, then press Back", Toast.LENGTH_LONG).show()
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")))
            return
        }
        if (status.containsKey(app.packageName)) return
        set(app.packageName, "Downloading…")
        io.execute {
            try {
                val apk = File(ctx.cacheDir, "apk").apply { mkdirs() }.let { File(it, "${app.packageName}.apk") }
                var last = -1
                Catalog.download(app.apkUrl, apk, maxBytes = app.size + 1) { got ->
                    val pct = if (app.size > 0) (got * 100 / app.size).toInt() else 0
                    if (pct / 5 != last / 5) { last = pct; set(app.packageName, "Downloading $pct%") }
                }
                set(app.packageName, "Checking…")
                verify(ctx, app, apk)
                set(app.packageName, "Installing…")
                commit(ctx, app, apk)
            } catch (e: Exception) {
                set(app.packageName, null)
                main.post { Toast.makeText(ctx, "${app.name}: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun verify(ctx: Context, app: StoreApp, apk: File) {
        if (apk.length() != app.size) throw SecurityException("download is the wrong size")
        if (Catalog.sha256(apk) != app.sha256) throw SecurityException("download doesn't match the catalog")
        if (app.signers.isNotEmpty()) {
            @Suppress("DEPRECATION")
            val info = ctx.packageManager.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: throw SecurityException("not a valid app")
            val certs = info.signingInfo?.apkContentsSigners ?: throw SecurityException("app isn't signed")
            val ok = certs.any { Catalog.sha256(it.toByteArray()).lowercase() in app.signers }
            if (!ok) throw SecurityException("app is signed by an unexpected key")
            if (info.packageName != app.packageName) throw SecurityException("wrong app in the download")
        }
    }

    private fun commit(ctx: Context, app: StoreApp, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(app.packageName); setSize(apk.length()) }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(ctx, InstallReceiver::class.java).putExtra("pkg", app.packageName)
                .putExtra("name", app.name)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
        apk.delete()
    }

    internal fun finished(ctx: Context, pkg: String, name: String, ok: Boolean, message: String?) {
        set(pkg, null)
        Toast.makeText(ctx, if (ok) "$name is installed" else "$name: ${message ?: "not installed"}",
            Toast.LENGTH_LONG).show()
    }

    internal fun waiting(pkg: String) = set(pkg, "Confirm on the screen")
}

/** Android's answer to an install: ask the person, or the result. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra("pkg").orEmpty()
        val name = intent.getStringExtra("name").orEmpty()
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                Installer.waiting(pkg)
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Installer.finished(context, pkg, name, true, null)
            else -> Installer.finished(context, pkg, name, false,
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        }
    }
}
