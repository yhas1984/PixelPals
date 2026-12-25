package com.pixelpals.app.core.review

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import android.content.Context
import android.text.format.DateFormat
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.edit
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import java.util.Date

/** A local snapshot, without account identifiers, review content or analytics. */
internal class ReviewDiagnostics(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pixelpals_review_status", Context.MODE_PRIVATE)

    fun decision(value: ReviewDecision) = prefs.edit {
        putString("decision", value.name)
        putLong("checked", System.currentTimeMillis())
    }

    private fun reason() = when (prefs.getString("decision", null)) {
        ReviewDecision.TOO_NEW.name -> R.string.review_new
        ReviewDecision.SESSIONS.name -> R.string.review_sessions
        ReviewDecision.DAYS.name -> R.string.review_days
        ReviewDecision.BOND.name -> R.string.review_bond
        ReviewDecision.INVALID_TIME.name -> R.string.review_invalid
        ReviewDecision.EXPIRED.name -> R.string.review_expired
        ReviewDecision.STREAK.name -> R.string.review_streak
        ReviewDecision.LIMIT.name -> R.string.review_limit
        ReviewDecision.COOLDOWN.name -> R.string.review_cooldown
        ReviewDecision.BLOCKED.name -> R.string.review_blocked
        ReviewDecision.READY.name -> R.string.review_ready
        else -> R.string.review_unchecked
    }

    internal fun summary(context: Context): String = with(context) {
        fun date(at: Long): String {
            val value = Date(at)
            return DateFormat.getDateFormat(this).format(value) + " " + DateFormat.getTimeFormat(this).format(value)
        }
        val usage = ReviewUsageStore(this).current()
        val state = ReviewInvitationStore(this).read()
        val checked = prefs.getLong("checked", 0L)
        val pending = PendingReviewMomentStore(this).peek()
        buildString {
            if (BuildConfig.DEBUG) appendLine(getString(R.string.review_simulated))
            appendLine(getString(R.string.review_counts, usage.sessionCount, usage.distinctDays,
                state.requestCount, ReviewPromptPolicy.MAX_REQUESTS))
            appendLine(getString(if (pending == null) R.string.review_empty else R.string.review_pending))
            if (checked > 0) appendLine(getString(R.string.review_check, date(checked)))
            appendLine(getString(reason()))
            if (state.lastRequestedAt > 0L) appendLine(getString(R.string.review_prior, date(state.lastRequestedAt)))
            val earliest = state.lastRequestedAt + ReviewPromptPolicy.REPEAT_DELAY_MS
            if (state.stopped) {
                appendLine(getString(R.string.review_stopped))
            } else if (state.requestCount >= ReviewPromptPolicy.MAX_REQUESTS) {
                appendLine(getString(R.string.review_limit))
            } else if (earliest > System.currentTimeMillis()) {
                appendLine(getString(R.string.review_next, date(earliest)))
            }
            appendLine()
            append(getString(R.string.review_disclaimer))
        }
    }

    fun show(activity: FragmentActivity) {
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.review_title)
            .setMessage(summary(activity))
            .setPositiveButton(android.R.string.ok, null)
        if (BuildConfig.DEBUG) dialog.setNeutralButton(R.string.review_preview) { _, _ ->
            activity.lifecycleScope.launch {
                val pet = try {
                    ReviewPortrait.load(activity)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(activity, R.string.home_error, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    ReviewInvitation(activity).show(pet, preview = true)
                }
            }
        }
        dialog.show()
    }
}
