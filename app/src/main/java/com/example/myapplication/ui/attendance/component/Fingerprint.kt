/*
 * The fingerprint prompt, and setting a fingerprint up.
 */
package com.example.myapplication.ui.attendance.component

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.Signature
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Shows the fingerprint prompt.
 *
 * @param activity The app's activity.
 * @param title What the fingerprint is for.
 * @param signature The key to unlock, or null to only check a fingerprint of this phone.
 * @param onError Called with why nothing happened, for example when cancelled.
 * @param onSuccess Called with the unlocked signature, or null if none was given.
 */
fun askFingerprint(
    activity: FragmentActivity,
    title: String,
    signature: Signature?,
    onError: (String) -> Unit,
    onSuccess: (Signature?) -> Unit
) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess(result.cryptoObject?.signature)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle("Use your fingerprint")
        .setNegativeButtonText("Cancel")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    if (signature == null) {
        prompt.authenticate(info)
    } else {
        prompt.authenticate(info, BiometricPrompt.CryptoObject(signature))
    }
}

/**
 * Shows the fingerprint prompt and waits for it.
 *
 * @param activity The app's activity.
 * @param title What the fingerprint is for.
 * @param signature The key to unlock.
 * @return The unlocked signature, or null if it was cancelled.
 */
suspend fun waitForFingerprint(activity: FragmentActivity, title: String, signature: Signature): Signature? {
    return suspendCancellableCoroutine { continuation ->
        askFingerprint(activity, title, signature, onError = { continuation.resume(null) }) { unlocked ->
            continuation.resume(unlocked)
        }
    }
}

/**
 * Checks whether the phone has a fingerprint reader with no fingerprint saved yet, which the user can fix.
 *
 * @param context Any context.
 * @return True if a fingerprint still has to be set up.
 */
fun noFingerprintYet(context: Context): Boolean {
    val strong = BiometricManager.Authenticators.BIOMETRIC_STRONG
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) &&
            BiometricManager.from(context).canAuthenticate(strong) == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
}

/**
 * Opens the phone's own screen for saving a fingerprint. Apps are not allowed to record fingerprints themselves.
 *
 * @param onBack Called when the user returns to the app.
 */
@Composable
fun SetUpFingerprintButton(onBack: () -> Unit) {
    val setup = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onBack() }
    Button(onClick = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        try {
            setup.launch(intent)
        } catch (e: ActivityNotFoundException) {
            // A phone without that screen still has its security settings
            setup.launch(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
    }) { Text("Set up fingerprint") }
}

/**
 * Checks the phone can use a fingerprint for attendance.
 *
 * @param context Any context.
 * @return What is wrong, or an empty text if nothing is.
 */
fun fingerprintProblem(context: Context): String {
    if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) {
        return "Attendance needs a phone with a fingerprint reader. Ask the committee to add you."
    }
    val strong = BiometricManager.Authenticators.BIOMETRIC_STRONG
    if (BiometricManager.from(context).canAuthenticate(strong) != BiometricManager.BIOMETRIC_SUCCESS) {
        return "Set up a fingerprint on this phone to record attendance."
    }
    return ""
}
