package com.pixelpals.app.feature.rewards

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.*
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.PetService
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.AppOpenAdController
import com.pixelpals.app.core.ads.ConsentAccess
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.resume

internal val RewardKind.unitId: String get() = when (this) {
    RewardKind.COINS -> BuildConfig.REWARD_COINS_ID
    RewardKind.LOOK -> BuildConfig.REWARD_LOOK_ID
    RewardKind.AURORA -> BuildConfig.REWARD_AURORA_ID
    RewardKind.INVITE -> ""
}

internal data class OfferState(
    val status: RewardStatus? = null,
    val enabled: Set<RewardKind> = emptySet(),
    val loading: RewardKind? = null,
    val failed: RewardKind? = null,
    val presenting: Boolean = false,
    val offline: Boolean = false,
    val access: ConsentAccess = ConsentAccess.CHECKING,
    val otherFlow: Boolean = false,
    val coinFailure: VideoFailure? = null,
)

internal enum class VideoFailure { NETWORK, NO_FILL, UNEXPECTED_REWARD, LOAD }

internal fun videoLoadStep(code: Int): VideoStep = when (code) {
    AdRequest.ERROR_CODE_NETWORK_ERROR -> VideoStep.NETWORK
    AdRequest.ERROR_CODE_NO_FILL -> VideoStep.NO_FILL
    AdRequest.ERROR_CODE_INVALID_REQUEST -> VideoStep.INVALID_REQUEST
    else -> VideoStep.LOAD_ERROR
}

private val blockedUnits = mutableSetOf<RewardKind>()
private const val VIDEO_RETRY_MS: Long = 30_000L
private const val VIDEO_LOAD_TIMEOUT_MS: Long = 20_000L

// Discard the mismatched ad. A future coin request must validate its own reward from scratch.
private fun rejectUnit(kind: RewardKind): Unit {
    if (kind == RewardKind.COINS) {
        CoinVideo.unavailableUntil(SystemClock.elapsedRealtime() + VIDEO_RETRY_MS, VideoFailure.UNEXPECTED_REWARD)
    } else blockedUnits.add(kind)
}

internal val RewardKind.configured: Boolean get() = BuildConfig.ADS_ENABLED && BuildConfig.REWARDS_ENABLED &&
    unitId.isNotBlank() && this !in blockedUnits

/** Only an explicit tap can start a request. Leaving the offer revokes that tap. */
internal class RewardAds(private val store: StoreFragment) {
    private val app = store.requireContext().applicationContext
    private val consent = GoogleMobileAdsConsentManager.getInstance(app)
    private val open = AppOpenAdController.getInstance(app)
    private val mutable = MutableStateFlow(OfferState())
    val offers = mutable.asStateFlow()
    private var loadJob: Job? = null
    private var pending: VideoTrace? = null
    private var generation = 0
    private var retryAt = 0L
    private var statusJob: Job? = null
    private var look: PetLook? = null
    private var validated: PetLook? = null

    private var connected = false
    private var wasOnline: Boolean = false

    fun networkChanged(online: Boolean) {
        if (connected == online && mutable.value.offline == !online) return
        connected = online
        // Discard a pending load when the route disappears. A presented ad owns its reward callback.
        if (!online && !mutable.value.presenting) discard(VideoStep.NETWORK)
        mutable.value = mutable.value.copy(offline = !online)
        val reconnected: Boolean = online && wasOnline
        if (online) wasOnline = true
        refresh(reconnected)
    }

    private val otherFlow: Boolean get() = PetService.isBillingFlowActive || open.isShowingAd

    private fun permitted(): Boolean = connected && BuildConfig.REWARDS_ENABLED && BuildConfig.ADS_ENABLED &&
        consent.rewardAccess == ConsentAccess.READY && !otherFlow

    private fun earningActivity(): Activity? {
        if (!connected || !store.isResumed || store.getCurrentSection() != StoreSection.COINS ||
            otherFlow || PetService.isRewardAdActive ||
            mutable.value.presenting || mutable.value.loading != null || RewardCenter.saving.value > 0) return null
        val earning: View = store.view?.findViewById(R.id.earnContent) ?: return null
        if (!earning.isShown || !earning.hasWindowFocus()) return null
        return store.activity?.takeUnless { it.isFinishing || it.isDestroyed }
    }

