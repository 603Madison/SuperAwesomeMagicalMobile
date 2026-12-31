// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// One photo on the whole screen. Left and right go to the ones beside it, OK zooms in (the D-pad then
// looks around) or plays a video, and the left soft key saves a copy to this phone.
package org.superawesomemagical.flip.photos

import android.app.Activity
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.Sam
import org.superawesomemagical.flip.ui.TclMenuBar
import org.superawesomemagical.flip.ui.softKeyBar

class ViewActivity : Activity() {
    private lateinit var sam: Sam
    private lateinit var immich: Immich
    private lateinit var work: Work
    private lateinit var picture: ImageView
    private lateinit var words: TextView
    private lateinit var stage: FrameLayout
    private lateinit var bar: LinearLayout
    private var video: VideoView? = null
    private var bytes: ByteArray? = null
    private var zoomed = false
    private var panX = 0f
    private var panY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sam = Sam(this)
        immich = Immich(this)
        work = Work(this, threads = 2)
        window.statusBarColor = 0xFF000000.toInt()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        picture = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        words = sam.text(14f).apply { gravity = Gravity.CENTER; setPadding(sam.dp(12), sam.dp(4), sam.dp(12), sam.dp(4)); setBackgroundColor(0xA0000000.toInt()) }
        stage = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            addView(picture, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(words, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        }
        bar = LinearLayout(this)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(stage, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        // Android may have closed the app in the background and only bring this screen back.
        if (Looking.photos.isEmpty()) finish() else show()
    }

    override fun onDestroy() { super.onDestroy(); endVideo(); work.close(); Looking.stopped() }

    /** What the keys do right now. A video can't be saved here, so its left key says nothing. */
    private fun keys() {
        val p = Looking.photos.getOrNull(Looking.at) ?: return
        val left = if (p.video) "" else "Save"
        val center = if (p.video) { if (video?.isPlaying == true) "Pause" else "Play" } else if (zoomed) "Whole" else "Zoom"
        if (TclMenuBar.label(this, left, center, "Back")) { bar.visibility = View.GONE; return }
        bar.removeAllViews()
        bar.addView(softKeyBar(sam, left, center, "Back"), LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun show() {
        endVideo()
        zoomed = false
        bytes = null
        val p = Looking.photos[Looking.at]
        keys()
        picture.setImageDrawable(null)
        words.text = "Loading…"
        work.run({ immich.picture(p.id, "preview").let { it to GridActivity.decode(it, 640, 640) } },
            failed = { if (p === Looking.photos[Looking.at]) words.text = Http.words(it) }) { (raw, b) ->
            if (p !== Looking.photos.getOrNull(Looking.at)) return@run
            bytes = raw
            picture.contentDescription = "Photo from ${GridActivity.date(p)}"
            picture.scaleType = ImageView.ScaleType.FIT_CENTER
            picture.setImageBitmap(b)
            words.text = GridActivity.date(p) + if (p.video) " · OK plays it" else ""
        }
        if (Looking.at + 3 >= Looking.photos.size) Looking.load(work, immich, {}) {}
    }

    private fun go(by: Int) {
        val to = Looking.at + by
        if (to in Looking.photos.indices) { Looking.at = to; show() }
    }

    private fun zoom(on: Boolean) {
        val b = (picture.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return
        zoomed = on
        keys()
        words.visibility = if (on) View.GONE else View.VISIBLE
        if (!on) { picture.scaleType = ImageView.ScaleType.FIT_CENTER; return }
        panX = .5f; panY = .5f
        place(b)
    }

    private fun place(b: Bitmap) {
        // Twice as big as when it fits, but never past the edges.
        val s = 2.2f * minOf(picture.width / b.width.toFloat(), picture.height / b.height.toFloat())
        val spareX = picture.width - b.width * s; val spareY = picture.height - b.height * s
        picture.scaleType = ImageView.ScaleType.MATRIX
        picture.imageMatrix = Matrix().apply {
            setScale(s, s)
            postTranslate(spareX * if (spareX < 0) panX else .5f, spareY * if (spareY < 0) panY else .5f)
        }
    }

    private fun look(dx: Float, dy: Float) {
        panX = (panX + dx).coerceIn(0f, 1f); panY = (panY + dy).coerceIn(0f, 1f)
        (picture.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let(::place)
    }

    private fun play() {
        video?.let { if (it.isPlaying) it.pause() else it.start(); keys(); return }
        words.text = "Loading the video…"
        video = VideoView(this).apply {
            isFocusable = false
            setOnPreparedListener { words.visibility = View.GONE; start(); keys() }
            setOnCompletionListener { endVideo() }
            setOnErrorListener { _, _, _ -> endVideo(); toast("This phone can't play that video."); true }
            setVideoURI(Uri.parse(immich.video(Looking.photos[Looking.at].id)), immich.headers)
        }
        stage.addView(video, 1, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
    }

    private fun endVideo() {
        video?.let { it.stopPlayback(); stage.removeView(it) }
        video = null
        words.visibility = View.VISIBLE
        Looking.photos.getOrNull(Looking.at)?.let { words.text = GridActivity.date(it) + if (it.video) " · OK plays it" else "" }
        keys()
    }

    /** The screen-sized copy, in Pictures: outside DCIM, so it isn't sent back to the server. */
    private fun save() {
        val p = Looking.photos[Looking.at]
        val raw = bytes ?: return
        if (p.video) return toast("Only photos can be saved here.")
        work.run({
            val row = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, p.name.substringBeforeLast('.').ifBlank { "photo" } + ".jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/SAM Photos")
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), row) ?: throw java.io.IOException("No room to save it.")
            contentResolver.openOutputStream(uri)!!.use { it.write(raw) }
        }, failed = { toast("It couldn't be saved.") }) { toast("Saved in Pictures") }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when {
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> if (video != null) endVideo() else if (zoomed) zoom(false) else finish()
            Keys.isSoftLeft(keyCode) -> save()
            Keys.isOk(keyCode) -> if (Looking.photos[Looking.at].video) play() else zoom(!zoomed)
            zoomed && keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> look(-.25f, 0f)
            zoomed && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> look(.25f, 0f)
            zoomed && keyCode == KeyEvent.KEYCODE_DPAD_UP -> look(0f, -.25f)
            zoomed && keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> look(0f, .25f)
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_UP -> go(-1)
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> go(1)
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }
}
