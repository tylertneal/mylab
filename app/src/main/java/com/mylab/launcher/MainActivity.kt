package com.mylab.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.PopupMenu
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.max

class MainActivity : SecureActivity() {
    private lateinit var adapter: AppGridAdapter
    private lateinit var emptyView: View
    private lateinit var layoutManager: GridLayoutManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))

        emptyView = findViewById(R.id.empty)
        findViewById<View>(R.id.empty_add).setOnClickListener { addApp() }

        adapter = AppGridAdapter(
            onClick = { openApp(it, desktop = false) },
            onLongClick = { entry, view -> showAppMenu(entry, view) },
        )
        val grid = findViewById<RecyclerView>(R.id.grid)
        layoutManager = GridLayoutManager(this, 4)
        grid.layoutManager = layoutManager
        grid.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Applies the "Apps per row" setting and sizes icons to fit their cells. */
    private fun applyColumns() {
        val dm = resources.displayMetrics
        val usableDp = dm.widthPixels / dm.density - 16f // grid side padding
        val columns = HomePrefs.columns.takeIf { it > 0 } ?: max(3, (usableDp / 92f).toInt())
        layoutManager.spanCount = columns
        val cellDp = usableDp / columns
        val iconDp = (cellDp - 20f).coerceIn(40f, 64f)
        adapter.iconSizePx = (iconDp * dm.density).toInt()
    }

    private fun refresh() {
        applyColumns()
        val apps = AppStore.all()
        adapter.submit(apps)
        emptyView.isVisible = apps.isEmpty()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_add -> {
            addApp()
            true
        }
        R.id.action_settings -> {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        }
        R.id.action_about -> {
            showAbout()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun showAbout() {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.about_title, version))
            .setMessage(R.string.about_body)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.about_github) { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/tylertneal/mylab")))
                } catch (_: Exception) {
                }
            }
            .show()
    }

    private fun addApp() {
        startActivity(Intent(this, EditAppActivity::class.java))
    }

    private fun openApp(entry: AppEntry, desktop: Boolean) {
        startActivity(
            Intent(this, WebAppActivity::class.java)
                .putExtra(WebAppActivity.EXTRA_ID, entry.id)
                .putExtra(WebAppActivity.EXTRA_DESKTOP, desktop)
        )
    }

    private fun showAppMenu(entry: AppEntry, anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, R.string.menu_open_desktop)
        popup.menu.add(0, 2, 1, R.string.menu_edit)
        popup.menu.add(0, 3, 2, R.string.menu_add_home)
        popup.menu.add(0, 4, 3, R.string.menu_move_earlier)
        popup.menu.add(0, 5, 4, R.string.menu_move_later)
        popup.menu.add(0, 6, 5, R.string.menu_delete)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> openApp(entry, desktop = true)
                2 -> startActivity(
                    Intent(this, EditAppActivity::class.java)
                        .putExtra(EditAppActivity.EXTRA_ID, entry.id)
                )
                3 -> pinShortcut(entry)
                4 -> { AppStore.move(entry.id, -1); refresh() }
                5 -> { AppStore.move(entry.id, 1); refresh() }
                6 -> confirmDelete(entry)
            }
            true
        }
        popup.show()
    }

    private fun pinShortcut(entry: AppEntry) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            toast(R.string.pin_unsupported)
            return
        }
        val intent = Intent(this, WebAppActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(WebAppActivity.EXTRA_ID, entry.id)
        val info = ShortcutInfoCompat.Builder(this, entry.id)
            .setShortLabel(entry.name)
            .setIcon(IconCompat.createWithBitmap(Icons.forEntry(entry)))
            .setIntent(intent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(this, info, null)
    }

    private fun confirmDelete(entry: AppEntry) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_title, entry.name))
            .setMessage(R.string.delete_message)
            .setPositiveButton(R.string.delete_confirm) { _, _ ->
                AppStore.delete(entry.id)
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
