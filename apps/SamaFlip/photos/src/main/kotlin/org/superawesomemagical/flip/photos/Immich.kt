// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The parts of Immich's API SAM Photos uses (api.immich.app). Written from its public API
// description; no Immich code is in here (Immich is AGPL). Versions 2 to 4 differ a little in how
// they page and what an upload must carry, so both ways are sent.
package org.superawesomemagical.flip.photos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.superawesomemagical.flip.link.Http
import org.superawesomemagical.flip.link.HttpError
import org.superawesomemagical.flip.link.Secrets
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.Instant

class Photo(val id: String, val name: String, val video: Boolean, val taken: String)
class Album(val id: String, val name: String, val count: Int)

/** Some photos, and how to ask for the next ones (null at the end). */
class Page(val photos: List<Photo>, val next: JSONObject?)

class Immich(context: Context) {
    private val secrets = Secrets(context.applicationContext)
    val server: String get() = secrets["server"].orEmpty()
    val signedIn get() = secrets["server"] != null
    val headers: Map<String, String> by lazy {
        secrets["key"]?.let { mapOf("x-api-key" to it) } ?: mapOf("Authorization" to "Bearer ${secrets["token"].orEmpty()}")
    }

    /** [what]: which photos, as search words for the server ({} is all of them, newest first). */
    fun photos(what: JSONObject, next: JSONObject?): Page {
        val body = JSONObject(what.toString()).put("size", PAGE).put("withExif", false)
        next?.keys()?.forEach { body.put(it, next.get(it)) }
        val found = Http.post("$server/api/search/metadata", body, headers).json().getJSONObject("assets")
        return Page(found.getJSONArray("items").objects().filter { it.optString("type") in setOf("IMAGE", "VIDEO") }.map(::photo), nextPage(found))
    }

    fun albums(): List<Album> = Http.get("$server/api/albums", headers).array().objects()
        .map { Album(it.getString("id"), it.optString("albumName"), it.optInt("assetCount")) }.sortedBy { it.name.lowercase() }

    /** A picture: "thumbnail" (small) or "preview" (fills the screen). */
    fun picture(id: String, size: String): ByteArray = Http.get("$server/api/assets/$id/thumbnail?size=$size", headers).bytes

    fun video(id: String) = "$server/api/assets/$id/video/playback"

    /** Sends one file. True if it's new there, false if the server already had it. */
    fun upload(name: String, taken: Long, size: Long, sha1: ByteArray, open: () -> InputStream, stop: () -> Boolean): Boolean {
        val edge = "sama" + sha1.take(8).joinToString("") { "%02x".format(it) }
        val at = Instant.ofEpochMilli(taken).toString()
        val safe = name.filter { it >= ' ' && it != '"' && it != '\\' }
        val start = listOf("deviceAssetId" to "$safe-$size", "deviceId" to "sama-flip", "fileCreatedAt" to at, "fileModifiedAt" to at, "filename" to safe)
            .joinToString("") { (k, v) -> "--$edge\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n" } +
            "--$edge\r\nContent-Disposition: form-data; name=\"assetData\"; filename=\"$safe\"\r\nContent-Type: application/octet-stream\r\n\r\n"
        val head = start.toByteArray(); val tail = "\r\n--$edge--\r\n".toByteArray()
        val c = Http.open("POST", "$server/api/assets", headers + ("x-immich-checksum" to sha1.joinToString("") { "%02x".format(it) }))
        try {
            c.doOutput = true
            c.readTimeout = 120_000
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$edge")
            c.setFixedLengthStreamingMode(head.size + size + tail.size)
            c.outputStream.use { out ->
                out.write(head)
                open().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var left = size
                    while (left > 0) {
                        if (stop()) throw IOException("Stopped.")
                        val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                        if (n < 0) throw IOException("The file changed while it was being sent.")
                        out.write(buf, 0, n); left -= n
                    }
                }
                out.write(tail)
            }
            return Http.finish(c).json().optString("status") != "duplicate"
        } catch (e: IOException) {
            c.disconnect(); throw e
        }
    }

    fun signOut() {
        // A password sign-in ends on the server too; a key stays until you delete it in Immich.
        try { if (secrets["token"] != null) Http.post("$server/api/auth/logout", JSONObject(), headers) } catch (e: IOException) { }
        secrets.clear()
    }

    companion object {
        const val PORT = 2283
        const val PAGE = 90 // ten screens of nine

        /** What an API key needs, as Immich's own page lists them. */
        val PERMISSIONS = listOf("asset.read", "asset.view", "asset.upload", "album.read")

        fun saveKey(context: Context, server: String, key: String) {
            try { Http.post("$server/api/search/metadata", JSONObject().put("size", 1), mapOf("x-api-key" to key)) }
            catch (e: HttpError) { throw if (e.code == 403) HttpError(403, "The key works, but it may not read photos. It needs: ${PERMISSIONS.joinToString()}") else e }
            Secrets(context).run { clear(); this["key"] = key; this["server"] = server }
        }

        fun savePassword(context: Context, server: String, email: String, password: String) {
            val r = Http.post("$server/api/auth/login", JSONObject().put("email", email).put("password", password)).json()
            Secrets(context).run { clear(); this["token"] = r.getString("accessToken"); this["server"] = server }
        }

        /** Version 4 pages with a cursor, older ones with a page number. */
        fun nextPage(found: JSONObject): JSONObject? {
            fun text(key: String) = if (found.isNull(key)) null else found.optString(key).takeIf { it.isNotEmpty() }
            return text("nextCursor")?.let { JSONObject().put("cursor", it) } ?: text("nextPage")?.toIntOrNull()?.let { JSONObject().put("page", it) }
        }

        fun photo(o: JSONObject) = Photo(o.getString("id"), o.optString("originalFileName"), o.optString("type") == "VIDEO", o.optString("localDateTime"))

        fun sha1(input: InputStream): ByteArray = MessageDigest.getInstance("SHA-1").run {
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; update(buf, 0, n) }
            digest()
        }
    }
}

internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
