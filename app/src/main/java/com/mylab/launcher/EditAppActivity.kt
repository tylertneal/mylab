package com.mylab.launcher

import android.graphics.Bitmap
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.Executors

class EditAppActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_ID = "id"
    }

    private var existing: AppEntry? = null
    private var preview: Bitmap? = null
    private var previewKey: String? = null
    private var busy = false
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var nameLayout: TextInputLayout
    private lateinit var urlLayout: TextInputLayout
    private lateinit var name: TextInputEditText
    private lateinit var url: TextInputEditText
    private lateinit var username: TextInputEditText
    private lateinit var password: TextInputEditText
    private lateinit var github: TextInputEditText
    private lateinit var autoSignIn: MaterialSwitch
    private lateinit var trustCerts: MaterialSwitch
    private lateinit var iconView: ShapeableImageView
    private lateinit var fetchButton: MaterialButton
    private lateinit var iconProgress: CircularProgressIndicator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)
        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        nameLayout = findViewById(R.id.name_layout)
        urlLayout = findViewById(R.id.url_layout)
        name = findViewById(R.id.name)
        url = findViewById(R.id.url)
        username = findViewById(R.id.username)
        password = findViewById(R.id.password)
        github = findViewById(R.id.github)
        autoSignIn = findViewById(R.id.auto_sign_in)
        trustCerts = findViewById(R.id.trust_certs)
        iconView = findViewById(R.id.icon_preview)
        fetchButton = findViewById(R.id.fetch_icon)
        iconProgress = findViewById(R.id.icon_progress)

        existing = intent.getStringExtra(EXTRA_ID)?.let { AppStore.get(it) }
        supportActionBar?.setTitle(if (existing == null) R.string.title_add else R.string.title_edit)

        existing?.let { e ->
            name.setText(e.name)
            url.setText(e.url)
            username.setText(e.username)
            password.setText(Crypto.decrypt(e.passwordEnc))
            github.setText(e.githubUrl)
            autoSignIn.isChecked = e.autoSignIn
            trustCerts.isChecked = e.trustCerts
        }
        Icons.applyTo(iconView, existing?.let { Icons.loadSaved(it.id) }, existing?.name ?: "?")
        fetchButton.setOnClickListener { fetchPreview() }
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun text(v: TextInputEditText) = v.text?.toString()?.trim().orEmpty()
    private fun key(gh: String, u: String) = "$gh|$u"

    private fun setBusy(value: Boolean) {
        busy = value
        iconProgress.isVisible = value
        fetchButton.isEnabled = !value
        invalidateOptionsMenu()
    }

    private fun fetchPreview() {
        val gh = text(github)
        val u = Util.normalizeUrl(text(url))
        if (gh.isEmpty() && u.isEmpty()) {
            toast(R.string.need_github_or_url)
            return
        }
        setBusy(true)
        io.execute {
            val bmp = IconFetcher.fetch(gh, u)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                setBusy(false)
                if (bmp != null) {
                    preview = bmp
                    previewKey = key(gh, u)
                    Icons.applyTo(iconView, bmp, text(name))
                } else {
                    toast(R.string.icon_not_found)
                }
            }
        }
    }

    private fun save() {
        if (busy) return
        val n = text(name)
        val u = Util.normalizeUrl(text(url))
        val gh = text(github)

        nameLayout.error = if (n.isEmpty()) getString(R.string.error_name) else null
        urlLayout.error = if (!Util.isValidUrl(u)) getString(R.string.error_url) else null
        if (nameLayout.error != null || urlLayout.error != null) return

        val old = existing
        val entry = (old ?: AppEntry(name = n, url = u)).copy(
            name = n,
            url = u,
            username = text(username),
            passwordEnc = Crypto.encrypt(password.text?.toString().orEmpty()),
            githubUrl = gh,
            autoSignIn = autoSignIn.isChecked,
            trustCerts = trustCerts.isChecked,
        )
        val iconFile = AppStore.iconFile(entry.id)
        val sourceChanged = old == null || old.githubUrl != gh ||
            (gh.isEmpty() && old.url != u) || !iconFile.exists()
        val ready = if (previewKey == key(gh, u)) preview else null

        setBusy(true)
        io.execute {
            val bmp = ready ?: if (sourceChanged) IconFetcher.fetch(gh, u) else null
            if (bmp != null) {
                IconFetcher.save(bmp, iconFile)
            } else if (sourceChanged) {
                iconFile.delete()
            }
            AppStore.upsert(entry)
            runOnUiThread { if (!isDestroyed) finish() }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.edit, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_save)?.isEnabled = !busy
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_save -> {
            save()
            true
        }
        android.R.id.home -> {
            finish()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }
}
