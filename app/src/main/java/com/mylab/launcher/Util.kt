package com.mylab.launcher

import android.content.Context
import android.net.Uri
import android.widget.Toast

object Util {
    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val ipRegex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    /**
     * Adds a scheme if the user left it out. Home-network style addresses
     * (IPs, localhost, *.local, *.lan, bare hostnames) get http://, everything else https://.
     */
    fun normalizeUrl(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty() || schemeRegex.containsMatchIn(s)) return s
        val host = s.substringBefore('/').substringBefore(':').lowercase()
        val local = host == "localhost" || ipRegex.matches(host) ||
            host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home") ||
            !host.contains('.')
        return (if (local) "http://" else "https://") + s
    }

    fun isValidUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrEmpty()
    }
}

fun Context.toast(resId: Int) = Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