    /** A privacy action must never prepare or present an ad, even on an immediate success. */
    fun recoverPrivacy(): Unit {
        val activity: Activity = earningActivity() ?: return
        when (consent.rewardAccess) {
            ConsentAccess.RETRY -> consent.gatherConsent(activity) {}
            ConsentAccess.OPTIONS -> consent.showPrivacyOptionsForm(activity) {}
            else -> Unit
        }
        refresh()
    }

    fun cancelPending(): Unit {
        if (mutable.value.loading == null && !mutable.value.presenting) return
        discard()
        refresh()
    }

    fun discard(reason: VideoStep = VideoStep.CANCELLED) {
        pending?.mark(reason)
        pending = null
        generation++
        loadJob?.cancel()
        loadJob = null
        statusJob?.cancel()
        mutable.value = OfferState(status = mutable.value.status, offline = !connected)
    }

    fun refresh(reconnected: Boolean = false) {
        if (!store.isResumed || store.view == null || !store.suppressBanner()) return
        val current = store.rewardLook(store.getStoreViewModel().uiState.value)
        if (look != current) {
            discard()
            mutable.value = OfferState(offline = !connected)
        }
        look = current
        statusJob?.cancel()
        statusJob = store.viewLifecycleOwner.lifecycleScope.launch {
            val state = try { RewardCenter.status(current) } catch (_: android.database.SQLException) { return@launch }
            if (consent.rewardAccess == ConsentAccess.RETRY && RewardKind.COINS.configured &&
                state.allows(RewardKind.COINS)) {
                earningActivity()?.let { consent.retryIfNeeded(it, reconnected) }
            }
            val enabled = RewardKind.entries.filter { it.configured && permitted() }.toMutableSet()
            if (RewardKind.LOOK in enabled && current != null && state.canTryLook && validated != current) {
                if (withContext(Dispatchers.IO) { current.prepare(app.assets) }) validated = current
                else enabled.remove(RewardKind.LOOK)
            }
            val now = SystemClock.elapsedRealtime()
            val failure: VideoFailure? = CoinVideo.failure()
            mutable.value = mutable.value.copy(status = state, enabled = enabled, access = consent.rewardAccess,
                otherFlow = otherFlow, coinFailure = failure,
                failed = if (failure != null) RewardKind.COINS else mutable.value.failed?.takeIf { now < retryAt })
        }
    }

    private fun unavailable(source: View, kind: RewardKind): VideoStep? {
        if (!connected) return VideoStep.NETWORK
        if (!kind.configured) return VideoStep.NOT_CONFIGURED
        if (consent.rewardAccess != ConsentAccess.READY) return VideoStep.ACCESS_CHANGED
        if (!store.isResumed || !store.suppressBanner() || !source.isShown || !source.hasWindowFocus() ||
            !source.getGlobalVisibleRect(android.graphics.Rect())) return VideoStep.CANCELLED
        if (PetService.isRewardAdActive || RewardCenter.saving.value > 0 || otherFlow) return VideoStep.BUSY
        val state = store.getStoreViewModel().uiState.value
        val status = mutable.value.status
        return when {
            state.activeOperation != null || state.isInitialLoading || state.isRefreshing -> VideoStep.BUSY
            look == null || look != store.rewardLook(state) -> VideoStep.CANCELLED
            kind == RewardKind.COINS && status?.coinLimitReached == true -> VideoStep.DAILY_LIMIT
            (status?.pause ?: 0) > 0 -> VideoStep.COOLDOWN
            kind !in mutable.value.enabled || status?.allows(kind) != true -> VideoStep.BLOCKED
            else -> null
        }
    }

