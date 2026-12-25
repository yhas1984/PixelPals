package com.pixelpals.app.core.review

import android.app.Activity
import android.content.Context
import android.text.format.DateFormat
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.edit
import com.google.android.play.core.review.testing.FakeReviewManager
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

    fun completed(success: Boolean) = prefs.edit {
        putLong("finished", System.currentTimeMillis())
        putBoolean("success", success)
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
        val state = SharedPreferencesReviewPromptStateStore(this, simulated = BuildConfig.DEBUG).read()
        val checked = prefs.getLong("checked", 0L)
        val finished = prefs.getLong("finished", 0L)
        val pending = PendingReviewMomentStore(this).peek()
        buildString {
            if (BuildConfig.DEBUG) appendLine(getString(R.string.review_simulated))
            appendLine(getString(R.string.review_counts, usage.sessionCount, usage.distinctDays,
                state.requestCount, ReviewPromptPolicy.MAX_REQUESTS))
            appendLine(getString(if (pending == null) R.string.review_empty else R.string.review_pending))
            if (checked > 0) appendLine(getString(R.string.review_check, date(checked)))
            appendLine(getString(reason()))
            if (finished > 0) {
                appendLine(getString(if (prefs.getBoolean("success", false)) R.string.review_done
                    else R.string.review_failed, date(finished)))
            } else if (state.lastRequestedAt > 0L) {
                appendLine(getString(R.string.review_prior, date(state.lastRequestedAt)))
            }
            val earliest = state.lastRequestedAt + ReviewPromptPolicy.REPEAT_DELAY_MS
            if (state.requestCount >= ReviewPromptPolicy.MAX_REQUESTS) {
                appendLine(getString(R.string.review_limit))
            } else if (earliest > System.currentTimeMillis()) {
                appendLine(getString(R.string.review_next, date(earliest)))
            }
            appendLine()
            append(getString(R.string.review_disclaimer))
        }
    }

    fun show(activity: Activity) {
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.review_title)
            .setMessage(summary(activity))
            .setPositiveButton(android.R.string.ok, null)
        if (BuildConfig.DEBUG) dialog.setNeutralButton(R.string.review_simulate) { _, _ ->
            simulate(activity)
        }
        dialog.show()
    }

    /** Exercise only the Play adapter. Never modify the automatic review budget or pending moment. */
    private fun simulate(activity: Activity) {
        val manager = FakeReviewManager(activity.applicationContext)
        manager.requestReviewFlow().onSuccessTask { info ->
            manager.launchReviewFlow(activity, info)
        }.addOnCompleteListener(activity) { task ->
            Toast.makeText(activity, if (task.isSuccessful) R.string.review_sim_ok else R.string.review_sim_error,
                Toast.LENGTH_LONG).show()
        }
    }
}
