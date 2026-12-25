package com.example.playnitecompanion.data

import java.net.URI

/** Helpers for turning user-entered server addresses into a consistent base URL. */
object ServerUrl {
    const val DEFAULT = "http://192.168.1.222:9999"

    /**
     * Returns a normalized base URL (`scheme://host[:port][/path]`, no trailing slash),
     * or null when the input is blank or not a usable HTTP(S) address.
     */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.contains("://")) trimmed else "http://$trimmed"
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            if (uri.rawQuery != null || uri.rawFragment != null) return null
            val port = if (uri.port == -1) "" else ":${uri.port}"
            val path = uri.rawPath.orEmpty().trimEnd('/')
            "$scheme://${host.lowercase()}$port$path"
        } catch (_: Exception) {
            null
        }
    }
}
