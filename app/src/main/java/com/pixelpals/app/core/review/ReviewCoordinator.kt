package com.pixelpals.app.core.review

import android.os.SystemClock
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.review.testing.FakeReviewManager
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Only the foreground host may present Play UI. Desktop care only records a moment. */
internal class ReviewCoordinator(
    private val activity: FragmentActivity,
    private val screenReady: () -> Boolean,
) : DefaultLifecycleObserver {
    private val store = PendingReviewMomentStore(activity)
    private val diagnostics = ReviewDiagnostics(activity)
    private var stopObserving: (() -> Unit)? = null
    private var check: Job? = null
    private var retryAfter = 0L
    private var inFlight = false

    override fun onResume(owner: LifecycleOwner) {
        ReviewUsageStore(activity).recordSession()
        stopObserving = store.observe(::schedule)
        schedule()
    }

    override fun onPause(owner: LifecycleOwner) {
        stopObserving?.invoke()
        stopObserving = null
        check?.cancel()
    }

    private fun ready() = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
        !activity.isFinishing && !activity.isDestroyed && activity.hasWindowFocus() &&
        !activity.supportFragmentManager.isStateSaved && screenReady()

    fun schedule() {
        if (stopObserving == null || inFlight || SystemClock.elapsedRealtime() < retryAfter) return
        check?.cancel()
        val pending = store.peek() ?: return
        check = activity.lifecycleScope.launch {
            // Allow the result animation, app-open window and consent refresh to finish.
            delay(1800)
            for (attempt in 0 until 8) {
                if (ready()) break
                if (attempt == 0) diagnostics.decision(ReviewDecision.BLOCKED)
                delay(1000)
            }
            if (!ready() || pending != store.peek()) return@launch
            val pet = PetType.entries.firstOrNull { it.name.lowercase() == pending.petId }
            val now = System.currentTimeMillis()
            if (pet == null || PendingReviewMomentPolicy.isExpired(pending, now)) {
                diagnostics.decision(if (pet == null || pending.eventAt !in 1..now)
                    ReviewDecision.INVALID_TIME else ReviewDecision.EXPIRED)
                store.clearIfSame(pending)
                return@launch
            }
            val input = try {
                val home = AppServices.companions(activity).dao.getHome(pending.petId)
                val status = AppServices.repository(activity).getStatusSnapshot(pet)
                ReviewPromptInput(
                    moment = pending.moment, firstSeenAt = home?.adoptedAt ?: 0L,
                    bond = status.bond, careStreakDays = status.careStreakDays,
                    eventAt = pending.eventAt, petId = pending.petId,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                diagnostics.decision(ReviewDecision.BLOCKED)
                return@launch
            }
            present(pending, input)
        }
    }

    private fun present(pending: PendingReviewMomentStore.PendingMoment, input: ReviewPromptInput) {
        val app = activity.applicationContext
        val launcher = PlayReviewLauncher(
            app,
            stateStore = SharedPreferencesReviewPromptStateStore(app, simulated = BuildConfig.DEBUG),
            manager = if (BuildConfig.DEBUG) FakeReviewManager(app) else ReviewManagerFactory.create(app),
            canPresent = { ready() && pending == store.peek() },
            onDecision = diagnostics::decision,
        )
        inFlight = true
        val result = launcher.maybeLaunch(activity, input) { outcome ->
            inFlight = false
            when (outcome) {
                ReviewLaunchOutcome.SUCCEEDED -> {
                    diagnostics.completed(true)
                    store.clearIfSame(pending)
                }
                ReviewLaunchOutcome.FAILED -> {
                    diagnostics.completed(false)
                    retryAfter = SystemClock.elapsedRealtime() + 60_000L
                }
                ReviewLaunchOutcome.DEFERRED -> schedule()
            }
        }
        if (result != ReviewLaunchResult.STARTED) inFlight = false
    }
}
