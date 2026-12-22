// Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
//
// The catalog (D85): the apps in the trusted F-Droid repos listed in repos.json.
//
// How a repo is trusted, the same way F-Droid does it (index v2):
//   1. entry.jar must be a validly signed JAR (Android's own JarFile verification),
//   2. signed by the certificate whose SHA-256 is pinned in repos.json,
//   3. entry.json inside it gives the SHA-256 of index-v2.json, which must match.
// Anything else and the repo is skipped (its last verified list is kept). Each APK is checked
// again before installing (Installer.kt).
package org.superawesomemagical.flip.store

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.jar.JarFile

class RepoConfig(val name: String, val address: String, val fingerprint: String)

/** One app's newest version that works on this phone. */
class StoreApp(
    val packageName: String,
    val name: String,
    val summary: String,
    val description: String,
    val license: String,
    val repo: RepoConfig,
    val versionName: String,
    val versionCode: Long,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val signers: List<String>,
    val forKeypads: Boolean,
)

object Catalog {
    @Volatile var apps: List<StoreApp> = emptyList()
        private set
    @Volatile var problems: List<String> = emptyList()
        private set

    private var keypadApps: Set<String> = emptySet()

    fun repos(context: Context): List<RepoConfig> {
        val cfg = JSONObject(context.assets.open("repos.json").bufferedReader().use { it.readText() })
        keypadApps = cfg.optJSONArray("keypadApps").strings().toSet()
        val arr = cfg.getJSONArray("repos")
        return (0 until arr.length()).map { i ->
            arr.getJSONObject(i).let {
                RepoConfig(it.getString("name"), it.getString("address").trimEnd('/'),
                    it.getString("fingerprint").uppercase().replace(":", ""))
            }
        }
    }

    private fun cacheFile(context: Context, repo: RepoConfig) = File(context.filesDir, "catalog/${repo.name}.json")

    /** Loads the last verified lists, without touching the network. */
    fun loadCached(context: Context) {
        val list = mutableListOf<StoreApp>()
        for (repo in repos(context)) {
            val f = cacheFile(context, repo)
            if (f.exists()) runCatching { list += parse(repo, JSONObject(f.readText())) }
        }
        apps = sort(list)
    }

    /** Downloads and verifies every repo. Runs on a background thread. */
    fun refresh(context: Context) {
        val list = mutableListOf<StoreApp>()
        val trouble = mutableListOf<String>()
        for (repo in repos(context)) {
            try {
                val json = fetchVerified(context, repo)
                cacheFile(context, repo).apply { parentFile?.mkdirs(); writeText(json) }
                list += parse(repo, JSONObject(json))
            } catch (e: Exception) {
                trouble += "${repo.name}: ${e.message ?: e.javaClass.simpleName}"
                val f = cacheFile(context, repo)
                if (f.exists()) runCatching { list += parse(repo, JSONObject(f.readText())) }
            }
        }
        apps = sort(list)
        problems = trouble
    }

    private fun sort(list: List<StoreApp>) =
        list.distinctBy { it.packageName }.sortedWith(compareBy<StoreApp> { !it.forKeypads }.thenBy { it.name.lowercase() })

    private fun fetchVerified(context: Context, repo: RepoConfig): String {
        val dir = File(context.cacheDir, "index").apply { mkdirs() }
        val jarFile = File(dir, "${repo.name}-entry.jar")
        download("${repo.address}/entry.jar", jarFile, maxBytes = 1L shl 20)
        val entry = JarFile(jarFile, true).use { jar ->
            val e = jar.getJarEntry("entry.json") ?: throw SecurityException("no entry.json in entry.jar")
            val bytes = jar.getInputStream(e).use { it.readBytes() }  // read fully, then signatures are known
            val certs = e.certificates ?: throw SecurityException("entry.jar isn't signed")
            val fp = sha256(certs.first().encoded)
            if (fp != repo.fingerprint) throw SecurityException("signed by an unexpected key ($fp)")
            JSONObject(String(bytes))
        }
        val index = entry.getJSONObject("index")
        val indexFile = File(dir, "${repo.name}-index-v2.json")
        download(repo.address + index.getString("name"), indexFile, maxBytes = 8L shl 20)
        if (sha256(indexFile.readBytes()).lowercase() != index.getString("sha256").lowercase())
            throw SecurityException("index-v2.json doesn't match its signed checksum")
        return indexFile.readText()
    }

    private fun parse(repo: RepoConfig, index: JSONObject): List<StoreApp> {
        val packages = index.optJSONObject("packages") ?: return emptyList()
        val abis = Build.SUPPORTED_ABIS.toSet()
        val out = mutableListOf<StoreApp>()
        for (pkg in packages.keys()) {
            val p = packages.getJSONObject(pkg)
            val meta = p.optJSONObject("metadata") ?: JSONObject()
            val versions = p.optJSONObject("versions") ?: continue
            // The newest version this phone can run (Android version and processor).
            val best = versions.keys().asSequence().map { versions.getJSONObject(it) }.filter { v ->
                val m = v.getJSONObject("manifest")
                val minSdk = m.optJSONObject("usesSdk")?.optInt("minSdkVersion", 1) ?: 1
                val native = m.optJSONArray("nativecode").strings()
                minSdk <= Build.VERSION.SDK_INT && (native.isEmpty() || native.any { it in abis })
            }.maxByOrNull { it.getJSONObject("manifest").getLong("versionCode") } ?: continue
            val m = best.getJSONObject("manifest")
            val file = best.getJSONObject("file")
            out += StoreApp(
                packageName = pkg,
                name = meta.localized("name").ifEmpty { pkg },
                summary = meta.localized("summary"),
                description = meta.localized("description"),
                license = meta.optString("license"),
                repo = repo,
                versionName = m.optString("versionName"),
                versionCode = m.getLong("versionCode"),
                apkUrl = repo.address + file.getString("name"),
                sha256 = file.getString("sha256").lowercase(),
                size = file.optLong("size"),
                signers = m.optJSONObject("signer")?.optJSONArray("sha256").strings().map { it.lowercase() },
                forKeypads = pkg in keypadApps,
            )
        }
        return out
    }

    /** The installed version code, or null if it isn't installed. */
    fun installedVersion(context: Context, pkg: String): Long? = try {
        context.packageManager.getPackageInfo(pkg, 0).longVersionCode
    } catch (e: PackageManager.NameNotFoundException) { null }

    fun installedName(context: Context, pkg: String): String? = try {
        context.packageManager.getPackageInfo(pkg, 0).versionName
    } catch (e: PackageManager.NameNotFoundException) { null }

    fun download(url: String, to: File, maxBytes: Long, progress: (Long) -> Unit = {}) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            var total = 0L
            conn.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > maxBytes) throw java.io.IOException("too big")
                        out.write(buf, 0, n)
                        progress(total)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02X".format(it) }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }

    /** A localized text field: English if there is one, else the first. */
    private fun JSONObject.localized(key: String): String {
        val o = optJSONObject(key) ?: return optString(key)
        return o.optString("en-US").ifEmpty { o.optString("en") }.ifEmpty {
            o.keys().asSequence().firstOrNull()?.let { o.optString(it) }.orEmpty()
        }
    }
}
