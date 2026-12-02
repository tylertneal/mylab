package com.mylab.launcher

import android.graphics.Bitmap
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.Executors

class EditAppActivity : SecureActivity() {
    companion object {
        const val EXTRA_ID = "id"
    }

    private var existing: AppEntry? = null

    /** An icon the user picked (or fetched from a link), and the link it belongs to. */
    private var preview: Bitmap? = null
    private var previewForLink: String? = null

    private var busy = false
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var nameLayout: TextInputLayout
    private lateinit var urlLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var name: TextInputEditText
    private lateinit var url: TextInputEditText
    private lateinit var username: TextInputEditText
    private lateinit var password: TextInputEditText
    private lateinit var github: TextInputEditText
    private lateinit var autoSignIn: MaterialSwitch
    private lateinit var trustCerts: MaterialSwitch
    private lateinit var iconView: ShapeableImageView
    private lateinit var searchButton: MaterialButton
    private lateinit var iconProgress: CircularProgressIndicator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)
        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        nameLayout = findViewById(R.id.name_layout)
        urlLayout = findViewById(R.id.url_layout)
        passwordLayout = findViewById(R.id.password_layout)
        name = findViewById(R.id.name)
        url = findViewById(R.id.url)
        username = findViewById(R.id.username)
        password = findViewById(R.id.password)
        github = findViewById(R.id.github)
        autoSignIn = findViewById(R.id.auto_sign_in)
        trustCerts = findViewById(R.id.trust_certs)
        iconView = findViewById(R.id.icon_preview)
        searchButton = findViewById(R.id.search_icons)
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
        val saved = existing?.let { Icons.loadSaved(it.id) }
        Icons.applyTo(iconView, saved, existing?.name ?: "?")

        // Letter preview follows the name until a real icon is chosen.
        name.doAfterTextChanged {
            if (preview == null && saved == null) Icons.applyTo(iconView, null, text(name).ifEmpty { "?" })
        }

        searchButton.setOnClickListener { openIconSearch() }

        // With the app lock on, revealing a saved password needs a recent unlock.
        passwordLayout.setEndIconOnClickListener {
            val hidden = password.transformationMethod is PasswordTransformationMethod
            if (hidden && !AppLock.isFresh()) {
                AppLock.authenticate(this, { togglePasswordVisibility() })
            } else {
                togglePasswordVisibility()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun togglePasswordVisibility() {
        val hidden = password.transformationMethod is PasswordTransformationMethod
        password.transformationMethod = if (hidden) null else PasswordTransformationMethod.getInstance()
        password.setSelection(password.text?.length ?: 0)
        passwordLayout.refreshEndIconDrawableState()
    }

    private fun text(v: TextInputEditText) = v.text?.toString()?.trim().orEmpty()

    private fun setBusy(value: Boolean) {
        busy = value
        iconProgress.isVisible = value
        searchButton.isEnabled = !value
        invalidateOptionsMenu()
    }

    private fun openIconSearch() {
        IconSearchSheet(
            this,
            initialQuery = text(name),
            onIconPicked = { bmp ->
                preview = bmp
                previewForLink = text(github)
                Icons.applyTo(iconView, bmp, text(name))
            },
            onRepoPicked = { repoUrl ->
                github.setText(repoUrl)
                fetchFromLink()
            },
        ).show()
    }

    /** Finds the logo for the GitHub / image link in the link field. */
    private fun fetchFromLink() {
        val gh = text(github)
        val u = Util.normalizeUrl(text(url))
        setBusy(true)
        io.execute {
            val bmp = IconFetcher.fetch(gh, u)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                setBusy(false)
                if (bmp != null) {
                    preview = bmp
                    previewForLink = gh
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
        // A picked icon wins unless the link was changed after picking it.
        val picked = if (previewForLink == gh) preview else null
        val sourceChanged = old == null || old.githubUrl != gh || !iconFile.exists()

        setBusy(true)
        io.execute {
            val bmp = picked ?: if (sourceChanged) IconFetcher.fetch(gh, u, n) else null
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
