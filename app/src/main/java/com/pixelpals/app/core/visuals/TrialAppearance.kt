package com.pixelpals.app.core.visuals

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Passes shadow a single garment without writing the permanent wardrobe or granting ownership. */
internal object TrialAppearance {
    internal data class Pass(val look: PetLook?, val lights: Boolean, val expires: Long)
    private val current = MutableStateFlow(Pass(null, false, 0))
    val changes = current.asStateFlow()
    val hasAurora: Boolean get() = current.value.let { it.lights && SystemClock.elapsedRealtime() < it.expires }

    fun wears(look: PetLook): Boolean = current.value.let {
        it.look == look && SystemClock.elapsedRealtime() < it.expires
    }

    fun visible(look: PetLook, saved: Boolean): Boolean {
        val pass = current.value
        if (pass.look?.pet != look.pet || SystemClock.elapsedRealtime() >= pass.expires) return saved
        return pass.look == look
    }

    fun show(look: PetLook?, lights: Boolean, remaining: Long) {
        current.value = if (remaining > 0) Pass(look, lights, SystemClock.elapsedRealtime() + remaining)
            else Pass(null, false, 0)
    }
}
