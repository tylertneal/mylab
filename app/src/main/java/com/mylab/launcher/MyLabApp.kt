package com.mylab.launcher

import android.app.Application
import com.google.android.material.color.DynamicColors

class MyLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStore.init(this)
        // Use the phone's Material You wallpaper colors where available (Android 12+).
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