    fun tap(kind: RewardKind, source: View, fitting: Boolean = false): Unit {
        val trace = VideoTrace(if (BuildConfig.DEBUG) RewardCenter.videos else null, kind, fitting)
        unavailable(source, kind)?.let { return trace.mark(it) }
        if (mutable.value.loading != null || mutable.value.presenting) return trace.mark(VideoStep.BUSY)
        if (kind == RewardKind.COINS && CoinVideo.waiting()) return trace.mark(VideoStep.RETRY_LATER)
        if (mutable.value.failed == kind && SystemClock.elapsedRealtime() < retryAt) return trace.mark(VideoStep.RETRY_LATER)
        val ticket: Int = ++generation
        pending = trace
        mutable.value = mutable.value.copy(loading = kind, failed = null)
        loadJob = store.viewLifecycleOwner.lifecycleScope.launch {
            val result: VideoResult? = loadVideo(source, kind, trace)
            if (ticket != generation) return@launch
            unavailable(source, kind)?.let { reason ->
                discard(reason)
                refresh()
                return@launch
            }
            when (result) {
                is VideoResult.Loaded -> present(kind, source, result.ad, trace)
                is VideoResult.Failed -> fail(kind, result.reason)
                null -> {
                    trace.mark(if (trace.requested) VideoStep.LOAD_TIMEOUT else VideoStep.INIT_TIMEOUT)
                    fail(kind)
                }
            }
        }
    }

