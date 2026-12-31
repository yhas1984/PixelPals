package com.pixelpals.app

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopIceCream
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.PatitoRain
import com.pixelpals.app.core.visuals.PatitoSailor
import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Bundle
import android.view.Window
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.pixelpals.app.core.ads.AppOpenAdController
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.home.Other3dArtwork
import com.pixelpals.app.notifications.PetCareNotificationManager
import com.pixelpals.app.notifications.PetCareReminderPreferences

/** Application-level lifecycle bridge for App Open ads. */
class PixelPalsApplication : Application(), Application.ActivityLifecycleCallbacks,
    DefaultLifecycleObserver {

    private val appOpenAdController: AppOpenAdController by lazy {
        AppOpenAdController.getInstance(this)
    }
    private val growthStore: PetGrowthStore by lazy { PetGrowthStore(this) }

    override fun onCreate() {
        super<Application>.onCreate()
        // The stage must be readable synchronously from the first frame.
        PetStageRegistry.source = growthStore
        PatitoSailor.restore(this)
        PatitoRain.restore(this)
        BloopIllusionist.restore(this)
        BloopIceCream.restore(this)
        AtlasOutfit.restore(this)
        com.pixelpals.app.core.visuals.CorgiWardrobe.restore(this)
        com.pixelpals.app.core.visuals.GingerWardrobe.restore(this)
        com.pixelpals.app.core.visuals.LumiWardrobe.restore(this)
        com.pixelpals.app.core.visuals.TaroWardrobe.restore(this)
        com.pixelpals.app.core.visuals.MokiWardrobe.restore(this)
        // One-time compatibility migrations: explicit opt-in/enabled flags replace
        // the old implicit fallbacks without auto-enabling overlay or reminders on new installs.
        SelectedPetStore.migrateLegacyEnabledIfNeeded(this)
        PetCareReminderPreferences(this).migrateLegacyIfNeeded(this, PetCareNotificationManager.canNotify(this))
        com.pixelpals.app.feature.rewards.RewardCenter.start(this)
        registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        appOpenAdController.preloadIfPossible()
    }

    override fun onStart(owner: LifecycleOwner) {
        // Our own UI is in front: the overlay pet must not cover it
        // (QA 2.6.0), even without usage-access permission.
        com.pixelpals.app.feature.rewards.RewardCenter.resume()
        PetService.setOwnAppForeground(this, true)
        appOpenAdController.onAppForegrounded()
    }

    override fun onStop(owner: LifecycleOwner) {
        PetService.setOwnAppForeground(this, false)
        appOpenAdController.onAppBackgrounded()
    }

    override fun onActivityStarted(activity: Activity) {
        appOpenAdController.onActivityStarted(activity)
    }

    override fun onActivityResumed(activity: Activity) {
        installInteractionCallback(activity)
        appOpenAdController.onActivityResumed(activity)
    }

    private fun installInteractionCallback(activity: Activity): Unit {
        if (!activity.javaClass.name.startsWith("com.pixelpals.app.")) return
        val callback: Window.Callback = activity.window.callback ?: return
        if (callback is InteractionWindowCallback) return
        activity.window.callback = InteractionWindowCallback(callback) {
            appOpenAdController.onUserInteraction()
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        appOpenAdController.onActivityDestroyed(activity)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Older devices may request memory while both surfaces are still active.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) releaseUnusedArtwork()
    }

    @Deprecated("Legacy low-memory callback")
    override fun onLowMemory() {
        super.onLowMemory()
        releaseUnusedArtwork()
    }

    private fun releaseUnusedArtwork() {
        BaseBehavior.trimMemoryCaches()
        Other3dArtwork.trimMemory()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
