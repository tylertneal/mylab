package com.mylab.launcher

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.RadioButton
import androidx.core.view.isVisible
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch

class SettingsActivity : SecureActivity() {
    private lateinit var lockSwitch: MaterialSwitch
    private lateinit var options: View
    private lateinit var methodDevice: RadioButton
    private lateinit var methodCustom: RadioButton
    private lateinit var changePassword: MaterialButton
    private lateinit var allowBiometric: MaterialSwitch
    private lateinit var delayNow: RadioButton
    private lateinit var delay1: RadioButton
    private lateinit var delay5: RadioButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.settings_title)

        lockSwitch = findViewById(R.id.lock_switch)
        options = findViewById(R.id.lock_options)
        methodDevice = findViewById(R.id.method_device)
        methodCustom = findViewById(R.id.method_custom)
        changePassword = findViewById(R.id.change_password)
        allowBiometric = findViewById(R.id.allow_biometric)
        delayNow = findViewById(R.id.delay_now)
        delay1 = findViewById(R.id.delay_1)
        delay5 = findViewById(R.id.delay_5)

        // Click listeners (not checked-change) so refresh() can set state freely.
        lockSwitch.setOnClickListener { if (lockSwitch.isChecked) turnOn() else turnOff() }
        methodDevice.setOnClickListener {
            if (AppLock.mode != AppLock.Mode.DEVICE) requireUnlock { useDeviceLock() }
        }
        methodCustom.setOnClickListener {
            if (AppLock.mode != AppLock.Mode.CUSTOM) requireUnlock { useCustomPassword() }
        }
        changePassword.setOnClickListener {
            requireUnlock { AppLock.newPasswordDialog(this, ::refresh, ::refresh) }
        }
        allowBiometric.setOnClickListener {
            val wanted = allowBiometric.isChecked
            requireUnlock {
                AppLock.allowBiometric = wanted
                refresh()
            }
        }
        delayNow.setOnClickListener { AppLock.relockDelayMs = 0L }
        delay1.setOnClickListener { AppLock.relockDelayMs = 60_000L }
        delay5.setOnClickListener { AppLock.relockDelayMs = 300_000L }

        // Apps per row
        val columnButtons = mapOf(
            R.id.cols_0 to 0, R.id.cols_3 to 3, R.id.cols_4 to 4, R.id.cols_5 to 5, R.id.cols_6 to 6,
        )
        val columnsGroup = findViewById<MaterialButtonToggleGroup>(R.id.columns_group)
        columnsGroup.check(columnButtons.entries.firstOrNull { it.value == HomePrefs.columns }?.key ?: R.id.cols_0)
        columnsGroup.addOnButtonCheckedListener { _, id, checked ->
            if (checked) HomePrefs.columns = columnButtons[id] ?: 0
        }

        refresh()
    }

    /** Changing an active lock needs a recent unlock, so nobody can just switch it off. */
    private fun requireUnlock(action: () -> Unit) {
        if (AppLock.isFresh()) action() else AppLock.authenticate(this, action, ::refresh)
    }

    private fun turnOn() {
        if (AppLock.canUseDeviceLock(this)) useDeviceLock() else useCustomPassword()
    }

    private fun turnOff() {
        requireUnlock {
            AppLock.mode = AppLock.Mode.OFF
            AppLock.clearCustomPassword()
            refresh()
        }
    }

    private fun useDeviceLock() {
        if (!AppLock.canUseDeviceLock(this)) {
            toast(R.string.lock_no_device_lock)
            refresh()
            return
        }
        // Confirm it works before relying on it.
        AppLock.authenticate(this, onSuccess = {
            AppLock.mode = AppLock.Mode.DEVICE
            AppLock.clearCustomPassword()
            AppLock.markUnlocked()
            refresh()
        }, onCancel = ::refresh, using = AppLock.Mode.DEVICE)
    }

    private fun useCustomPassword() {
        AppLock.newPasswordDialog(this, onDone = {
            AppLock.mode = AppLock.Mode.CUSTOM
            refresh()
        }, onCancel = ::refresh)
    }

    private fun refresh() {
        val mode = AppLock.mode
        lockSwitch.isChecked = mode != AppLock.Mode.OFF
        options.alpha = if (AppLock.enabled) 1f else 0.5f
        setEnabledDeep(options, AppLock.enabled)
        methodDevice.isEnabled = AppLock.enabled && AppLock.canUseDeviceLock(this)
        methodDevice.isChecked = mode == AppLock.Mode.DEVICE || mode == AppLock.Mode.OFF
        methodCustom.isChecked = mode == AppLock.Mode.CUSTOM
        changePassword.isVisible = mode == AppLock.Mode.CUSTOM
        allowBiometric.isVisible = mode == AppLock.Mode.CUSTOM && AppLock.canUseBiometric(this)
        allowBiometric.isChecked = AppLock.allowBiometric
        when (AppLock.relockDelayMs) {
            0L -> delayNow.isChecked = true
            300_000L -> delay5.isChecked = true
            else -> delay1.isChecked = true
        }
        applySecureFlag()
    }

    private fun setEnabledDeep(view: View, enabled: Boolean) {
        view.isEnabled = enabled
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) setEnabledDeep(view.getChildAt(i), enabled)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
