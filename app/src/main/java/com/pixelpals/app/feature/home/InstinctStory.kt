package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PauseChapters
import com.pixelpals.app.core.motion.PauseGesture

/** Only completed actions cross hosts. Positions, animation time and incomplete attempts stay local. */
internal class InstinctStory(
    private val store: SharedPreferences,
    private val pet: PetType,
    private val clock: () -> Long = System::currentTimeMillis,
) : PauseChapters {
    private val key: String = keyFor(pet)
    private val habits = SharedHabits(store, pet)
    private var previous: String? = null
    var chapter: InstinctChapter? = null
        private set
    private var encouraged: Boolean = false

    init {
        require(InstinctClock.supportsContinuity(pet))
    }

    override fun begin(afterPlay: Boolean, energy: Int): InstinctChapter? = synchronized(store) {
        if ((FlightGesture.supports(pet) && energy < FlightGesture.GENTLE_ENERGY) ||
            (PauseGesture.supports(pet) && energy < PauseGesture.STORY_ENERGY)) {
            cancel()
            return null
        }
        previous = store.getString(key, null)
        val now = clock()
        val normal = next(previous, now, afterPlay)
        encouraged = afterPlay || normal == InstinctChapter.PRACTICE && habits.recentlyPlayedTogether(now)
        chapter = if (encouraged && normal == InstinctChapter.PRACTICE) InstinctChapter.SHARED_PRACTICE else normal
        chapter
    }

    override fun finishPause(): PauseAccent? = finish()?.pauseAccent()

    override fun cancel(): Unit {
        chapter = null
        previous = null
        encouraged = false
    }

    /** Compare before saving so two views completing the same beat cannot advance twice. */
    fun finish(): EmotionalEffect? = synchronized(store) {
        val completed: InstinctChapter = chapter ?: return null
        val now: Long = clock()
        val celebrate: Boolean = encouraged || completed == InstinctChapter.CONFIDENCE
        val valid: Boolean = store.getString(key, null) == previous && next(previous, now, encouraged) == completed
        cancel()
        if (!valid) return null
        store.edit().putString(key, "${completed.name}:$now").apply()
        if (celebrate) EmotionalEffect(CompanionEmotion.CLOSE, .85f) else null
    }

    companion object {
        private const val HOUR_MS: Long = 3_600_000L
        internal fun keyFor(pet: PetType): String = "instinct_story_${pet.name}"

        internal fun next(record: String?, now: Long, afterPlay: Boolean = false): InstinctChapter? {
            val timestamp: Long = record?.substringAfter(':', "")?.toLongOrNull() ?: return InstinctChapter.DISCOVERY
            if (timestamp <= 0L || now < timestamp || now - timestamp >= 24 * HOUR_MS) return InstinctChapter.DISCOVERY
            return when (record.substringBefore(':')) {
                InstinctChapter.DISCOVERY.name -> if (afterPlay) InstinctChapter.SHARED_PRACTICE else InstinctChapter.PRACTICE
                InstinctChapter.PRACTICE.name, InstinctChapter.SHARED_PRACTICE.name -> InstinctChapter.CONFIDENCE
                InstinctChapter.CONFIDENCE.name -> if (now - timestamp < 6 * HOUR_MS) null else InstinctChapter.DISCOVERY
                else -> InstinctChapter.DISCOVERY
            }
        }
    }
}
