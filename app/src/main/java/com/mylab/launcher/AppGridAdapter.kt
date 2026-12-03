package com.mylab.launcher

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.imageview.ShapeableImageView

class AppGridAdapter(
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (AppEntry, View) -> Unit,
) : RecyclerView.Adapter<AppGridAdapter.Holder>() {

    private var items: List<AppEntry> = emptyList()

    /** Icon size in pixels, set from the "Apps per row" setting (0 = layout default). */
    var iconSizePx = 0

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<AppEntry>) {
        items = list
        notifyDataSetChanged()
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ShapeableImageView = view.findViewById(R.id.icon)
        val label: TextView = view.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = items[position]
        holder.label.text = entry.name
        if (iconSizePx > 0 && holder.icon.layoutParams.width != iconSizePx) {
            holder.icon.layoutParams = holder.icon.layoutParams.apply {
                width = iconSizePx
                height = iconSizePx
            }
        }
        Icons.applyTo(holder.icon, Icons.loadSaved(entry.id), entry.name)
        holder.itemView.setOnClickListener { onClick(entry) }
        holder.itemView.setOnLongClickListener {
            onLongClick(entry, it)
            true
        }
    }
}
