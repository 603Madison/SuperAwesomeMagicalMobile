// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// Photos nine at a time, laid out like the number keys: 1 opens the top left one, 9 the bottom right.
// The D-pad moves, and goes on to the next nine at the edge. * and # turn a whole page.
package org.superawesomemagical.flip.photos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.util.LruCache
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.Work
import org.superawesomemagical.flip.ui.Keys
import org.superawesomemagical.flip.ui.Sam
import org.superawesomemagical.flip.ui.TclMenuBar
import org.superawesomemagical.flip.ui.softKeyBar

/** Where the keys go in rows of three and pages of nine. */
object Grid {
    const val PAGE = 9

    /** One press of the D-pad: by 1 or 3, either way. */
    fun move(at: Int, by: Int, count: Int): Int {
        val to = at + by
        return when {
            to < 0 -> at
            to < count -> to
            by == 3 && at / 3 < (count - 1) / 3 -> count - 1 // the last row is shorter
            else -> at
        }
    }

    /** The photo under a number key, on the page [at] is on. */
    fun key(at: Int, number: Int, count: Int): Int? = (at / PAGE * PAGE + number - 1).takeIf { it < count }
}

/** The photos being looked at, shared with the full-screen view so it can go on from any of them. */
object Looking {
    var what = JSONObject()
    val photos = ArrayList<Photo>()
    var next: JSONObject? = null
    var at = 0
    private var loading = false

    fun start(what: JSONObject) { this.what = what; photos.clear(); next = JSONObject(); at = 0; loading = false }
    val more get() = next != null

    /** Loads the next ones, if there are any and it isn't at it already. */
    fun load(work: Work, immich: Immich, failed: (Exception) -> Unit, done: () -> Unit) {
        val from = next ?: return
        if (loading) return
        loading = true
        val mine = what
        work.run({ immich.photos(mine, from) }, failed = { loading = false; failed(it) }) {
            if (mine !== what) return@run
            loading = false
            photos += it.photos; next = it.next
            done()
        }
    }

    fun stopped() { loading = false }
}

