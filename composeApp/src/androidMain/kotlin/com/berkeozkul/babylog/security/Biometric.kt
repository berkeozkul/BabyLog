package com.berkeozkul.babylog.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

actual object Biometric {
    var activity: WeakReference<FragmentActivity>? = null
    private const val AUTH = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    actual fun available(): Boolean {
        val a = activity?.get() ?: return false
        return BiometricManager.from(a).canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS
    }

    actual suspend fun authenticate(reason: String): Boolean {
        val a = activity?.get() ?: return false
        if (!available()) return false
        return suspendCancellableCoroutine { cont ->
            val prompt = BiometricPrompt(a, ContextCompat.getMainExecutor(a), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { if (cont.isActive) cont.resume(true) }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { if (cont.isActive) cont.resume(false) }
            })
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("BabyLog")
                .setSubtitle(reason)
                .setAllowedAuthenticators(AUTH)
                .build()
            a.runOnUiThread { prompt.authenticate(info) }
        }
    }
}
