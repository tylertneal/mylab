package com.mylab.launcher

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.material.color.DynamicColors

class MyLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStore.init(this)
        AppLock.init(this)
        IconLibrary.init(this)
        HomePrefs.init(this)
        // Use the phone's Material You wallpaper colors where available (Android 12+).
        DynamicColors.applyToActivitiesIfAvailable(this)
        // Track when MyLab goes to / comes back from the background for the app lock.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = AppLock.onForeground()
            override fun onStop(owner: LifecycleOwner) = AppLock.onBackground()
        })
    }
}