class GridActivity : Activity() {
    private lateinit var sam: Sam
    private lateinit var immich: Immich
    private lateinit var lists: Work
    private lateinit var pictures: Work
    private lateinit var title: TextView
    private lateinit var grid: GridView
    private var problem: String? = null
    // Small ones, and few: this phone has 1 GB for everything.
    private val cache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) { override fun sizeOf(key: String, b: Bitmap) = b.byteCount }
    private val asked = HashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sam = Sam(this)
        immich = Immich(this)
        lists = Work(this)
        pictures = Work(this, threads = 3)
        window.statusBarColor = sam.p.bg
        Looking.start(JSONObject(intent.getStringExtra("what")!!))
        title = sam.title(intent.getStringExtra("title")!!).apply { setTextColor(sam.p.name); maxLines = 1 }
        grid = GridView(this)
        val bar = softKeyBar(sam, "", "Open", "Back")
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(sam.p.bg)
            addView(title)
            addView(grid, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, sam.dp(30)))
        })
        if (TclMenuBar.label(this, "", "Open", "Back")) bar.visibility = View.GONE
        load()
    }

    override fun onResume() { super.onResume(); asked.clear(); show() }
    override fun onDestroy() { super.onDestroy(); lists.close(); pictures.close(); Looking.stopped() }

    private fun load() = Looking.load(lists, immich, failed = { problem = Http.words(it); show() }) { problem = null; show() }

    private fun show() {
        val n = Looking.photos.size
        val name = intent.getStringExtra("title")
        title.text = if (n == 0) name else "$name · ${date(Looking.photos[Looking.at])}"
        grid.contentDescription = if (n == 0) null else "Photo ${Looking.at + 1}, ${date(Looking.photos[Looking.at])}"
        grid.invalidate()
        // Two pages ahead, so there's rarely a wait.
        if (Looking.more && problem == null && Looking.at + 2 * Grid.PAGE >= n) load()
    }

    private fun move(by: Int) { if (Looking.photos.isEmpty()) return; Looking.at = Grid.move(Looking.at, by, Looking.photos.size); show() }
    private fun turn(by: Int) {
        if (Looking.photos.isEmpty()) return
        Looking.at = ((Looking.at / Grid.PAGE + by) * Grid.PAGE).let { if (it < 0 || it >= Looking.photos.size) Looking.at else it }
        show()
    }

    private fun open(i: Int) { Looking.at = i; startActivity(Intent(this, ViewActivity::class.java)) }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val n = Looking.photos.size
        Keys.rowNumber(keyCode)?.let { k -> if (n > 0) Grid.key(Looking.at, k, n)?.let(::open); return true }
        when {
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> move(-1)
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> move(1)
            keyCode == KeyEvent.KEYCODE_DPAD_UP -> move(-3)
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> move(3)
            Keys.dialChar(keyCode) == '*' -> turn(-1)
            Keys.dialChar(keyCode) == '#' -> turn(1)
            Keys.isOk(keyCode) -> if (n > 0) open(Looking.at) else if (problem != null) { problem = null; load(); show() }
            Keys.isSoftRight(keyCode) || keyCode == KeyEvent.KEYCODE_BACK -> finish()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    private fun picture(p: Photo, px: Int): Bitmap? {
        cache[p.id]?.let { return it }
        if (asked.add(p.id)) pictures.run({ decode(immich.picture(p.id, "thumbnail"), px, px) }) { b ->
            if (b != null) { cache.put(p.id, b); grid.invalidate() }
        }
        return null
    }

    private inner class GridView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val words = sam.text(14f).apply { gravity = android.view.Gravity.CENTER; setPadding(sam.dp(16), 0, sam.dp(16), 0) }

        override fun onDraw(canvas: Canvas) {
            val photos = Looking.photos
            if (photos.isEmpty()) {
                words.text = problem?.let { "$it\n\nOK tries again." } ?: if (Looking.more) "Loading…" else "Nothing here yet."
                words.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
                words.layout(0, 0, width, height)
                words.draw(canvas)
                return
            }
            val gap = sam.dp(6).toFloat()
            val w = (width - gap * 4) / 3; val h = (height - gap * 4) / 3
            val first = Looking.at / Grid.PAGE * Grid.PAGE
            for (i in first until minOf(first + Grid.PAGE, photos.size)) {
                val x = gap + (i - first) % 3 * (w + gap); val y = gap + (i - first) / 3 * (h + gap)
                val box = RectF(x, y, x + w, y + h)
                val b = picture(photos[i], maxOf(w, h).toInt())
                paint.style = Paint.Style.FILL
                if (b == null) { paint.color = sam.p.card; canvas.drawRoundRect(box, gap, gap, paint) } else {
                    // Fill the cell, cutting the longer side.
                    val s = maxOf(w / b.width, h / b.height)
                    val cw = (w / s).toInt(); val ch = (h / s).toInt()
                    val from = Rect((b.width - cw) / 2, (b.height - ch) / 2, (b.width + cw) / 2, (b.height + ch) / 2)
                    canvas.drawBitmap(b, from, box, paint)
                }
                if (photos[i].video) {
                    paint.color = 0xB0000000.toInt()
                    canvas.drawCircle(box.centerX(), box.centerY(), sam.dp(12).toFloat(), paint)
                    paint.color = 0xFFFFFFFF.toInt()
                    val r = sam.dp(6).toFloat()
                    canvas.drawPath(android.graphics.Path().apply {
                        moveTo(box.centerX() - r * .6f, box.centerY() - r); lineTo(box.centerX() + r, box.centerY()); lineTo(box.centerX() - r * .6f, box.centerY() + r); close()
                    }, paint)
                }
                if (i == Looking.at) {
                    // White inside purple: easy to see on any picture.
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = sam.dp(4).toFloat(); paint.color = sam.p.focus; canvas.drawRect(box, paint)
                    paint.strokeWidth = sam.dp(1.5).toFloat(); paint.color = 0xFFFFFFFF.toInt()
                    box.inset(sam.dp(2).toFloat(), sam.dp(2).toFloat()); canvas.drawRect(box, paint)
                }
            }
        }
    }

    companion object {
        /** "2026-12-31T…" as "Dec 31, 2026". */
        fun date(p: Photo): String = try {
            java.time.LocalDate.parse(p.taken.take(10)).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
        } catch (e: Exception) { "" }

        /** No bigger in memory than needed to cover [w] by [h]. */
        fun decode(bytes: ByteArray, w: Int, h: Int): Bitmap? {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            if (o.outWidth <= 0) return null
            var by = 1
            while (o.outWidth / (by * 2) >= w && o.outHeight / (by * 2) >= h) by *= 2
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = by; inPreferredConfig = Bitmap.Config.RGB_565 })
        }
    }
}
