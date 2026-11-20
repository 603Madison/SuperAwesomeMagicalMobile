// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.network

import android.content.Context
import com.wireguard.config.Config
import java.io.File

/**
 * WireGuard profiles: one wg-quick style .conf file per profile in the app's private storage
 * (never backed up). The file name is the profile name and the tunnel name.
 */
object Profiles {
    /** WireGuard's own rule for tunnel names. */
    private val NAME = Regex("[a-zA-Z0-9_=+.-]{1,15}")
    private const val INCLUDED = "IncludedApplications"
    private const val EXCLUDED = "ExcludedApplications"

    enum class AppsMode { ALL, ONLY, EXCEPT }

    fun isValidName(name: String) = NAME.matches(name)

    private fun dir(context: Context) = File(context.filesDir, "profiles").apply { mkdirs() }

    private fun file(context: Context, name: String) = File(dir(context), "$name.conf")

    fun names(context: Context): List<String> =
        dir(context).listFiles { f -> f.name.endsWith(".conf") }
            ?.map { it.name.removeSuffix(".conf") }?.sorted() ?: emptyList()

    fun exists(context: Context, name: String) = isValidName(name) && file(context, name).isFile

    fun text(context: Context, name: String): String? =
        file(context, name).takeIf { isValidName(name) && it.isFile }?.readText()

    fun config(context: Context, name: String): Config? = text(context, name)?.let(::parse)

    fun parse(text: String): Config = Config.parse(text.byteInputStream())

    /**
     * The config to actually run: the saved one, with [VpnExemptions] (Android Auto, the Wi-Fi
     * sign-in app) kept out of the tunnel. The saved file is unchanged.
     */
    fun runningConfig(context: Context, name: String): Config? {
        val text = text(context, name) ?: return null
        val config = parse(text)
        val car = VpnExemptions.installed(context)
        if (car.isEmpty()) return config
        return when (appsMode(config)) {
            // "Only these apps": just make sure a car app isn't one of them (unless it's the only
            // one, since an empty list would mean every app).
            AppsMode.ONLY -> {
                val left = config.getInterface().includedApplications - car.toSet()
                if (left.isEmpty() || left.size == config.getInterface().includedApplications.size)
                    config
                else parse(withApps(text, AppsMode.ONLY, left))
            }
            else -> parse(withApps(text, AppsMode.EXCEPT,
                config.getInterface().excludedApplications + car))
        }
    }

    /** Null if the text is a valid config, otherwise why not, in a few words. */
    fun problem(text: String): String? =
        try {
            parse(text)
            null
        } catch (e: Exception) {
            e.message ?: e.javaClass.simpleName
        }

    fun save(context: Context, name: String, text: String) {
        require(isValidName(name))
        val target = file(context, name)
        val tmp = File(target.path + ".tmp")
        tmp.writeText(text.trimEnd() + "\n")
        tmp.renameTo(target)
    }

    fun delete(context: Context, name: String) {
        if (isValidName(name)) file(context, name).delete()
    }

    fun appsMode(config: Config): AppsMode = when {
        config.getInterface().includedApplications.isNotEmpty() -> AppsMode.ONLY
        config.getInterface().excludedApplications.isNotEmpty() -> AppsMode.EXCEPT
        else -> AppsMode.ALL
    }

    fun apps(config: Config): Set<String> =
        config.getInterface().includedApplications + config.getInterface().excludedApplications

    /**
     * The config text with its app list replaced. WireGuard's Android format keeps it in the
     * [Interface] section as IncludedApplications or ExcludedApplications.
     */
    fun withApps(text: String, mode: AppsMode, apps: Set<String>): String {
        val kept = text.lines().filterNot {
            val key = it.substringBefore('=').trim()
            key.equals(INCLUDED, true) || key.equals(EXCLUDED, true)
        }
        if (mode == AppsMode.ALL || apps.isEmpty()) return kept.joinToString("\n")
        val line = (if (mode == AppsMode.ONLY) INCLUDED else EXCLUDED) +
            " = " + apps.sorted().joinToString(", ")
        val out = mutableListOf<String>()
        for (l in kept) {
            out += l
            if (l.trim().equals("[Interface]", true)) out += line
        }
        return out.joinToString("\n")
    }
}
