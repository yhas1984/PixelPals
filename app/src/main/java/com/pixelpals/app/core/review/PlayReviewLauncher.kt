package com.pixelpals.app.core.review

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.core.net.toUri
import com.pixelpals.app.BuildConfig
import java.time.Instant
import java.time.ZoneId

/** Keep the existing installation budget across updates. A debug preview never uses this store. */
internal class ReviewInvitationStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("pixelpals_review_prompt", Context.MODE_PRIVATE)

    fun read(): ReviewPromptState = ReviewPromptState(
        lastRequestedAt = preferences.getLong("last_requested_at", 0L),
        lastVersionCode = preferences.getLong("last_version_code", 0L),
        requestCount = preferences.getInt("request_count", 0),
        stopped = preferences.getBoolean("stopped", false),
    )

    /** UI calls are serialized on the main thread. Charge only a successfully attached dialog. */
    fun recordShown(at: Long) {
        val count = read().requestCount
        preferences.edit {
            putLong("last_requested_at", at)
            putLong("last_version_code", BuildConfig.VERSION_CODE.toLong())
            putInt("request_count", count + 1)
        }
    }

    fun stop() = preferences.edit { putBoolean("stopped", true) }
}

class PendingReviewMomentStore(context: Context) {
    data class PendingMoment(val moment: ReviewMoment, val petId: String, val eventAt: Long)

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun record(moment: ReviewMoment, petId: String, eventAt: Long = System.currentTimeMillis()) = synchronized(lock) {
        if (petId.isBlank() || eventAt <= 0L) return@synchronized
        // A delayed expedition callback must not displace a more recent desktop event.
        val current = preferences.getLong(KEY_EVENT_AT, 0L)
        if (current > eventAt && current <= System.currentTimeMillis()) return@synchronized
        preferences.edit {
            putString(KEY_MOMENT, moment.name)
            putString(KEY_PET_ID, petId)
            putLong(KEY_EVENT_AT, eventAt)
        }
    }

    fun peek(): PendingMoment? = synchronized(lock) {
        val name = preferences.getString(KEY_MOMENT, null)
        val moment = ReviewMoment.entries.firstOrNull { it.name == name } ?: return null
        val petId = preferences.getString(KEY_PET_ID, null) ?: return null
        PendingMoment(moment, petId, preferences.getLong(KEY_EVENT_AT, 0L))
    }

    fun clear() = synchronized(lock) { preferences.edit { clear() } }

    fun clearIfSame(expected: PendingMoment) = synchronized(lock) {
        if (peek() == expected) clear()
    }

    fun consume(): PendingMoment? = synchronized(lock) { peek()?.also { clear() } }

    internal fun observe(onRecorded: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_EVENT_AT && peek() != null) onRecorded()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        val lock = Any()
        const val PREFERENCES: String = "pixelpals_pending_review_moment"
        const val KEY_MOMENT: String = "moment"
        const val KEY_PET_ID: String = "pet_id"
        const val KEY_EVENT_AT: String = "event_at"
    }
}

class ReviewUsageStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun current(): ReviewUsageState = ReviewUsageState(
        firstSessionAt = preferences.getLong(KEY_FIRST_SESSION_AT, 0L),
        lastSessionAt = preferences.getLong(KEY_LAST_SESSION_AT, 0L),
        sessionCount = preferences.getInt(KEY_SESSION_COUNT, 0),
        distinctDays = preferences.getInt(KEY_DISTINCT_DAYS, 0),
        lastDayKey = preferences.getLong(KEY_LAST_DAY_KEY, Long.MIN_VALUE),
    )

    /** Call when the app comes to the foreground; gaps decide new sessions. */
    fun recordSession(now: Long = System.currentTimeMillis()): ReviewUsageState {
        val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val next = ReviewUsageTracker.recordSession(current(), now, day)
        preferences.edit {
            putLong(KEY_FIRST_SESSION_AT, next.firstSessionAt)
            putLong(KEY_LAST_SESSION_AT, next.lastSessionAt)
            putInt(KEY_SESSION_COUNT, next.sessionCount)
            putInt(KEY_DISTINCT_DAYS, next.distinctDays)
            putLong(KEY_LAST_DAY_KEY, next.lastDayKey)
        }
        return next
    }

    private companion object {
        const val PREFERENCES: String = "pixelpals_review_usage"
        const val KEY_FIRST_SESSION_AT: String = "first_session_at"
        const val KEY_LAST_SESSION_AT: String = "last_session_at"
        const val KEY_SESSION_COUNT: String = "session_count"
        const val KEY_DISTINCT_DAYS: String = "distinct_days"
        const val KEY_LAST_DAY_KEY: String = "last_day_key"
    }
}

object PendingReviewMomentPolicy {
    fun isExpired(pending: PendingReviewMomentStore.PendingMoment, now: Long): Boolean =
        pending.eventAt !in 1..now || now - pending.eventAt > ReviewPromptPolicy.MOMENT_LIFETIME_MS
}

/** A direct, voluntary link to the public listing. Android cannot report a submitted review. */
internal object PlayReviewLauncher {
    fun openStoreListing(context: Context): Boolean {
        val packageName = if (BuildConfig.DEBUG) "com.pixelpals.app" else context.packageName
        fun open(uri: String): Boolean = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        return open("market://details?id=$packageName") ||
            open("https://play.google.com/store/apps/details?id=$packageName")
    }
}
