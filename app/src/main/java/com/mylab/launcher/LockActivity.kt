package com.mylab.launcher

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity

/** Full-screen lock shown over MyLab until the user unlocks. */
class LockActivity : AppCompatActivity() {
    private var prompting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_lock)
        findViewById<View>(R.id.unlock).setOnClickListener { prompt() }
        // Back sends MyLab to the background instead of skipping the lock.
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
    }

    override fun onResume() {
        super.onResume()
        if (!AppLock.needsUnlock()) {
            finish()
            return
        }
        if (!prompting) prompt()
    }

    private fun prompt() {
        if (prompting) return
        prompting = true
        AppLock.authenticate(
            this,
            onSuccess = {
                prompting = false
                finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            },
            onCancel = { prompting = false },
        )
    }
}
