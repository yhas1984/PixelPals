package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.sin

/** A null chapter keeps the original, independent outing. */
internal enum class InstinctChapter { DISCOVERY, PRACTICE, SHARED_PRACTICE, CONFIDENCE }

/** Four curiosity poses in the approved Taro atlas. */
internal object TaroPinwheel {
    const val STEP = .36f
    const val WATCH = 4 * STEP
    const val DEGREES_PER_SECOND = 190f

    /** Absolute rotation lets both hosts draw the same gust even if a frame is skipped. */
    fun angle(seconds: Float, chapter: InstinctChapter?, ritualStage: PetStage? = null): Float {
        val t: Float = (seconds / WATCH).coerceIn(0f, 1f)
        if (ritualStage != null) {
            val arc: Float = if (ritualStage == PetStage.BABY) 90f else 135f
            return arc * (GroundGait.progress(t, .38f) + 1.5f * GroundGait.progress(t - .50f, .50f))
        }
        return when (chapter) {
            InstinctChapter.DISCOVERY -> 48f * sin(t * Math.PI.toFloat())
            InstinctChapter.PRACTICE -> 180f * GroundGait.progress(t, 1f)
            InstinctChapter.SHARED_PRACTICE -> 360f * GroundGait.progress(t, 1f)
            InstinctChapter.CONFIDENCE -> 540f * GroundGait.progress(t, 1f)
            null -> DEGREES_PER_SECOND * seconds
        }
    }
}

/** Time spent awake and available, never wall time. Wait for a planted pose before starting. */
internal class InstinctClock private constructor(private val pet: PetType, private val random: PetRandom) {
    val idle: IdleActivities = IdleActivities(pet, random)
    private val initialVariation: Float = random.nextFloat()
    private var remaining: Float = 8f + 6f * initialVariation
    var hasStarted: Boolean = false
        private set

    /** A ready reply can use the opening pause, never a later outing's cooldown. */
    fun prepareFirstReply(): Float {
        if (hasStarted) return 0f
        remaining = minOf(remaining, SETTLE_SECONDS + 2f * initialVariation)
        return remaining.coerceAtLeast(0f)
    }

    // A hidden surface stops ticking, so it cannot report its unavailability via due().
    fun onHostHidden(): Unit = deferUntilSettled()

    private fun deferUntilSettled(): Unit {
        remaining = maxOf(remaining, SETTLE_SECONDS)
    }

    fun due(dt: Float, available: Boolean): Boolean {
        if (!available) {
            deferUntilSettled()
            return false
        }
        remaining -= dt.coerceIn(0f, .1f)
        return remaining <= 0f
    }

    fun started() {
        hasStarted = true
        remaining = (if (pet == PetType.TARO) 50f else 32f) + random.nextFloat() * 24f
    }

    companion object {
        private const val SETTLE_SECONDS: Float = 5f
        fun supportsContinuity(pet: PetType): Boolean =
            pet == PetType.MOKI || pet == PetType.TARO || pet == PetType.PATITO ||
                FlightGesture.supports(pet) || PauseGesture.supports(pet)

        fun supportsRituals(pet: PetType): Boolean = supportsContinuity(pet)

        fun create(pet: PetType, random: PetRandom): InstinctClock? =
            if (supportsContinuity(pet)) InstinctClock(pet, random) else null
    }
}

