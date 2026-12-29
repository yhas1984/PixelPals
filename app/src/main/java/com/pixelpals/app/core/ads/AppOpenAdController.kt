package com.pixelpals.app.core.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.appopen.AppOpenAd
import com.pixelpals.app.BuildConfig
import java.lang.ref.WeakReference

/** Process-scoped App Open manager driven by the application foreground lifecycle. */
class AppOpenAdController private constructor(context: Context) {
    private val applicationContext: Context = context.applicationContext
    private val consentManager: GoogleMobileAdsConsentManager =
        GoogleMobileAdsConsentManager.getInstance(applicationContext)
    private val launchPreferences = applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )
    private val launchGate: AppOpenLaunchGate = AppOpenLaunchGate()
    private val coldStartGate: AppOpenColdStartGate = AppOpenColdStartGate()
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
    private val consentListener: ConsentStateListener = ConsentStateListener { canLoadAds ->
        if (!canLoadAds) discardLoadedAd("consent revoked")
    }

    private var hasRegisteredLaunch: Boolean = false
    private var isLaunchEligible: Boolean = false
    private var hasShown: Boolean = false
    private var isLoading: Boolean = false
    private var isShowing: Boolean = false

    private var isMobileAdsInitialized: Boolean = false
    private var loadedAd: AppOpenAd? = null
    private var loadedAtMillis: Long = 0L
    private var currentActivity: WeakReference<Activity>? = null
    private var launchWindowOpen: Boolean = false
    private val closeLaunchWindowRunnable: Runnable = Runnable {
        closeLaunchWindow()
        Log.d(TAG, "Foreground window closed; discarding any unshown App Open ad")
    }

    init {
        // Un cambio de consentimiento (p. ej. retirada en Ajustes) invalida
        // cualquier App Open ya cargado: no debe mostrarse con el consentimiento
        // anterior.
        consentManager.addListener(consentListener)
    }

    private var reviewPauseUntil = 0L
    internal val blocksReview: Boolean
        get() = com.pixelpals.app.PetService.isRewardAdActive || launchWindowOpen || isShowing || consentManager.isGatheringConsent ||
            android.os.SystemClock.elapsedRealtime() < reviewPauseUntil

    val isShowingAd: Boolean
        get() = isShowing

    /**
     * Inicia la carga temprana solo si la ventana de arranque en frío ya está
     * abierta y el lanzamiento es elegible. Nunca carga en Application.onCreate
     * ni en vueltas desde background, donde el anuncio no podría mostrarse.
     */
    @MainThread
    fun preloadIfPossible() {
        if (!BuildConfig.APP_OPEN_ADS_ENABLED) {
            Log.d(TAG, "App Open disabled for this build")
            return
        }
        // UMP refresh is requested from the first resumed activity. Never
        // load ads in Application.onCreate before that request is issued.
        if (!consentManager.isConsentUpdateStarted) return
        if (!canRequestAd()) return
        initializeAndLoad()
    }

    @MainThread
    fun onActivityStarted(activity: Activity) {
        if (!isShowing) currentActivity = WeakReference(activity)
    }

    @MainThread
    fun onActivityResumed(activity: Activity) {
        if (!BuildConfig.ADS_ENABLED || isShowing) return
        currentActivity = WeakReference(activity)
        // UMP requires checking consent information at every app launch.
        // gatherConsent() starts that refresh once per process; only after
        // it has been requested may ads use a previous-session decision.
        consentManager.gatherConsent(activity) { error ->
            if (error != null) {
                Log.w(TAG, "Consent failed: ${error.errorCode} ${error.message}")
            }
            if (canRequestAd()) {
                initializeAndLoad()
                showIfReady()
            }
        }
        // UMP allows using the previous-session decision right after
        // requestConsentInfoUpdate() has been called (done by gatherConsent
        // above) while the refresh is still in flight. Solo cargamos si la
        // ventana de arranque en frío está abierta y es elegible; en vueltas
        // calientes o lanzamientos 1-2 no se pide ningún anuncio.
        if (canRequestAd()) {
            initializeAndLoad()
            showIfReady()
        }
    }

    @MainThread
    fun onActivityDestroyed(activity: Activity) {
        if (currentActivity?.get() === activity) currentActivity = null
    }

    /** Called only when the whole app process moves from background to foreground. */
    @MainThread
    fun onAppForegrounded() {
        if (!BuildConfig.APP_OPEN_ADS_ENABLED || hasShown || isShowing) return
        registerLaunchOnce()
        // Only a cold start may open the presentation window. Returning from
        // background is already an active session; never interrupt it with an ad.
        if (!coldStartGate.shouldOpenWindow()) return
        if (!isLaunchEligible) return
        openLaunchWindow()
        // Cargamos solo después de abrir la ventana elegible: antes se pedían
        // anuncios en vueltas calientes o lanzamientos no elegibles que nunca
        // podían mostrarse.
        preloadIfPossible()
        showIfReady()
    }

    @MainThread
    fun onAppBackgrounded() {
        closeLaunchWindow()
    }

    @MainThread
    fun onUserInteraction() {
        closeLaunchWindow()
    }

    internal fun pauseForReward() {
        onUserInteraction()
        reviewPauseUntil = android.os.SystemClock.elapsedRealtime() + 30_000L
    }

    private fun registerLaunchOnce() {
        if (hasRegisteredLaunch) return
        hasRegisteredLaunch = true
        val decision: AppOpenLaunchDecision = launchGate.register(
            launchPreferences.getInt(KEY_LAUNCH_COUNT, 0),
        )
        launchPreferences.edit().putInt(KEY_LAUNCH_COUNT, decision.launchCount).apply()
        isLaunchEligible = decision.isEligible
        Log.d(TAG, "Launch ${decision.launchCount}; eligible=${decision.isEligible}")
    }

    private fun openLaunchWindow() {
        launchWindowOpen = true
        mainHandler.removeCallbacks(closeLaunchWindowRunnable)
        mainHandler.postDelayed(closeLaunchWindowRunnable, LAUNCH_WINDOW_MS)
    }

    private fun closeLaunchWindow() {
        launchWindowOpen = false
        mainHandler.removeCallbacks(closeLaunchWindowRunnable)
        // La ventana es la única oportunidad de este proceso para mostrar el
        // anuncio; si se cierra (interacción, background o timeout), un anuncio
        // cargado o en carga ya no puede mostrarse y se descarta.
        discardLoadedAd("launch window closed")
    }

    private fun canRequestAd(): Boolean = AppOpenLoadPolicy.canLoad(
        adsEnabled = BuildConfig.APP_OPEN_ADS_ENABLED,
        canLoadAds = consentManager.canLoadAds,
        isLaunchEligible = isLaunchEligible,
        launchWindowOpen = launchWindowOpen,
        hasShown = hasShown,
        isShowing = isShowing,
    )

    private fun canKeepLoadedAd(): Boolean = AppOpenLoadPolicy.canUseLoadedAd(
        canLoadAds = consentManager.canLoadAds,
        isLaunchEligible = isLaunchEligible,
        launchWindowOpen = launchWindowOpen,
        hasShown = hasShown,
        isShowing = isShowing,
    )

    private fun initializeAndLoad() {
        if (!canRequestAd() || isLoading || isAdAvailable()) return
        if (isMobileAdsInitialized) {
            loadAd()
            return
        }
        isMobileAdsInitialized = true
        if (BuildConfig.DEBUG && BuildConfig.UMP_TEST_DEVICE_ID.isNotBlank()) {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf(BuildConfig.UMP_TEST_DEVICE_ID))
                    .build(),
            )
        }
        MobileAds.initialize(applicationContext) { mainHandler.post(::loadAd) }
    }

    private fun loadAd() {
        if (!canRequestAd() || isLoading || isAdAvailable()) return
        isLoading = true
        AppOpenAd.load(
            applicationContext,
            BuildConfig.ADMOB_APP_OPEN_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(appOpenAd: AppOpenAd) {
                    isLoading = false
                    if (!canKeepLoadedAd()) {
                        Log.d(TAG, "Discarded App Open ad loaded outside the launch window or after consent changed")
                        return
                    }
                    loadedAd = appOpenAd
                    loadedAtMillis = System.currentTimeMillis()
                    Log.d(TAG, "App Open loaded")
                    showIfReady()
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    isLoading = false
                    Log.w(TAG, "App Open failed: code=${adError.code} msg=${adError.message}")
                }
            },
        )
    }

    @MainThread
    private fun showIfReady() {
        if (!consentManager.canLoadAds) return
        if (!isAdAvailable()) return
        val activity: Activity = currentActivity?.get() ?: return
        val lifecycle = activity as? LifecycleOwner ?: return
        if (com.pixelpals.app.PetService.isRewardAdActive || !launchWindowOpen || !isLaunchEligible || hasShown || isShowing ||
            activity.isFinishing || activity.isDestroyed ||
            !lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) return

        val appOpenAd: AppOpenAd = loadedAd ?: return
        loadedAd = null
        loadedAtMillis = 0L
        hasShown = true
        isShowing = true
        closeLaunchWindow()
        appOpenAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                // Avoid a second modal immediately after the app-open ad.
                reviewPauseUntil = android.os.SystemClock.elapsedRealtime() + 30_000L
                isShowing = false
                Log.d(TAG, "App Open dismissed")
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowing = false
                Log.w(TAG, "App Open could not be shown: ${adError.message}")
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "App Open shown")
            }
        }
        appOpenAd.show(activity)
    }

    private fun discardLoadedAd(reason: String) {
        if (loadedAd != null) {
            loadedAd = null
            loadedAtMillis = 0L
            Log.d(TAG, "Discarded App Open ad: $reason")
        } else {
            loadedAtMillis = 0L
        }
    }

    private fun isAdAvailable(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (loadedAd == null) return false
        if (AppOpenAdFreshness.isFresh(loadedAtMillis, nowMillis)) return true
        loadedAd = null
        loadedAtMillis = 0L
        Log.d(TAG, "Discarded expired App Open ad")
        return false
    }

    companion object {
        private const val TAG: String = "AdMobAppOpen"
        private const val PREFERENCES_NAME: String = "app_open_ad_state"
        private const val KEY_LAUNCH_COUNT: String = "launch_count"
        private const val LAUNCH_WINDOW_MS: Long = 5_000L

        @Volatile
        private var instance: AppOpenAdController? = null

        fun getInstance(context: Context): AppOpenAdController =
            instance ?: synchronized(this) {
                instance ?: AppOpenAdController(context).also { instance = it }
            }
    }
}

internal object AppOpenAdFreshness {
    private const val MAX_AGE_MILLIS: Long = 4L * 60L * 60L * 1_000L

    fun isFresh(loadedAtMillis: Long, nowMillis: Long): Boolean {
        val ageMillis = nowMillis - loadedAtMillis
        return loadedAtMillis > 0L && ageMillis in 0 until MAX_AGE_MILLIS
    }
}
