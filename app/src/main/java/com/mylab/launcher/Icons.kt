package com.mylab.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.android.material.imageview.ShapeableImageView

object Icons {
    private val COLORS = intArrayOf(
        0xFF5C6BC0.toInt(), 0xFF26A69A.toInt(), 0xFFEF5350.toInt(), 0xFFAB47BC.toInt(),
        0xFF42A5F5.toInt(), 0xFFFFA726.toInt(), 0xFF66BB6A.toInt(), 0xFF8D6E63.toInt(),
        0xFFEC407A.toInt(), 0xFF7E57C2.toInt(), 0xFF29B6F6.toInt(), 0xFF78909C.toInt(),
    )

    /** A colored square with the app's first letter, used when no logo was found. */
    fun letterTile(name: String, size: Int = 192): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = COLORS[Math.floorMod(name.trim().lowercase().hashCode(), COLORS.size)]
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.color = Color.WHITE
        paint.textSize = size * 0.5f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        val letter = name.trim().take(1).uppercase().ifEmpty { "?" }
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, y, paint)
        return bmp
    }

    fun loadSaved(id: String): Bitmap? {
        val f = AppStore.iconFile(id)
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }

    fun forEntry(entry: AppEntry): Bitmap = loadSaved(entry.id) ?: letterTile(entry.name)

    /** Shows a real logo with some padding, or a full-bleed letter tile. */
    fun applyTo(view: ShapeableImageView, logo: Bitmap?, name: String) {
        if (logo != null) {
            val size = view.layoutParams?.width?.takeIf { it > 0 }
                ?: (view.resources.displayMetrics.density * 64).toInt()
            val p = (size * 0.14f).toInt()
            view.setContentPadding(p, p, p, p)
            view.setImageBitmap(logo)
        } else {
            view.setContentPadding(0, 0, 0, 0)
            view.setImageBitmap(letterTile(name))
        }
    }
}
