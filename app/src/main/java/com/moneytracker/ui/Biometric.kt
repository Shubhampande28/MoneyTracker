package com.moneytracker.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

private const val ALLOWED = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

/** True if the device can authenticate via biometrics or device PIN/pattern/password. */
fun canAuthenticate(activity: FragmentActivity): Boolean =
    BiometricManager.from(activity).canAuthenticate(ALLOWED) == BiometricManager.BIOMETRIC_SUCCESS

/** Shows the system biometric/device-credential prompt; [onSuccess] runs when unlocked. */
fun promptBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
    if (!canAuthenticate(activity)) {
        // No secure lock set up on the device — don't trap the user out; just let them in.
        onSuccess()
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock MoneyTracker")
        .setSubtitle("Your financial data is private to this device")
        .setAllowedAuthenticators(ALLOWED)
        .build()
    prompt.authenticate(info)
}
