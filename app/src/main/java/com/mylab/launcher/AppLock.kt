package com.mylab.launcher

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.util.Base64
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.max
import kotlin.math.min

/**
 * Optional app lock. When on, MyLab asks for the phone's biometrics / screen lock
 * or a MyLab-only password when it opens, and again after being in the background
 * longer than the chosen delay. Showing or copying a saved password needs an
 * unlock within the last minute.
 *
 * A MyLab password is never stored: only a salted PBKDF2-SHA256 hash, with
 * increasing lockouts after 5 wrong attempts.
 */
object AppLock {
    enum class Mode { OFF, DEVICE, CUSTOM }

    private const val FRESH_MS = 60_000L
    private const val PBKDF2_ITERATIONS = 120_000

    private lateinit var prefs: SharedPreferences
    private var unlocked = false
    private var backgroundAt = 0L
    private var lastAuthAt = -FRESH_MS

    fun init(context: Context) {
        prefs = context.getSharedPreferences("security", Context.MODE_PRIVATE)
    }

    var mode: Mode
        get() = try {
            Mode.valueOf(prefs.getString("mode", Mode.OFF.name) ?: Mode.OFF.name)
        } catch (_: Exception) {
            Mode.OFF
        }
        set(value) {
            prefs.edit().putString("mode", value.name).apply()
        }

    val enabled get() = mode != Mode.OFF

    var allowBiometric: Boolean
        get() = prefs.getBoolean("allowBiometric", true)
        set(value) {
            prefs.edit().putBoolean("allowBiometric", value).apply()
        }

    var relockDelayMs: Long
        get() = prefs.getLong("relockDelay", 60_000L)
        set(value) {
            prefs.edit().putLong("relockDelay", value).apply()
        }

    // ---- Lock state ----

    fun needsUnlock() = enabled && !unlocked

    fun onBackground() {
        backgroundAt = SystemClock.elapsedRealtime()
    }

    fun onForeground() {
        if (enabled && backgroundAt > 0 &&
            SystemClock.elapsedRealtime() - backgroundAt >= relockDelayMs
        ) {
            unlocked = false
        }
        backgroundAt = 0
    }

    fun markUnlocked() {
        unlocked = true
        lastAuthAt = SystemClock.elapsedRealtime()
    }

    /** True if the user unlocked within the last minute (or the lock is off). */
    fun isFresh() = !enabled || SystemClock.elapsedRealtime() - lastAuthAt < FRESH_MS

    // ---- MyLab password ----