/** A longer look for hatchlings. The strike itself uses the same timing as a tap. */
internal class MokiHunt(stage: PetStage, chapter: InstinctChapter? = null, ritual: Boolean = false) {
    private val lookout: Float = if (!ritual) 0f else if (stage == PetStage.BABY) 1.8f else 1.35f
    private val watch = (if (stage == PetStage.BABY) 1.15f else .78f) +
        if (chapter == InstinctChapter.SHARED_PRACTICE) .38f else 0f
    private var seconds = -lookout
    private val noticeOnly: Boolean = chapter == InstinctChapter.DISCOVERY
    private val escapes: Boolean = noticeOnly || chapter == InstinctChapter.PRACTICE
    val approach: Float get() {
        if (seconds < 0f) {
            val t: Float = 1f + seconds / lookout
            return .78f * (GroundGait.progress(t, .48f) - GroundGait.progress(t - .48f, .52f))
        }
        val inward: Float = GroundGait.progress(seconds, watch)
        if (!escapes) return inward
        val retreat: Float = GroundGait.progress((seconds - watch + .10f).coerceAtLeast(0f), .59f)
        return inward * (if (noticeOnly) .62f else 1f) * (1f - retreat)
    }
    val opacity: Float get() = if (escapes) ((watch + .53f - seconds) / .25f).coerceIn(0f, 1f) else 1f
    val frame: Int get() = when {
        seconds < -lookout * .64f -> 3
        seconds < -lookout * .26f -> 2
        seconds < 0f -> 0
        seconds < watch * .45f -> 1
        noticeOnly -> if (seconds < watch + .20f) 2 else 3
        seconds < watch -> MOKI_TONGUE_AIM
        else -> mokiStrikeFrame(seconds - watch)
    }
    val insectVisible: Boolean get() = if (escapes) opacity > 0f else seconds < watch + .16f
    fun advance(dt: Float): Boolean {
        seconds += dt.coerceIn(0f, .1f)
        return seconds < watch + .72f
    }
}

internal fun mokiStrikeFrame(seconds: Float): Int = when {
    seconds < .16f -> MOKI_TONGUE_AIM
    seconds < .31f -> 14
    seconds < .48f -> 15
    else -> 16
}

/** One short invitation, in logical ground coordinates. Only the flight arc changes altitude. */
internal class DuckHop(
    start: Float, left: Float, right: Float, size: Float, stage: PetStage, facingLeft: Boolean,
    headroom: Float,
    private val chapter: InstinctChapter? = null,
    private val roundTrip: Boolean = false,
) {
    private val reach: Float = when (chapter) {
        InstinctChapter.DISCOVERY -> 0f
        InstinctChapter.PRACTICE -> .54f
        InstinctChapter.SHARED_PRACTICE -> .78f
        else -> 1f
    }
    private val outboundLeft = if (reach == 0f) facingLeft else if (facingLeft) start - left >= size * .85f else right - start < size * .85f
    private val distance = size * reach * if (stage == PetStage.BABY) 1.05f else 1.42f
    private val height = minOf(headroom.coerceAtLeast(0f), size * reach * if (stage == PetStage.BABY) .32f else .44f)
    private val origin = start
    private val target = (start + if (outboundLeft) -distance else distance).coerceIn(left, right)
    private var seconds = 0f
    private val returnAt: Float = if (stage == PetStage.BABY) 2.12f else 1.85f
    private val returning: Boolean get() = roundTrip && seconds >= returnAt
    val leftward: Boolean get() = outboundLeft != returning
    private val leg: Float get() = if (returning) seconds - returnAt else seconds
    private val flight: Float get() = ((leg - .18f) / 1.08f).coerceIn(0f, 1f)
    val x: Float get() {
        val progress: Float = GroundGait.progress(flight, 1f).coerceIn(0f, 1f)
        return origin + (target - origin) * if (returning) 1f - progress else progress
    }
    val lift: Float get() = height * sin(flight * Math.PI.toFloat()).coerceAtLeast(0f)
    val frame: Int get() = when {
        leg < .18f -> 8
        chapter == InstinctChapter.DISCOVERY -> when {
            seconds < .53f -> 11
            seconds < .94f -> 6
            seconds < 1.26f -> 12
            else -> 8
        }
        flight < .94f -> if ((flight * 9).toInt() % 2 == 0) 4 else 9
        leg < 1.32f -> 6
        leg < 1.46f -> 7
        else -> 8
    }

    fun advance(dt: Float): Boolean {
        seconds += dt.coerceIn(0f, .1f)
        return seconds < 1.78f + if (roundTrip) returnAt else 0f
    }
}
