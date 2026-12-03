package com.mylab.launcher

import android.content.Context
import android.content.SharedPreferences

/** Home screen layout preferences. */
object HomePrefs {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE)
    }

    /** Apps per row: 0 = automatic (fits the screen width), otherwise 3 to 6. */
    var columns: Int
        get() = prefs.getInt("columns", 0)
        set(value) {
            prefs.edit().putInt("columns", value).apply()
        }
}
