package com.udia.amigurumi.ui.security

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi

/** Digital/rosto com os recursos do próprio Android (Android 11 ou mais novo). */
object BiometricHelper {
    fun available(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }

    @RequiresApi(30)
    fun prompt(context: Context, onSuccess: () -> Unit) {
        val executor = context.mainExecutor
        val prompt = BiometricPrompt.Builder(context)
            .setTitle("Desbloquear o app")
            .setNegativeButton("Usar PIN", executor) { _, _ -> }
            .build()
        prompt.authenticate(CancellationSignal(), executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onSuccess() }
        })
    }
}
