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
    @Volatile private var names: List<String>? = null

    data class Repo(val fullName: String, val avatarUrl: String, val stars: Int)

    fun init(context: Context) {
        cacheFile = File(context.filesDir, "icon_index.txt")
    }

    fun imageUrl(name: String) = "$CDN/png/${Uri.encode(name)}.png"

    @Synchronized
    private fun allNames(): List<String> {
        names?.let { return it }
        val cached = if (cacheFile.exists()) cacheFile.readLines().filter { it.isNotBlank() } else emptyList()
        if (cached.isNotEmpty() && System.currentTimeMillis() - cacheFile.lastModified() < CACHE_MS) {
            names = cached
            return cached
        }
        val fresh = fromTreeJson() ?: fromGitHub()
        if (!fresh.isNullOrEmpty()) {
            cacheFile.writeText(fresh.joinToString("\n"))
            names = fresh
            return fresh
        }
        return cached // offline: use an old list rather than nothing
    }

    /** The collection publishes a tree.json listing every file by format. */
    private fun fromTreeJson(): List<String>? = try {
        val text = IconFetcher.getText("$CDN/tree.json", 10_000_000) ?: return null
        val png = JSONObject(text).optJSONArray("png") ?: return null
        (0 until png.length()).map { png.getString(it).substringAfterLast('/').removeSuffix(".png") }
            .filter { it.isNotBlank() }
            .distinct()
    } catch (_: Exception) {
        null
    }

    /** Fallback: list the repo's png/ folder through the GitHub API. */
    private fun fromGitHub(): List<String>? = try {
        val text = IconFetcher.getText(
            "https://api.github.com/repos/$REPO/git/trees/HEAD?recursive=1",
            30_000_000,
            "application/vnd.github+json"
        ) ?: return null
        val tree = JSONObject(text).getJSONArray("tree")
        (0 until tree.length()).mapNotNull { i ->
            val path = tree.getJSONObject(i).optString("path")
            if (path.startsWith("png/") && path.endsWith(".png")) {
                path.removePrefix("png/").removeSuffix(".png")
            } else {
                null
            }
        }.distinct()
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
        return allNames().mapNotNull { name ->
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
