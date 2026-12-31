package com.pixelpals.app.core.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.annotation.MainThread
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import com.pixelpals.app.BuildConfig

/** Keeps the UMP flow in one place so ads cannot bypass consent gating. */
class GoogleMobileAdsConsentManager private constructor(context: Context) {
    private val consentInformation = UserMessagingPlatform.getConsentInformation(context)
    private val listeners: ConsentStateListeners = ConsentStateListeners()
    internal var isShowingPrivacyOptions: Boolean = false
        private set
    private val update: ConsentUpdate = ConsentUpdate()
    internal val isGatheringConsent: Boolean get() = update.gathering
    private val pendingConsentCallbacks: MutableList<(FormError?) -> Unit> = mutableListOf()

    val canRequestAds: Boolean
        get() = consentInformation.canRequestAds()

    /**
     * True once UMP has actually resolved the consent state in this process
     * (or a previous one). Before that, [canRequestAds] can read true on a
     * fresh install that has never seen the consent form, so ads must wait
     * for this plus [canRequestAds] (QA 2.6.0: real App Open before UMP).
     */
    val isConsentResolved: Boolean
        get() = consentInformation.consentStatus != ConsentInformation.ConsentStatus.UNKNOWN

    val canLoadAds: Boolean
        get() = isConsentResolved && canRequestAds

    /**
     * True once this process has asked UMP for a consent update (and while
     * that request is in flight). Ads must not be requested before that
     * happens, even when a previous session left [canLoadAds] true.
     */
    val isConsentUpdateStarted: Boolean
        get() = update.started

    internal val rewardAccess: ConsentAccess
        get() = if (!BuildConfig.UMP_FLOW_ENABLED) ConsentAccess.RESTRICTED
            else update.access(canLoadAds, isShowingPrivacyOptions, isPrivacyOptionsRequired)

    @MainThread
    internal fun retryIfNeeded(activity: Activity, reconnected: Boolean): Unit {
        if (update.claimRetry(rewardAccess, SystemClock.elapsedRealtime(), reconnected)) {
            gatherConsent(activity) {}
        }
    }

    val isPrivacyOptionsRequired: Boolean
        get() = consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    /**
     * Registra un consumidor (banner de Tienda, App Open) para que reaccione
     * cuando termina la actualización de consentimiento o el formulario de
     * opciones de privacidad. El consumidor debe darse de baja en su
     * `onDestroyView`/cierre para no retener la vista.
     */
    @MainThread
    fun addListener(listener: ConsentStateListener) {
        listeners.add(listener)
    }

    @MainThread
    fun removeListener(listener: ConsentStateListener) {
        listeners.remove(listener)
    }

    @MainThread
    fun gatherConsent(activity: Activity, onComplete: (FormError?) -> Unit) {
        if (!BuildConfig.UMP_FLOW_ENABLED) {
            // Builds de pruebas instrumentadas: sin formulario UMP para que los
            // tests de UI no dependan de geografía, red ni estado de consentimiento.
            onComplete(null)
            return
        }
        // UMP guidance requires requesting an update on every app launch
        // (consent may have expired or the privacy form may be needed again).
        // A cached "canRequestAds" must not short-circuit that refresh.
        if (update.completed) {
            onComplete(null)
            return
        }
        pendingConsentCallbacks += onComplete
        if (isGatheringConsent) return
        update.begin()
        val parametersBuilder = ConsentRequestParameters.Builder()
        if (BuildConfig.DEBUG) {
            val debugSettingsBuilder = ConsentDebugSettings.Builder(activity)
            if (BuildConfig.UMP_TEST_DEVICE_ID.isNotBlank()) {
                debugSettingsBuilder.addTestDeviceHashedId(BuildConfig.UMP_TEST_DEVICE_ID)
            }
            if (BuildConfig.UMP_DEBUG_EEA) {
                debugSettingsBuilder.setDebugGeography(
                    ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
                )
            }
            parametersBuilder.setConsentDebugSettings(debugSettingsBuilder.build())
        }

        consentInformation.requestConsentInfoUpdate(
            activity,
            parametersBuilder.build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, ::completeConsent)
            },
            ::completeConsent,
        )
    }

    @MainThread
    private fun completeConsent(error: FormError?) {
        update.finish(error == null, SystemClock.elapsedRealtime())
        // Avisar primero a los consumidores (banner/App Open) para que retiren
        // o ajusten anuncios antes de que los callbacks de gatherConsent carguen.
        notifyConsentListeners()
        val callbacks: List<(FormError?) -> Unit> = pendingConsentCallbacks.toList()
        pendingConsentCallbacks.clear()
        callbacks.forEach { callback -> callback(error) }
    }

    @MainThread
    fun showPrivacyOptionsForm(activity: Activity, onComplete: (FormError?) -> Unit) {
        isShowingPrivacyOptions = true
        listeners.notifyListeners(false)
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            isShowingPrivacyOptions = false
            // Al cerrar el formulario la decisión pudo cambiar (retirada o
            // personalización); notificamos para retirar/recrear anuncios.
            notifyConsentListeners()
            onComplete(error)
        }
    }

    @MainThread
    private fun notifyConsentListeners() {
        listeners.notifyListeners(canLoadAds)
    }

    companion object {
        @Volatile
        private var instance: GoogleMobileAdsConsentManager? = null

        fun getInstance(context: Context): GoogleMobileAdsConsentManager {
            return instance ?: synchronized(this) {
                instance ?: GoogleMobileAdsConsentManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
