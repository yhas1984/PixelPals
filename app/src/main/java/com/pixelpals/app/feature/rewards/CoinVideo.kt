package com.pixelpals.app.feature.rewards

import android.os.SystemClock
import android.widget.Button
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.ConsentAccess
import com.pixelpals.app.core.ads.ConsentStateListener
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Informational entry points never load an ad or start a consent dialog. */
internal object CoinVideo {
    val configured: Boolean get() = RewardKind.COINS.configured
    private data class Retry(val at: Long, val reason: VideoFailure)
    private val retry: MutableStateFlow<Retry?> = MutableStateFlow(null)

    fun unavailableUntil(time: Long, reason: VideoFailure): Unit {
        retry.value = Retry(time, reason)
    }

    fun failure(): VideoFailure? = retry.value?.takeIf { it.at > SystemClock.elapsedRealtime() }?.reason
    fun waiting(): Boolean = failure() != null

    fun bindEntry(button: Button) {
        val amount = RewardKind.COINS.amount
        button.text = button.context.getString(R.string.video_entry, amount)
        button.contentDescription = button.context.getString(R.string.video_entry_description, amount)
    }

    fun observe(fragment: Fragment, render: (Boolean) -> Unit, network: ((Boolean) -> Unit)? = null) {
        if (!configured && (network == null || !RewardKind.entries.any { it.configured })) return
        val app = fragment.requireContext().applicationContext
        val owner = fragment.viewLifecycleOwner
        val consent = GoogleMobileAdsConsentManager.getInstance(fragment.requireContext())
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val changes = MutableStateFlow(0)
                val listener = ConsentStateListener { changes.value++ }
                consent.addListener(listener)
                try {
                    combine(RewardCenter.revision, changes, retry, RewardCenter.saving, rewardNetwork(app)) {
                        _, _, _, _, connected -> connected
                    }.collectLatest { connected ->
                        network?.invoke(connected)
                        if (!connected) {
                            render(false)
                            return@collectLatest
                        }
                        while (true) {
                            val status = try { RewardCenter.status(null) } catch (_: android.database.SQLException) { null }
                            val retryIn: Long = (retry.value?.at ?: 0L) - SystemClock.elapsedRealtime()
                            val permitted: Boolean = consent.rewardAccess == ConsentAccess.READY
                            render(status?.canPromoteVideo(configured, permitted, retryIn, RewardCenter.saving.value) == true)
                            val now = ZonedDateTime.now()
                            val midnight = Duration.between(now, now.toLocalDate().plusDays(1)
                                .atStartOfDay(now.zone)).toMillis()
                            val next = when {
                                status == null -> MINUTE
                                status.coinLimitReached -> midnight
                                status.busy -> 15_000L
                                else -> maxOf(status.pause, retryIn).takeIf { it > 0 } ?: midnight
                            }
                            delay(next.coerceAtLeast(1_000L))
                        }
                    }
                } finally {
                    consent.removeListener(listener)
                    network?.invoke(false)
                    render(false)
                }
            }
        }
    }
}
