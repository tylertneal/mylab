package com.mylab.launcher

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Searchable icons for self-hosted apps from the open-source "dashboard-icons"
 * collection (github.com/homarr-labs/dashboard-icons), served from the jsDelivr CDN.
 * The list of names is cached on the phone for a week. Call off the main thread.
 */
object IconLibrary {
    private const val REPO = "homarr-labs/dashboard-icons"
    private const val CDN = "https://cdn.jsdelivr.net/gh/$REPO"
    private const val CACHE_MS = 7L * 24 * 60 * 60 * 1000

    private lateinit var cacheFile: File

    /** Icon name -> file format ("png", or "webp" when there's no png). */
    @Volatile private var icons: Map<String, String>? = null

    data class Repo(val fullName: String, val avatarUrl: String, val stars: Int)

    fun init(context: Context) {
        cacheFile = File(context.filesDir, "icon_index_v2.txt")
    }

    fun imageUrl(name: String): String {
        val ext = icons?.get(name) ?: "png"
        return "$CDN/$ext/${Uri.encode(name)}.$ext"
    }

    @Synchronized
    private fun allIcons(): Map<String, String> {
        icons?.let { return it }
        val cached = if (cacheFile.exists()) parse(cacheFile.readLines()) else emptyMap()
        if (cached.isNotEmpty() && System.currentTimeMillis() - cacheFile.lastModified() < CACHE_MS) {
            icons = cached
            return cached
        }
        val fresh = fromTreeJson() ?: fromGitHub()
        if (!fresh.isNullOrEmpty()) {
            cacheFile.writeText(fresh.entries.joinToString("\n") { "${it.key}.${it.value}" })
            icons = fresh
            return fresh
        }
        icons = cached.ifEmpty { null } // offline: use an old list rather than nothing
        return cached
    }

    private fun parse(lines: List<String>): Map<String, String> =
        lines.filter { it.isNotBlank() }.associate { it.substringBeforeLast('.') to it.substringAfterLast('.') }

    /** Combines png and webp files: png preferred, webp when it's the only raster version. */
    private fun combine(files: Map<String, List<String>>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (ext in listOf("png", "webp")) {
            files[ext].orEmpty().forEach { file ->
                val name = file.substringAfterLast('/').removeSuffix(".$ext")
                if (name.isNotBlank() && name !in out) out[name] = ext
            }
        }
        return out
    }

    /** The collection publishes a tree.json listing every file by format. */
    private fun fromTreeJson(): Map<String, String>? = try {
        val text = IconFetcher.getText("$CDN/tree.json", 10_000_000) ?: return null
        val json = JSONObject(text)
        val files = listOf("png", "webp").associateWith { ext ->
            val arr = json.optJSONArray(ext) ?: JSONArray()
            (0 until arr.length()).map { arr.getString(it) }
        }
        combine(files).ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    /** Fallback: list the repo's png/ and webp/ folders through the GitHub API. */
    private fun fromGitHub(): Map<String, String>? = try {
        val text = IconFetcher.getText(
            "https://api.github.com/repos/$REPO/git/trees/HEAD?recursive=1",
            30_000_000,
            "application/vnd.github+json"
        ) ?: return null
        val tree = JSONObject(text).getJSONArray("tree")
        val paths = (0 until tree.length()).map { tree.getJSONObject(it).optString("path") }
        val files = listOf("png", "webp").associateWith { ext ->
            paths.filter { it.startsWith("$ext/") && it.endsWith(".$ext") }
        }
        combine(files).ifEmpty { null }
    } catch (_: Exception) {
        null
    }

    private fun normalize(s: String) =
        s.lowercase().trim().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun squash(s: String) = s.replace("-", "")

    /** Icon names matching [query]: exact matches first, then prefix, then anywhere. */
    fun search(query: String, limit: Int = 40): List<String> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        val qs = squash(q)
        return allIcons().keys.mapNotNull { name ->
            val ns = squash(name)
            val rank = when {
                name == q || ns == qs -> 0
                name.startsWith(q) || ns.startsWith(qs) -> 1
                name.contains(q) || ns.contains(qs) -> 2
                else -> return@mapNotNull null
            }
            Triple(rank, name.length, name)
        }.sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
            .take(limit)
            .map { it.third }
    }

    /** The icon whose name matches the app name exactly, if there is one. */
    fun exactMatch(appName: String): String? {
        val q = squash(normalize(appName))
        if (q.isEmpty()) return null
        return search(appName, 5).firstOrNull { squash(it) == q }
    }

    /**
     * Second source: the selfh.st icon set (github.com/selfhst/icons). Used for an
     * exact name match when the main library has no raster version of an icon.
     */
    fun selfhstUrl(appName: String): String? {
        val slug = normalize(appName)
        return if (slug.isEmpty()) null else "https://cdn.jsdelivr.net/gh/selfhst/icons/png/$slug.png"
    }

    /** GitHub projects matching [query], most-starred first. */
    fun searchRepos(query: String): List<Repo> = try {
        val text = IconFetcher.getText(
            "https://api.github.com/search/repositories?q=${Uri.encode(query)}&sort=stars&per_page=8",
            2_000_000,
            "application/vnd.github+json"
        )
        val items: JSONArray = text?.let { JSONObject(it).optJSONArray("items") } ?: JSONArray()
        (0 until items.length()).map { i ->
            val o = items.getJSONObject(i)
            Repo(
                fullName = o.getString("full_name"),
                avatarUrl = o.getJSONObject("owner").optString("avatar_url"),
                stars = o.optInt("stargazers_count"),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
