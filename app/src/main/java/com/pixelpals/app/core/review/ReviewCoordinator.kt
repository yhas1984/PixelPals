package com.pixelpals.app.core.review

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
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
    private val invitations = ReviewInvitationStore(activity)
    private var invitationVisible = false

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
        if (stopObserving == null || invitationVisible) return
        check?.cancel()
        val pending = store.peek() ?: return
        check = activity.lifecycleScope.launch {
            if (invitations.read().stopped) {
                store.clearIfSame(pending)
                return@launch
            }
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
            try {
                val home = AppServices.companions(activity).dao.getHome(pending.petId)
                val status = AppServices.repository(activity).getStatusSnapshot(pet)
                val usage = ReviewUsageStore(activity).current()
                val input = ReviewPromptInput(
                    moment = pending.moment,
                    firstSeenAt = listOfNotNull(home?.adoptedAt, usage.firstSessionAt).filter { it > 0L }.minOrNull() ?: 0L,
                    sessionCount = usage.sessionCount, distinctDays = usage.distinctDays,
                    bond = status.bond, careStreakDays = status.careStreakDays,
                    eventAt = pending.eventAt, petId = pending.petId,
                )
                present(pending, input)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                diagnostics.decision(ReviewDecision.BLOCKED)
                return@launch
            }
        }
    }

    private suspend fun present(pending: PendingReviewMomentStore.PendingMoment, input: ReviewPromptInput) {
        val policy = ReviewPromptPolicy()
        val decision = policy.evaluate(input, invitations.read(), System.currentTimeMillis())
        diagnostics.decision(decision)
        if (decision != ReviewDecision.READY) return
        val portrait = ReviewPortrait.load(activity)
        val now = System.currentTimeMillis()
        if (!ready() || pending != store.peek() || policy.evaluate(input, invitations.read(), now) != ReviewDecision.READY) {
            diagnostics.decision(ReviewDecision.BLOCKED)
            return
        }
        val invitation = ReviewInvitation(activity).show(portrait, onClose = { invitationVisible = false })
        if (invitation == null) {
            diagnostics.decision(ReviewDecision.BLOCKED)
            return
        }
        invitationVisible = true
        invitations.recordShown(now)
        store.clearIfSame(pending)
    }
}
