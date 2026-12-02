package com.mylab.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds a logo for an app. Must be called off the main thread.
 *
 * Order tried:
 *  1. A direct image link, if the GitHub field points at one.
 *  2. Logo/icon image files found in the GitHub repo's file tree.
 *  3. The GitHub owner's avatar (for most projects this is the project logo).
 *  4. An icon from the icon library whose name matches the app name.
 *  5. The app's own website icon (apple-touch-icon / favicon).
 * Without a GitHub link, the icon library is tried first.
 */
object IconFetcher {
    private const val UA = "MyLab-Android"
    private val IMAGE_EXT = listOf(".png", ".jpg", ".jpeg", ".webp", ".ico")
    private val EXCLUDED_DIRS = setOf(
        "node_modules", "test", "tests", "__tests__", "fixtures", "testdata", "screenshots",
        "vendor", "third_party", "thirdparty", "examples", "example", "translations", "i18n",
        "locales", "flags", "emoji", "emojis", "demo",
    )
    private val PENALTY_WORDS = listOf(
        "banner", "wordmark", "horizontal", "text", "dark", "black", "white", "mono",
        "outline", "grey", "gray", "social", "preview", "screenshot", "enterprise",
    )

    fun fetch(githubUrl: String, appUrl: String, appName: String = ""): Bitmap? {
        val gh = githubUrl.trim()
        if (gh.isNotEmpty()) {
            for (u in githubCandidates(gh)) download(u)?.let { return it }
        }
        if (appName.isNotBlank()) {
            IconLibrary.exactMatch(appName)?.let { name ->
                download(IconLibrary.imageUrl(name))?.let { return it }
            }
            IconLibrary.selfhstUrl(appName)?.let { url -> download(url)?.let { return it } }
        }
        if (appUrl.isNotBlank()) {
            for (u in faviconCandidates(appUrl)) download(u)?.let { return it }
        }
        return null
    }

