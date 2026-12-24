package com.udia.amigurumi.ui.security

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow

private const val LOCK_AFTER_MS = 60_000L // bloqueia se ficar 1 min fora do app

class SecurityViewModel(app: Application) : AndroidViewModel(app) {
    private val store = PinStore(app)

    val enabled = MutableStateFlow(store.isEnabled)
    val locked = MutableStateFlow(store.isEnabled) // com PIN ativo, o app sempre abre bloqueado
    val biometric = MutableStateFlow(store.biometric)
    private var stoppedAt = 0L

    fun onStop() { stoppedAt = SystemClock.elapsedRealtime() }

    fun onStart() {
        if (enabled.value && !locked.value && stoppedAt > 0 &&
            SystemClock.elapsedRealtime() - stoppedAt > LOCK_AFTER_MS
        ) locked.value = true
        stoppedAt = 0
    }

    /** Devolve null se o PIN está certo; senão, a mensagem de erro. */
    fun verify(pin: String): String? = when (val r = store.verify(pin)) {
        PinStore.Result.Ok -> null
        is PinStore.Result.Wrong -> "PIN incorreto."
        is PinStore.Result.Locked -> "Muitas tentativas. Tente de novo em ${r.seconds} s."
    }

    fun unlock(pin: String): String? = verify(pin).also { if (it == null) locked.value = false }

    fun unlockWithBiometric() { locked.value = false }

    fun enable(pin: String) { store.set(pin); enabled.value = true }

    fun changePin(pin: String) { store.set(pin) }

    fun disable() { store.clear(); enabled.value = false; biometric.value = false }

    fun setBiometric(on: Boolean) { store.biometric = on; biometric.value = on }
}
