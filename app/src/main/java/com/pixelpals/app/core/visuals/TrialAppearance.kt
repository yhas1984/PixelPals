package com.pixelpals.app.core.visuals

import android.os.SystemClock
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Temporary appearance never writes the durable wardrobe or creates an entitlement. */
internal object TrialAppearance {
    private val current = MutableStateFlow<PetType?>(null)
    val pet = current.asStateFlow()
    @Volatile private var expires = 0L
    @Volatile private var aurora = false
    val hasAurora: Boolean get() = aurora && SystemClock.elapsedRealtime() < expires

    fun wears(type: PetType?): Boolean =
        type != null && current.value == type && SystemClock.elapsedRealtime() < expires

    fun show(type: PetType?, lights: Boolean, remaining: Long) {
        expires = if (remaining > 0) SystemClock.elapsedRealtime() + remaining else 0
        aurora = lights
        current.value = type
    }
}
