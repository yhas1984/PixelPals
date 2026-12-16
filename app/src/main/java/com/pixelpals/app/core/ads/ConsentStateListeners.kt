package com.pixelpals.app.core.ads

/** Recibe el estado actual de carga de anuncios cuando la decisión UMP puede haber cambiado. */
fun interface ConsentStateListener {
    fun onConsentStateChanged(canLoadAds: Boolean)
}

/**
 * Registro de listeners de consentimiento, sin dependencias de Android para
 * poder probarlo en JVM. Se usa en el hilo principal.
 */
internal class ConsentStateListeners {
    private val listeners: MutableList<ConsentStateListener> = mutableListOf()

    fun add(listener: ConsentStateListener) {
        if (listeners.none { existing -> existing === listener }) listeners += listener
    }

    fun remove(listener: ConsentStateListener) {
        listeners.removeAll { existing -> existing === listener }
    }

    /** Notifica sobre una copia para tolerar altas/bajas durante el aviso. */
    fun notifyListeners(canLoadAds: Boolean) {
        listeners.toList().forEach { listener -> listener.onConsentStateChanged(canLoadAds) }
    }
}