    fun setCustomPassword(password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("pwSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pwHash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP))
            .putInt("fails", 0)
            .putLong("lockUntil", 0)
            .apply()
    }

    fun clearCustomPassword() {
        prefs.edit().remove("pwSalt").remove("pwHash").remove("fails").remove("lockUntil").apply()
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun lockoutRemainingMs(): Long =
        max(0L, prefs.getLong("lockUntil", 0L) - System.currentTimeMillis())

    fun checkCustomPassword(password: String): Boolean {
        if (lockoutRemainingMs() > 0) return false
        val salt = prefs.getString("pwSalt", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return false
        val expected = prefs.getString("pwHash", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return false
        val ok = MessageDigest.isEqual(hash(password, salt), expected)
        if (ok) {
            prefs.edit().putInt("fails", 0).putLong("lockUntil", 0).apply()
        } else {
            val fails = prefs.getInt("fails", 0) + 1
            // 5 wrong tries -> 30 s lockout, doubling each further miss (max ~32 min).
            val lockMs = if (fails >= 5) 30_000L shl min(fails - 5, 6) else 0L
            prefs.edit()
                .putInt("fails", fails)
                .putLong("lockUntil", if (lockMs > 0) System.currentTimeMillis() + lockMs else 0L)
                .apply()
        }
        return ok
    }

    // ---- Biometrics / screen lock ----

    private fun deviceAuthenticators() =
        if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    fun canUseDeviceLock(context: Context) =
        BiometricManager.from(context).canAuthenticate(deviceAuthenticators()) ==
            BiometricManager.BIOMETRIC_SUCCESS

    fun canUseBiometric(context: Context) =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /**
     * Asks the user to unlock using [using] (defaults to the current mode).
     * Calls [onSuccess] after a successful unlock, or [onCancel] if they back out.
     */
    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onCancel: () -> Unit = {},
        using: Mode = mode,
    ) {
        when (using) {
            Mode.OFF -> onSuccess()
            Mode.DEVICE -> prompt(activity, deviceAuthenticators(), null, onSuccess, onCancel, onCancel)
            Mode.CUSTOM ->
                if (allowBiometric && canUseBiometric(activity)) {
                    prompt(
                        activity, BIOMETRIC_STRONG, activity.getString(R.string.lock_use_password),
                        onSuccess,
                        onNegative = { passwordDialog(activity, onSuccess, onCancel) },
                        onCancel = onCancel,
                    )
                } else {
                    passwordDialog(activity, onSuccess, onCancel)
                }
        }
    }

    private fun prompt(
        activity: FragmentActivity,
        authenticators: Int,
        negativeText: String?,
        onSuccess: () -> Unit,
        onNegative: () -> Unit,
        onCancel: () -> Unit,
    ) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                markUnlocked()
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) onNegative() else onCancel()
            }
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_prompt_title))
            .setAllowedAuthenticators(authenticators)
            .apply { if (negativeText != null) setNegativeButtonText(negativeText) }
            .build()
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
    }

    private fun passwordField(context: Context, hintRes: Int): Pair<TextInputLayout, TextInputEditText> {
        val layout = TextInputLayout(context)
        layout.hint = context.getString(hintRes)
        val input = TextInputEditText(layout.context)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        layout.addView(input)
        layout.endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
        return layout to input
    }

    private fun padded(context: Context, vararg views: android.view.View): FrameLayout {
        val pad = (context.resources.displayMetrics.density * 24).toInt()
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        views.forEach { column.addView(it) }
        return FrameLayout(context).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(column)
        }
    }

    private fun showKeyboard(dialog: AlertDialog) {
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    private fun passwordDialog(activity: FragmentActivity, onSuccess: () -> Unit, onCancel: () -> Unit) {
        val (layout, input) = passwordField(activity, R.string.lock_password_hint)
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.lock_enter_password)
            .setView(padded(activity, layout))
            .setPositiveButton(R.string.lock_unlock, null)
            .setNegativeButton(android.R.string.cancel) { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val wait = lockoutRemainingMs()
                if (wait > 0) {
                    layout.error = activity.getString(R.string.lock_try_again_in, (wait / 1000 + 1).toInt())
                } else if (checkCustomPassword(input.text?.toString().orEmpty())) {
                    markUnlocked()
                    dialog.dismiss()
                    onSuccess()
                } else {
                    val after = lockoutRemainingMs()
                    layout.error = if (after > 0) {
                        activity.getString(R.string.lock_try_again_in, (after / 1000 + 1).toInt())
                    } else {
                        activity.getString(R.string.lock_wrong_password)
                    }
                    input.text?.clear()
                }
            }
            input.requestFocus()
        }
        showKeyboard(dialog)
        dialog.show()
    }

    /** Asks for a new MyLab password twice, saves it, then calls [onDone]. */
    fun newPasswordDialog(activity: FragmentActivity, onDone: () -> Unit, onCancel: () -> Unit) {
        val (firstLayout, first) = passwordField(activity, R.string.lock_new_password)
        val (secondLayout, second) = passwordField(activity, R.string.lock_confirm_password)
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.lock_new_password_title)
            .setView(padded(activity, firstLayout, secondLayout))
            .setPositiveButton(R.string.action_save, null)
            .setNegativeButton(android.R.string.cancel) { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val a = first.text?.toString().orEmpty()
                val b = second.text?.toString().orEmpty()
                firstLayout.error = if (a.length < 4) activity.getString(R.string.lock_password_too_short) else null
                secondLayout.error = if (a.length >= 4 && a != b) activity.getString(R.string.lock_password_mismatch) else null
                if (firstLayout.error == null && secondLayout.error == null) {
                    setCustomPassword(a)
                    markUnlocked()
                    dialog.dismiss()
                    onDone()
                }
            }
            first.requestFocus()
        }
        showKeyboard(dialog)
        dialog.show()
    }
}
