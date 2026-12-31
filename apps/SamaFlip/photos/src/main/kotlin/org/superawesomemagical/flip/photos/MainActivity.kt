// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// SAM Photos' first screen (D126): what to look at, and sending this phone's photos.
package org.superawesomemagical.flip.photos

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Dialogs
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.ListScreen
import org.superawesomemagical.flip.ui.Row
import org.superawesomemagical.flip.ui.Sam

class MainActivity : Activity() {
    private lateinit var immich: Immich
    private lateinit var uploads: Uploads
    private lateinit var work: Work
    private lateinit var screen: ListScreen
    private var waiting: Int? = null
    private var sending: String? = null
    @Volatile private var stop = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uploads = Uploads(this)
        work = Work(this)
    }

    override fun onResume() {
        super.onResume()
        immich = Immich(this)
        screen = ListScreen(this, Sam(this), "SAM Photos", "", "OK", "Exit")
        window.statusBarColor = screen.sam.p.bg
        screen.attach()
        screen.show(rows(), keepPosition = false)
        count()
    }

    override fun onDestroy() { super.onDestroy(); stop = true; work.close() }

    private val allowed get() = checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun count() { if (immich.signedIn && allowed && sending == null) work.run({ uploads.waiting().size }) { waiting = it; screen.update(rows()) } }

    private fun rows(): List<Row> {
        if (!immich.signedIn) return listOf(
            Row("Sign in to Immich", "You can do it on another phone or a computer") { startActivity(Intent(this, SignIn::class.java)) },
            Row("About") { about() },
        )
        val send = when {
            sending != null -> Row("Sending", "$sending. OK stops", number = 4) { stop = true }
            !allowed -> Row("Send this phone's photos", "Needs permission first. Press OK", number = 4) { askStorage() }
            waiting == 0 -> Row("Send this phone's photos", "All sent", number = 4) { toast("Nothing new to send.") }
            else -> Row("Send this phone's photos", waiting?.let { "$it to send" } ?: "", number = 4) { askSend() }
        }
        return listOf(
            Row("Photos", "Newest first", number = 1) { open("Photos", JSONObject().put("order", "desc").put("visibility", "timeline")) },
            Row("Favorites", number = 2) { open("Favorites", JSONObject().put("order", "desc").put("isFavorite", true)) },
            Row("Albums", number = 3) { albums() },
            send,
            Row("Send new ones by itself", if (uploads.automatic) "On, on Wi-Fi only" else "Off", number = 5) {
                if (!allowed && !uploads.automatic) askStorage() else { uploads.automatic = !uploads.automatic; screen.update(rows()) }
            },
            Row("Sign out", immich.server.substringAfter("://")) { signOut() },
            Row("About") { about() },
        )
    }

    private fun open(title: String, what: JSONObject) =
        startActivity(Intent(this, GridActivity::class.java).putExtra("title", title).putExtra("what", what.toString()))

    private fun albums() {
        toast("Looking…")
        work.run({ immich.albums() }, failed = { toast(Http.words(it)) }) { list ->
            if (list.isEmpty()) toast("No albums yet.") else Dialogs.list(this, screen.sam, "Albums", list.mapIndexed { i, a ->
                Row(a.name.ifBlank { "No name" }, if (a.count == 1) "1 photo or video" else "${a.count} photos and videos", number = (i + 1).takeIf { it <= 9 }) { open(a.name, JSONObject().put("order", "desc").put("albumIds", JSONArray(listOf(a.id)))) }
            })
        }
    }

    private fun askSend() {
        val metered = getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
        if (metered) Dialogs.message(this, screen.sam, "Use mobile data?", "This phone isn't on Wi-Fi. Photos and videos can use a lot of data.", yes = "Send", no = "Wait") { send() } else send()
    }

    private fun send() {
        stop = false
        sending = "Starting"
        screen.update(rows())
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        work.run({ uploads.send(immich, { stop }) { done, of -> runOnUiThread { sending = "$done of $of"; if (!isDestroyed) screen.update(rows()) } } },
            failed = { finished(if (stop) "Stopped. The rest can go later." else Http.words(it)) }) {
            finished(if (stop) "Stopped. The rest can go later." else if (it == 0) "Done. The server had them already." else "Done. $it new on the server.")
        }
    }

    private fun finished(said: String) {
        sending = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        toast(said)
        screen.update(rows())
        count()
    }

    // Android's own question can't be answered with keys on this phone; its settings page can.
    private fun askStorage() = Dialogs.message(this, screen.sam, "Allow photos",
        "To send this phone's photos, the app has to be able to read them. On the next page, choose:\n\n1. Permissions\n2. Files and media\n3. Allow\n\nThen press Back until you're here again.",
        yes = "Open", no = "Not now") {
        try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
        catch (e: ActivityNotFoundException) { toast("Look for SAM Photos in the phone's settings, under Apps.") }
    }

    private fun signOut() = Dialogs.message(this, screen.sam, "Sign out?",
        "Photos stay where they are, on this phone and on the server.\n\nIf you signed in with a key, delete the key in Immich too.", yes = "Sign out", no = "Cancel") {
        stop = true
        work.run({ immich.signOut(); uploads.forget() }) { waiting = null; sending = null; onResume() }
    }

    private fun about() = Dialogs.message(this, screen.sam, "SAM Photos",
        "Looks through your own Immich server, and sends it the photos this phone takes.\n\n" +
        "The number keys are laid out like the pictures: 1 is top left, 9 is bottom right.\n\n" +
        "It never deletes anything, here or on the server. It talks only to your server, and isn't made by or connected to Immich.")

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        Keys.rowNumber(keyCode)?.let { if (event.repeatCount > 0 || screen.pickNumber(it)) return true }
        if (!Keys.isSoftRight(keyCode) && keyCode != KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event)
        finish()
        return true
    }
}