    private suspend fun loadVideo(source: View, kind: RewardKind, trace: VideoTrace): VideoResult? = try {
        withTimeoutOrNull(VIDEO_LOAD_TIMEOUT_MS) {
            initializeAds(app)
            trace.mark(VideoStep.INITIALIZED)
            if (unavailable(source, kind) == null) requestVideo(app, kind, trace) else null
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        trace.mark(if (trace.requested) VideoStep.LOAD_ERROR else VideoStep.INIT_ERROR)
        VideoResult.Failed(VideoFailure.LOAD)
    }

    private fun present(kind: RewardKind, source: View, loaded: RewardedAd, trace: VideoTrace): Unit {
        val ticket: Int = ++generation
        mutable.value = mutable.value.copy(loading = null, presenting = true)
        val chosen: PetLook? = look
        // A reservation that commits after navigation must be released even if the view is gone.
        AppServices.applicationScope.launch {
            var reservationFailure = VideoStep.RESERVE_DENIED
            val token: String? = try {
                RewardCenter.reserve(kind, chosen)
            } catch (_: android.database.SQLException) {
                reservationFailure = VideoStep.RESERVE_ERROR
                null
            }
            if (ticket == generation) pending = null
            val activity: Activity? = store.activity
            val reason = when {
                ticket != generation -> VideoStep.CANCELLED
                token == null -> reservationFailure
                activity == null || activity.isFinishing || activity.isDestroyed || chosen != look -> VideoStep.CANCELLED
                else -> unavailable(source, kind)
            }
            if (reason != null || token == null || activity == null) {
                if (ticket == generation) {
                    trace.mark(reason ?: VideoStep.CANCELLED)
                    mutable.value = mutable.value.copy(presenting = false)
                    refresh()
                }
                if (token != null) RewardCenter.cancel(token)
                return@launch
            }
            // The ad Activity pauses the store. Only the presentation can close this trace now.
            trace.mark(VideoStep.RESERVED, receipt = token)
            AdPresentation(app, kind, token, mutable, trace).show(loaded, activity)
        }
    }

    private fun fail(kind: RewardKind, reason: VideoFailure = VideoFailure.LOAD) {
        pending = null
        generation++
        retryAt = SystemClock.elapsedRealtime() + VIDEO_RETRY_MS
        if (reason == VideoFailure.UNEXPECTED_REWARD) rejectUnit(kind)
        else if (kind == RewardKind.COINS) CoinVideo.unavailableUntil(retryAt, reason)
        mutable.value = mutable.value.copy(loading = null, failed = kind, coinFailure = CoinVideo.failure())
        AppServices.analytics(app).track("reward_unavailable", mapOf("kind" to kind.name, "reason" to reason.name))
        refresh()
    }
}

private sealed interface VideoResult {
    class Loaded(val ad: RewardedAd) : VideoResult
    class Failed(val reason: VideoFailure) : VideoResult
}

private suspend fun initializeAds(app: Context): Unit = suspendCancellableCoroutine { continuation ->
    MobileAds.initialize(app) { if (continuation.isActive) continuation.resume(Unit) }
}

private suspend fun requestVideo(app: Context, kind: RewardKind, trace: VideoTrace): VideoResult =
    suspendCancellableCoroutine { continuation ->
        val callback: RewardedAdLoadCallback = object : RewardedAdLoadCallback() {
            override fun onAdFailedToLoad(error: LoadAdError) {
                if (!continuation.isActive) return
                val step = videoLoadStep(error.code)
                trace.mark(step, error.code)
                val reason: VideoFailure = when (step) {
                    VideoStep.NETWORK -> VideoFailure.NETWORK
                    VideoStep.NO_FILL -> VideoFailure.NO_FILL
                    else -> VideoFailure.LOAD
                }
                continuation.resume(VideoResult.Failed(reason))
            }

            override fun onAdLoaded(loaded: RewardedAd) {
                if (!continuation.isActive) return
                trace.mark(VideoStep.LOADED)
                val item = loaded.rewardItem
                // The Google sample uses a fixed reward unrelated to our local test currency.
                val matches: Boolean = loaded.adUnitId == kind.unitId &&
                    (BuildConfig.DEBUG || item.amount == kind.amount && item.type == kind.currency)
                if (!matches) trace.mark(VideoStep.MISMATCH)
                continuation.resume(if (matches) VideoResult.Loaded(loaded)
                    else VideoResult.Failed(VideoFailure.UNEXPECTED_REWARD))
            }
        }
        val request = AdRequest.Builder().build()
        AppServices.analytics(app).track("reward_load", mapOf("kind" to kind.name))
        trace.mark(VideoStep.REQUEST)
        RewardedAd.load(app, kind.unitId, request, callback)
    }

/** Google inventory signals earned before dismissed. Never credit a click or a close. */
private class AdPresentation(
    val app: Context,
    val kind: RewardKind,
    val token: String,
    val offers: MutableStateFlow<OfferState>,
    val trace: VideoTrace,
) : FullScreenContentCallback() {
    private var earned = false
    private var closed = false

    fun show(ad: RewardedAd, activity: Activity) {
        AppOpenAdController.getInstance(app).pauseForReward()
        PetService.setRewardAdActive(true)
        ad.fullScreenContentCallback = this
        try {
            trace.mark(VideoStep.SHOW)
            ad.show(activity) { item ->
                if (!closed && !earned) {
                    earned = true
                    trace.mark(VideoStep.EARNED)
                    if (!BuildConfig.DEBUG && (item.amount != kind.amount || item.type != kind.currency)) {
                        trace.mark(VideoStep.MISMATCH)
                        rejectUnit(kind)
                    }
                    AppServices.applicationScope.launch { RewardCenter.deliver(token, kind, trace) }
                }
            }
        } catch (_: RuntimeException) {
            finish(R.string.reward_unavailable)
        }
    }

    override fun onAdShowedFullScreenContent() {
        if (!closed) trace.mark(VideoStep.SHOWN)
    }

    override fun onAdImpression() {
        if (closed) return
        trace.mark(VideoStep.IMPRESSION)
        AppServices.analytics(app).track("reward_impression", mapOf("kind" to kind.name))
    }
    override fun onAdFailedToShowFullScreenContent(error: AdError) = finish(R.string.reward_unavailable, error.code)
    override fun onAdDismissedFullScreenContent() = finish(R.string.reward_cancelled)

    private fun finish(message: Int, code: Int? = null) {
        if (closed) return
        closed = true
        trace.mark(if (message == R.string.reward_cancelled) VideoStep.CLOSED else VideoStep.SHOW_ERROR, code)
        PetService.setRewardAdActive(false)
        // Failed presentations may never pause the host Activity.
        offers.value = offers.value.copy(presenting = false)
        AppOpenAdController.getInstance(app).pauseForReward()
        if (!earned) {
            Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            AppServices.applicationScope.launch { RewardCenter.cancel(token) }
        }
    }
}
