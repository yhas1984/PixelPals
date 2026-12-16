package com.pixelpals.app.core.ads

/**
 * Política pura de carga de App Open: solo se pide un anuncio cuando la ventana
 * de arranque en frío está abierta y el lanzamiento es elegible, para no
 * solicitar anuncios que este proceso no podrá mostrar (L13/M6).
 */
internal object AppOpenLoadPolicy {
    fun canLoad(
        adsEnabled: Boolean,
        canLoadAds: Boolean,
        isLaunchEligible: Boolean,
        launchWindowOpen: Boolean,
        hasShown: Boolean,
        isShowing: Boolean,
    ): Boolean = adsEnabled && canLoadAds && isLaunchEligible && launchWindowOpen &&
        !hasShown && !isShowing

    /** Un anuncio cargado solo sirve mientras la misma ventana pueda mostrarlo. */
    fun canUseLoadedAd(
        canLoadAds: Boolean,
        isLaunchEligible: Boolean,
        launchWindowOpen: Boolean,
        hasShown: Boolean,
        isShowing: Boolean,
    ): Boolean = canLoadAds && isLaunchEligible && launchWindowOpen && !hasShown && !isShowing
}
