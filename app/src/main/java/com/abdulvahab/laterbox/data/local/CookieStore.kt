package com.abdulvahab.laterbox.data.local

import android.content.Context
import android.webkit.CookieManager
import java.io.File

/**
 * Stores and manages Netscape-format cookies inside app-private storage so yt-dlp
 * can authenticate against the user's YouTube Watch Later playlist without touching
 * external storage or third-party servers.
 */
object CookieStore {
    private const val COOKIE_FILE_NAME = "youtube_cookies.txt"

    fun cookieFile(context: Context): File = File(context.filesDir, COOKIE_FILE_NAME)

    fun hasCookies(context: Context): Boolean {
        val file = cookieFile(context)
        if (!file.exists() || file.length() < 32L) return false
        val text = runCatching { file.readText() }.getOrDefault("")
        return hasAuthCookies(text)
    }

    /**
     * Checks whether a Netscape cookies.txt string contains core YouTube/Google session cookies.
     */
    fun hasAuthCookies(netscapeContent: String): Boolean {
        val markers = listOf("SAPISID", "SID", "HSID", "SSID", "__Secure-1PSID", "__Secure-3PSID")
        return markers.any { marker ->
            netscapeContent.contains("\t$marker\t")
        }
    }

    /**
     * Captures cookies from Android's WebView CookieManager across YouTube and Google domains
     * and writes them in standard Netscape cookies.txt format for yt-dlp.
     */
    fun exportFromWebView(context: Context): Result<Int> = runCatching {
        val manager = CookieManager.getInstance()
        manager.flush()

        val domainUrls = listOf(
            "https://www.youtube.com" to ".youtube.com",
            "https://m.youtube.com" to ".youtube.com",
            "https://youtube.com" to ".youtube.com",
            "https://accounts.google.com" to ".google.com",
            "https://www.google.com" to ".google.com"
        )

        val entries = linkedMapOf<String, NetscapeCookie>()
        for ((url, domain) in domainUrls) {
            val header = manager.getCookie(url).orEmpty()
            if (header.isBlank()) continue
            parseCookieHeader(header, domain).forEach { cookie ->
                entries["${cookie.domain}|${cookie.name}"] = cookie
            }
        }

        val content = buildNetscapeFile(entries.values.toList())
        if (!hasAuthCookies(content)) {
            error("No YouTube sign-in session found yet. Please finish signing in first.")
        }

        val target = cookieFile(context)
        target.writeText(content)
        entries.size
    }

    fun importNetscapeContent(context: Context, rawText: String): Result<Int> = runCatching {
        val lines = rawText.lines().filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
        val looksValid = lines.any { it.split('\t').size >= 7 }
        if (!looksValid) {
            error("This file doesn't look like a valid Netscape cookies.txt file.")
        }
        val normalized = if (rawText.startsWith("# Netscape HTTP Cookie File")) {
            rawText
        } else {
            "# Netscape HTTP Cookie File\n\n$rawText"
        }
        cookieFile(context).writeText(normalized)
        lines.size
    }

    fun clearCookies(context: Context) {
        val file = cookieFile(context)
        if (file.exists()) {
            file.delete()
        }
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    data class NetscapeCookie(
        val domain: String,
        val includeSubdomains: Boolean,
        val path: String,
        val secure: Boolean,
        val expires: Long,
        val name: String,
        val value: String
    )

    internal fun parseCookieHeader(header: String, domain: String): List<NetscapeCookie> {
        val expires = (System.currentTimeMillis() / 1000L) + 180L * 24L * 3600L
        return header.split(';')
            .mapNotNull { part ->
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0) return@mapNotNull null
                val name = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (name.isBlank()) return@mapNotNull null
                val secure = name.startsWith("__Secure-") || name.startsWith("__Host-") || name.contains("SAPISID")
                NetscapeCookie(
                    domain = domain,
                    includeSubdomains = domain.startsWith("."),
                    path = "/",
                    secure = secure,
                    expires = expires,
                    name = name,
                    value = value
                )
            }
    }

    internal fun buildNetscapeFile(cookies: List<NetscapeCookie>): String {
        val sb = StringBuilder()
        sb.appendLine("# Netscape HTTP Cookie File")
        sb.appendLine("# Generated locally by LaterBox")
        sb.appendLine()
        for (c in cookies) {
            sb.append(c.domain).append('\t')
                .append(if (c.includeSubdomains) "TRUE" else "FALSE").append('\t')
                .append(c.path).append('\t')
                .append(if (c.secure) "TRUE" else "FALSE").append('\t')
                .append(c.expires).append('\t')
                .append(c.name).append('\t')
                .append(c.value).append('\n')
        }
        return sb.toString()
    }
}
