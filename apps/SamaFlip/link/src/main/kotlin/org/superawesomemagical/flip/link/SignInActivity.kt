// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The sign-in screen: a QR code and a short address to open on another phone or computer (PairServer),
// and the left soft key to type it here instead. The page is only there while this screen is.
package org.superawesomemagical.flip.link

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.Sam
import org.superawesomemagical.flip.ui.TclMenuBar
import org.superawesomemagical.flip.ui.softKeyBar
import java.net.Inet4Address

abstract class SignInActivity : Activity() {
    protected lateinit var sam: Sam
    protected lateinit var work: Work
    protected var pair: PairServer? = null

    /** The page's answers, from the page's own thread. */
    abstract fun answer(path: String, fields: Map<String, String>): Answer

    /** The left soft key: sign in with this phone's own keys. */
    abstract fun typeHere()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sam = Sam(this)
        work = Work(this)
        window.statusBarColor = sam.p.bg
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onStart() { super.onStart(); open() }

    override fun onStop() { super.onStop(); pair?.close(); pair = null }

    override fun onDestroy() { super.onDestroy(); work.close() }

    private fun open() {
        pair?.close()
        pair = wifiAddress(this)?.let { ip ->
            try {
                PairServer(ip, onGuessing = { runOnUiThread { if (!isFinishing) { toast("Too many wrong tries. Here's a new address."); open() } } },
                    answer = ::answer).also { it.start() }
            } catch (e: java.io.IOException) { null }
        }
        draw()
    }

    private fun draw() {
        val at = pair?.address
        val bar = softKeyBar(sam, "Type it", if (at == null) "Try again" else "", "Back")
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(sam.p.bg)
            addView(sam.title("Sign in").apply { setTextColor(sam.p.name) })
            addView(sam.text(14f).apply {
                text = if (at != null) "On your other phone or a computer, on the same Wi-Fi, scan this or open:"
                    else "The easy way needs Wi-Fi.\n\nConnect this phone to the same Wi-Fi as your other phone or computer, then press OK.\n\n" +
                        "Or press the left soft key to type your sign-in here."
                setPadding(sam.dp(12), 0, sam.dp(12), sam.dp(4))
            })
            if (at != null) {
                addView(sam.text(16f, 600, sam.p.date).apply {
                    text = at.removePrefix("http://"); gravity = Gravity.CENTER; maxLines = 1
                    setAutoSizeTextTypeUniformWithConfiguration(10, 18, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                }, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(24)))
                addView(ImageView(context).apply {
                    setImageBitmap(qr(at)); scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = "QR code with the same address"
                }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { setMargins(0, sam.dp(4), 0, sam.dp(6)) })
            } else addView(android.view.View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        if (TclMenuBar.label(this, "Type it", if (at == null) "Try again" else "", "Back")) bar.visibility = android.view.View.GONE
    }

    /** Signed in: from the page's thread or this one. */
    protected fun signedIn() = runOnUiThread { toast("Signed in"); setResult(RESULT_OK); finish() }

    protected fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    /** The page that asks for one thing or more, sent to [to]. Each field: name, label, input type, what's there now. */
    protected fun form(title: String, intro: String, to: String, fields: List<Field>, button: String, problem: String? = null) =
        Answer.page(PairServer.page(title, (problem?.let { "<p class=bad role=alert>${PairServer.escape(it)}</p>" } ?: "") + intro +
            "<form method=post action=\"${pair!!.address}/$to\">" + fields.joinToString("") {
                "<label for=\"${it.name}\">${PairServer.escape(it.label)}</label><input id=\"${it.name}\" name=\"${it.name}\" type=\"${it.type}\" " +
                    "value=\"${PairServer.escape(it.value)}\" autocapitalize=none autocomplete=off spellcheck=false required>"
            } + "<button>${PairServer.escape(button)}</button></form>"))

    protected class Field(val name: String, val label: String, val type: String = "text", val value: String = "")

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isSoftLeft(keyCode) -> typeHere()
            Keys.isOk(keyCode) && pair == null -> open()
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    companion object {
        /** This phone's own address on Wi-Fi, or null. */
        @Suppress("DEPRECATION")
        fun wifiAddress(context: Context): String? {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            // Every network, not just the active one: a VPN or mobile data may be that.
            return cm.allNetworks.filter { cm.getNetworkCapabilities(it)?.run {
                hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true }
                .flatMap { cm.getLinkProperties(it)?.linkAddresses.orEmpty() }
                .map { it.address }.filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
        }

        /** Black on white, whole pixels per square, so a camera reads it off a small screen. */
        fun qr(text: String): Bitmap {
            val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 3))
            val k = 6
            val px = IntArray(m.width * k * m.height * k) { i ->
                val x = i % (m.width * k) / k; val y = i / (m.width * k) / k
                if (m[x, y]) Color.BLACK else Color.WHITE
            }
            return Bitmap.createBitmap(px, m.width * k, m.height * k, Bitmap.Config.ARGB_8888)
        }
    }
}
