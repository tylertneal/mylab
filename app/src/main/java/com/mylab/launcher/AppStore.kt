package com.mylab.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.UUID

/** One self-hosted tool the user added. The password is stored encrypted (see [Crypto]). */
data class AppEntry(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val username: String = "",
    val passwordEnc: String = "",
    val githubUrl: String = "",
    val autoSignIn: Boolean = false,
    val trustCerts: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("url", url)
        .put("username", username)
        .put("passwordEnc", passwordEnc)
        .put("githubUrl", githubUrl)
        .put("autoSignIn", autoSignIn)
        .put("trustCerts", trustCerts)

    companion object {
        fun fromJson(o: JSONObject) = AppEntry(
            id = o.getString("id"),
            name = o.optString("name"),
            url = o.optString("url"),
            username = o.optString("username"),
            passwordEnc = o.optString("passwordEnc"),
            githubUrl = o.optString("githubUrl"),
            autoSignIn = o.optBoolean("autoSignIn", false),
            trustCerts = o.optBoolean("trustCerts", false),
        )
    }
}

/** Saves the list of apps as a JSON file in the app's private storage. */
object AppStore {
    private lateinit var file: File
    private lateinit var iconDir: File
    private val apps = mutableListOf<AppEntry>()

    fun init(context: Context) {
        file = File(context.filesDir, "apps.json")
        iconDir = File(context.filesDir, "icons").apply { mkdirs() }
        load()
    }

    @Synchronized
    private fun load() {
        apps.clear()
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) apps += AppEntry.fromJson(arr.getJSONObject(i))
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        val arr = JSONArray()
        apps.forEach { arr.put(it.toJson()) }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    @Synchronized
    fun all(): List<AppEntry> = apps.toList()

    @Synchronized
    fun get(id: String): AppEntry? = apps.find { it.id == id }

    @Synchronized
    fun upsert(entry: AppEntry) {
        val i = apps.indexOfFirst { it.id == entry.id }
        if (i >= 0) apps[i] = entry else apps += entry
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        apps.removeAll { it.id == id }
        persist()
        iconFile(id).delete()
    }

    @Synchronized
    fun move(id: String, delta: Int) {
        val i = apps.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in apps.indices) return
        Collections.swap(apps, i, j)
        persist()
    }

    fun iconFile(id: String): File = File(iconDir, "$id.png")
}
