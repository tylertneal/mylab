package com.mylab.launcher

import android.app.Activity
import android.os.Bundle
import android.util.Base64
import org.json.JSONArray
import java.io.File
import java.util.UUID

/**
 * Debug-only helper for the screenshot workflow. Replaces all saved apps with
 * the base64-encoded JSON list passed in the "seed" extra, fetching each icon
 * with the app's real [IconFetcher], then writes files/seed_done.
 */
class SeedActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = intent.getStringExtra("seed")
        if (raw == null) {
            finish()
            return
        }
        val done = File(filesDir, "seed_done").apply { delete() }
        Thread {
            val arr = JSONArray(String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8))
            AppStore.all().forEach { AppStore.delete(it.id) }
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val entry = AppEntry(
                    id = o.optString("id").ifEmpty { UUID.randomUUID().toString() },
                    name = o.getString("name"),
                    url = o.getString("url"),
                    username = o.optString("username"),
                    passwordEnc = Crypto.encrypt(o.optString("password")),
                    githubUrl = o.optString("github"),
                    autoSignIn = o.optBoolean("autoSignIn", false),
                )
                val icon = try {
                    IconFetcher.fetch(entry.githubUrl, o.optString("iconSiteUrl"), entry.name)
                } catch (_: Exception) {
                    null
                }
                if (icon != null) IconFetcher.save(icon, AppStore.iconFile(entry.id))
                AppStore.upsert(entry)
            }
            done.writeText("ok")
            runOnUiThread { finish() }
        }.start()
    }
}