    fun save(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun githubCandidates(input: String): List<String> {
        val s = if (input.startsWith("http://") || input.startsWith("https://")) input else "https://$input"
        val uri = Uri.parse(s)
        val host = uri.host?.lowercase() ?: return emptyList()
        val path = uri.path ?: ""
        val lowerPath = path.lowercase()

        if (IMAGE_EXT.any { lowerPath.endsWith(it) }) {
            if ((host == "github.com" || host == "www.github.com") && path.contains("/blob/")) {
                return listOf("https://raw.githubusercontent.com" + path.replaceFirst("/blob/", "/"))
            }
            return listOf(s)
        }
        if (host != "github.com" && host != "www.github.com") return emptyList()

        val seg = uri.pathSegments
        if (seg.isEmpty()) return emptyList()
        val owner = seg[0]
        val avatar = "https://github.com/$owner.png?size=256"
        if (seg.size < 2) return listOf(avatar)
        val repo = seg[1].removeSuffix(".git")

        val scored = repoImages(owner, repo)
        val strong = scored.filter { it.first >= 30 }.take(5)
        val weak = scored.filter { it.first < 30 }.take(3)
        return (strong.map { it.second } + avatar + weak.map { it.second }).distinct()
    }

    /** Lists the repo's files through the GitHub API and ranks likely logo images. */
    private fun repoImages(owner: String, repo: String): List<Pair<Int, String>> {
        val json = getText(
            "https://api.github.com/repos/$owner/$repo/git/trees/HEAD?recursive=1",
            15_000_000,
            "application/vnd.github+json"
        ) ?: return emptyList()
        val tree = try {
            JSONObject(json).getJSONArray("tree")
        } catch (_: Exception) {
            return emptyList()
        }
        val out = mutableListOf<Pair<Int, String>>()
        for (i in 0 until tree.length()) {
            val o = tree.optJSONObject(i) ?: continue
            if (o.optString("type") != "blob") continue
            val p = o.optString("path")
            val score = score(p)
            if (score > 0) {
                val encoded = p.split('/').joinToString("/") { Uri.encode(it) }
                out += score to "https://raw.githubusercontent.com/$owner/$repo/HEAD/$encoded"
            }
        }
        return out.sortedByDescending { it.first }
    }

    private fun score(path: String): Int {
        val lower = path.lowercase()
        val name = lower.substringAfterLast('/')
        if (IMAGE_EXT.none { name.endsWith(it) }) return 0
        val dirs = lower.split('/').dropLast(1)
        if (dirs.any { it in EXCLUDED_DIRS }) return 0

        var s = when {
            name.startsWith("logo") -> 60
            name.contains("logo") -> 40
            name.startsWith("apple-touch-icon") -> 45
            name.startsWith("icon") -> 35
            name.startsWith("favicon") -> 15
            name.contains("icon") -> 20
            dirs.any { it.contains("logo") || it.contains("brand") } -> 25
            else -> return 0
        }
        PENALTY_WORDS.forEach { if (name.contains(it)) s -= 10 }
        if (name.contains("512") || name.contains("256")) s += 5
        s -= dirs.size * 4
        return maxOf(s, 1)
    }

    /** Looks for <link rel="icon"> tags on the app's page, then common icon paths. */
    private fun faviconCandidates(appUrl: String): List<String> {
        val out = mutableListOf<String>()
        val base = try {
            URL(appUrl)
        } catch (_: Exception) {
            return out
        }
        getText(appUrl, 2_000_000)?.let { html ->
            val linkTag = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
            val relIcon = Regex("rel\\s*=\\s*[\"']?[^\"'>]*icon", RegexOption.IGNORE_CASE)
            val hrefAttr = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            linkTag.findAll(html).map { it.value }
                .filter { relIcon.containsMatchIn(it) }
                .mapNotNull { tag ->
                    val href = hrefAttr.find(tag)?.groupValues?.get(1)?.replace("&amp;", "&")
                    href?.let { tag.contains("apple-touch-icon", ignoreCase = true) to it }
                }
                .filter {
                    !it.second.startsWith("data:") &&
                        !it.second.lowercase().substringBefore('?').endsWith(".svg")
                }
                .sortedByDescending { it.first }
                .forEach { (_, href) ->
                    try {
                        out += URL(base, href).toString()
                    } catch (_: Exception) {
                    }
                }
        }
        val origin = "${base.protocol}://${base.authority}"
        out += listOf("$origin/apple-touch-icon.png", "$origin/favicon.png", "$origin/favicon.ico")
        return out.distinct()
    }

    fun download(url: String): Bitmap? = try {
        open(url)?.let { c ->
            val bytes = c.inputStream.use { it.readLimited(5_000_000) }
            c.disconnect()
            bytes?.let { decode(it) }
        }
    } catch (_: Exception) {
        null
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        if (b.width < 32 || b.height < 32) return null
        val ratio = b.width.toFloat() / b.height
        if (ratio < 0.5f || ratio > 2f) return null
        val max = maxOf(b.width, b.height)
        if (max <= 256) return b
        val f = 256f / max
        return Bitmap.createScaledBitmap(
            b,
            (b.width * f).toInt().coerceAtLeast(1),
            (b.height * f).toInt().coerceAtLeast(1),
            true
        )
    }

    fun getText(url: String, limit: Int, accept: String? = null): String? = try {
        open(url, accept)?.let { c ->
            val bytes = c.inputStream.use { it.readLimited(limit) }
            c.disconnect()
            bytes?.toString(Charsets.UTF_8)
        }
    } catch (_: Exception) {
        null
    }

    /** Opens a URL, following up to 5 redirects (including http -> https). */
    private fun open(start: String, accept: String? = null): HttpURLConnection? {
        var current = start
        repeat(5) {
            val c = URL(current).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 10000
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", UA)
            if (accept != null) c.setRequestProperty("Accept", accept)
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc == null) return null
                current = URL(URL(current), loc).toString()
                return@repeat
            }
            if (code == 200) return c
            c.disconnect()
            return null
        }
        return null
    }

    private fun InputStream.readLimited(max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = read(buf)
            if (n < 0) break
            total += n
            if (total > max) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
