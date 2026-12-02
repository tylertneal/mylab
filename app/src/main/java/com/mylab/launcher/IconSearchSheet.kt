package com.mylab.launcher

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import java.util.concurrent.Executors

/**
 * Bottom sheet for searching icons by name: matches from the icon library, then
 * GitHub projects (whose logo is found the same way as a pasted GitHub link).
 */
class IconSearchSheet(
    private val activity: AppCompatActivity,
    initialQuery: String,
    private val onIconPicked: (Bitmap) -> Unit,
    private val onRepoPicked: (String) -> Unit,
) {
    private sealed class Row {
        data class Header(val title: String) : Row()
        data class Icon(val label: String, val imageUrl: String, val repoUrl: String?) : Row()
    }

    private val dialog = BottomSheetDialog(activity)
    private val io = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())
    private val thumbs = LruCache<String, Bitmap>(80)
    private var generation = 0
    private var rows: List<Row> = emptyList()

    private val view = LayoutInflater.from(activity).inflate(R.layout.sheet_icon_search, null)
    private val query: TextInputEditText = view.findViewById(R.id.query)
    private val progress: LinearProgressIndicator = view.findViewById(R.id.progress)
    private val empty: TextView = view.findViewById(R.id.empty)
    private val grid: RecyclerView = view.findViewById(R.id.results)
    private val adapter = Adapter()
    private val debounce = Runnable { search(query.text?.toString().orEmpty()) }

    init {
        dialog.setContentView(view)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.setOnDismissListener {
            main.removeCallbacksAndMessages(null)
            io.shutdownNow()
        }

        val layout = GridLayoutManager(activity, 4)
        layout.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (rows.getOrNull(position) is Row.Header) 4 else 1
        }
        grid.layoutManager = layout
        grid.adapter = adapter

        query.setText(initialQuery)
        query.setSelection(initialQuery.length)
        query.doAfterTextChanged {
            main.removeCallbacks(debounce)
            main.postDelayed(debounce, 450)
        }
        query.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                main.removeCallbacks(debounce)
                search(query.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }
    }

    fun show() {
        dialog.show()
        search(query.text?.toString().orEmpty())
    }

    private fun search(text: String) {
        val q = text.trim()
        val gen = ++generation
        if (q.isEmpty()) {
            display(emptyList(), gen)
            return
        }
        progress.isVisible = true
        io.execute {
            val icons = IconLibrary.search(q).map { Row.Icon(it.replace('-', ' '), IconLibrary.imageUrl(it), null) }
                .toMutableList()
            // If the main library has no exact match, offer the selfh.st icon of that name.
            val hasExact = IconLibrary.exactMatch(q) != null
            val extra = if (hasExact) null else IconLibrary.selfhstUrl(q)
            if (extra != null) {
                IconFetcher.download(extra)?.let { bmp ->
                    thumbs.put(extra, bmp)
                    icons.add(0, Row.Icon(q, extra, null))
                }
            }
            val repos = IconLibrary.searchRepos(q).map {
                val sep = if (it.avatarUrl.contains('?')) "&" else "?"
                Row.Icon(it.fullName, "${it.avatarUrl}${sep}s=128", "https://github.com/${it.fullName}")
            }
            val result = mutableListOf<Row>()
            if (icons.isNotEmpty()) {
                result += Row.Header(activity.getString(R.string.icon_section_library))
                result += icons
            }
            if (repos.isNotEmpty()) {
                result += Row.Header(activity.getString(R.string.icon_section_github))
                result += repos
            }
            main.post { display(result, gen) }
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun display(result: List<Row>, gen: Int) {
        if (gen != generation) return
        progress.isVisible = false
        rows = result
        adapter.notifyDataSetChanged()
        empty.isVisible = result.isEmpty() && query.text?.isNotBlank() == true
    }

    private fun pick(row: Row.Icon) {
        if (row.repoUrl != null) {
            dialog.dismiss()
            onRepoPicked(row.repoUrl)
            return
        }
        progress.isVisible = true
        io.execute {
            val bmp = IconFetcher.download(row.imageUrl)
            main.post {
                progress.isVisible = false
                if (bmp != null) {
                    dialog.dismiss()
                    onIconPicked(bmp)
                } else {
                    activity.toast(R.string.icon_download_failed)
                }
            }
        }
    }

    private inner class Adapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = rows.size
        override fun getItemViewType(position: Int) = if (rows[position] is Row.Header) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val v = if (viewType == 0) {
                inflater.inflate(R.layout.item_icon_header, parent, false)
            } else {
                inflater.inflate(R.layout.item_icon_result, parent, false)
            }
            return object : RecyclerView.ViewHolder(v) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = rows[position]) {
                is Row.Header -> (holder.itemView as TextView).text = row.title
                is Row.Icon -> {
                    val image = holder.itemView.findViewById<ImageView>(R.id.icon)
                    holder.itemView.findViewById<TextView>(R.id.label).text = row.label
                    holder.itemView.setOnClickListener { pick(row) }
                    image.tag = row.imageUrl
                    val cached = thumbs.get(row.imageUrl)
                    if (cached != null) {
                        image.setImageBitmap(cached)
                    } else {
                        image.setImageDrawable(null)
                        loadThumb(row.imageUrl, image)
                    }
                }
            }
        }
    }

    private fun loadThumb(url: String, image: ImageView) {
        if (io.isShutdown) return
        io.execute {
            val bmp = IconFetcher.download(url) ?: return@execute
            thumbs.put(url, bmp)
            main.post { if (image.tag == url) image.setImageBitmap(bmp) }
        }
    }
}
