package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter.CONFIDENCE
import com.pixelpals.app.core.motion.InstinctChapter.DISCOVERY
import com.pixelpals.app.core.motion.InstinctChapter.PRACTICE
import com.pixelpals.app.core.motion.InstinctChapter.SHARED_PRACTICE
import com.pixelpals.app.core.stage.PetStage

/** A gesture borrows the current hover. Positions are fractions of one source cell. */
internal class FlightGesture(
    val pet: PetType,
    val stage: PetStage,
    val gentle: Boolean,
    val chapter: InstinctChapter? = null,
    val ritual: Boolean = false,
) {
    private data class Beat(
        val frame: Int,
        val duration: Float,
        val x: Float = 0f,
        val lift: Float = 0f,
        val tilt: Float = 0f,
        val alpha: Float = 1f,
        val accents: Int = 0,
    )

    val baby: Boolean = stage == PetStage.BABY
    private val beats: List<Beat> = if (ritual) playtime() else when (pet) {
        PetType.BLOOP -> hideAndPeek()
        PetType.ANGEL -> shareLight()
        PetType.DIABLILLO -> kindle()
        else -> error("No flight gesture for $pet")
    }
    // The effect spans several poses. Changing the wing or face must not restart it.
    private val ritualDuration = if (ritual) beats.sumOf { it.duration.toDouble() }.toFloat() else 0f
    private var ritualTime = 0f
    val ritualProgress: Float get() = if (ritual) (ritualTime / ritualDuration).coerceIn(0f, 1f) else 0f
    private var index: Int = 0
    private var elapsed: Float = 0f
    private val current: Beat get() = beats[index]
    private val previous: Beat get() = beats[(index - 1).coerceAtLeast(0)]
    val frame: Int get() = current.frame
    val accents: Int get() = current.accents
    val phase: Float get() = (elapsed / current.duration).coerceIn(0f, 1f)
    val x: Float get() = interpolate(previous.x, current.x)
    val lift: Float get() = interpolate(previous.lift, current.lift)
    val tilt: Float get() = interpolate(previous.tilt, current.tilt)
    val alpha: Float get() = interpolate(previous.alpha, current.alpha)
    // The breathing poses face left in both native banks.
    val facesLeft: Boolean get() = facesLeft(pet, frame)

    private fun interpolate(start: Float, end: Float): Float {
        val t: Float = phase
        return start + (end - start) * t * t * (3f - 2f * t)
    }

    fun advance(dt: Float): Boolean {
        val step = dt.coerceIn(0f, .1f)
        if (ritual) ritualTime += step
        elapsed += step
        while (elapsed >= current.duration) {
            if (index == beats.lastIndex) return false
            elapsed -= current.duration
            index++
        }
        return true
    }

    private fun playtime(): List<Beat> = buildList {
        add(Beat(0, .22f))
        when (pet) {
            PetType.BLOOP -> {
                // Peek to either side as the bubbles rise, then lean in as they merge.
                add(Beat(1, .53f, -.052f, .025f, -7f))
                if (baby) add(Beat(4, .44f, -.018f, -.018f, -3f))
                else add(Beat(6, .38f, .012f, -.024f, 3f, .65f))
                add(Beat(1, .45f, .05f, .015f, 6f))
                add(Beat(5, if (baby) .94f else .78f, .024f, .052f, 4f))
                add(Beat(3, .46f, lift = .018f, tilt = -3f))
            }
            PetType.ANGEL -> {
                add(Beat(10, .53f, lift = -.015f))
                add(Beat(1, .29f, lift = .014f))
                if (baby) {
                    add(Beat(2, .23f))
                    add(Beat(1, .28f, lift = .016f))
                }
                add(Beat(8, .49f, lift = .03f))
                add(Beat(angelHoverFrame(stage, 3), .50f, lift = .035f))
                add(Beat(12, if (baby) .92f else .86f, lift = .018f))
            }
            PetType.DIABLILLO -> {
                add(Beat(1, .31f, lift = .032f))
                if (baby) {
                    add(Beat(7, .33f, tilt = -3f))
                    add(Beat(9, .28f, lift = .015f, tilt = 4f))
                }
                add(Beat(7, .61f, lift = -.018f, tilt = 2f))
                add(Beat(8, if (baby) .26f else .53f, if (baby) -.06f else -.022f,
                    if (baby) .055f else .02f, if (baby) 6f else 2f))
                add(Beat(9, 1.33f, lift = .02f, tilt = -3f))
            }
            else -> error("No flight ritual for $pet")
        }
        add(Beat(0, .34f))
    }

    // A shy ghost checks twice. Adults drift through a wisp and spring back.
    private fun hideAndPeek(): List<Beat> = buildList {
        add(Beat(0, .20f))
        add(Beat(1, if (baby) .52f else .36f, .055f, .02f, 7f))
        if (baby) add(Beat(4, .44f, -.03f, -.04f, -6f))
        when (chapter) {
            DISCOVERY -> add(Beat(1, .72f, .03f, .025f, 4f, accents = 1))
            PRACTICE -> {
                add(Beat(6, .48f, -.05f, -.03f, -3f, if (baby) .76f else .58f, accents = 2))
                add(Beat(4, .58f, -.02f, .015f, -4f))
            }
            SHARED_PRACTICE -> {
                add(Beat(6, .42f, -.06f, -.03f, -3f, if (baby) .65f else .44f, accents = 2))
                add(Beat(1, .32f, .045f, .045f, 5f))
                add(Beat(3, .64f, .02f, .03f, -4f, accents = 2))
            }
            CONFIDENCE, null -> if (!gentle) {
                add(Beat(6, if (baby) .36f else .51f, -.08f, -.045f, -3f, if (baby) .56f else .24f))
                add(Beat(if (baby) 1 else 2, if (chapter == CONFIDENCE) .58f else .28f,
                    .06f, .085f, 6f, accents = if (chapter == CONFIDENCE) 3 else 0))
                add(Beat(3, .46f, .02f, .025f, -4f))
            }
        }
        if (baby || gentle) add(Beat(5, .61f, .02f, .04f, 3f))
        add(Beat(0, .31f))
    }

    // The baby gathers one light with a second wing beat. Adults hold a blessing.
    private fun shareLight(): List<Beat> = buildList {
        add(Beat(0, .20f))
        add(Beat(1, .22f, lift = .045f))
        if (baby) {
            add(Beat(2, .21f, lift = .015f))
            add(Beat(1, .27f, lift = .065f))
        }
        add(Beat(10, if (baby) .46f else .72f, lift = -.03f))
        add(Beat(8, if (chapter == DISCOVERY) .86f else .38f, lift = .025f,
            accents = if (chapter == DISCOVERY) 1 else 0))
        when (chapter) {
            DISCOVERY -> Unit
            PRACTICE -> add(Beat(12, .68f, lift = .055f, accents = 1))
            SHARED_PRACTICE -> {
                add(Beat(12, .58f, lift = .05f, accents = 1))
                add(Beat(if (baby) 3 else 9, .8f, lift = .075f, accents = 2))
            }
            CONFIDENCE -> {
                add(Beat(if (baby) 12 else 9, 1.08f, lift = .08f, accents = if (baby) 2 else 3))
                add(Beat(8, .32f, lift = .055f))
            }
            null -> add(Beat(if (gentle || baby) 12 else 9, if (gentle) .62f else .94f, lift = .08f))
        }
        add(Beat(angelHoverFrame(stage, 3), .36f, lift = .035f))
        add(Beat(0, .32f))
    }

    // Babies hesitate and recoil. An adult sustains the flame. Near a plant or
    // lamp the imp only puffs its cheeks and lets the last ember escape.
    private fun kindle(): List<Beat> = buildList {
        add(Beat(0, .21f))
        add(Beat(1, .26f, lift = .045f))
        if (baby) {
            add(Beat(7, .39f, lift = -.018f, tilt = -3f))
            add(Beat(9, .30f, lift = .02f, tilt = 5f))
        }
        add(Beat(7, if (baby) .48f else .54f, lift = -.027f, tilt = 3f))
        if (chapter == SHARED_PRACTICE) {
            add(Beat(9, .42f, lift = .016f, tilt = -4f, accents = 1))
            add(Beat(7, .31f, lift = -.02f, tilt = 3f))
        }
        if (!gentle && chapter != DISCOVERY) {
            val duration = when (chapter) {
                PRACTICE -> if (baby) .18f else .28f
                SHARED_PRACTICE -> if (baby) .27f else .43f
                CONFIDENCE -> if (baby) .42f else .78f
                else -> if (baby) .27f else .56f
            }
            add(Beat(8, duration, if (baby) -.081f else -.035f,
                if (baby) .068f else .022f, if (baby) 7f else 2f))
        }
        add(Beat(9, if (baby) .48f else .68f, lift = .012f, tilt = -3f,
            accents = when (chapter) {
                CONFIDENCE -> 3
                SHARED_PRACTICE -> 2
                else -> 1
            }))
        add(Beat(0, .29f))
    }

    companion object {
        const val GENTLE_ENERGY: Int = 60

        fun ritual(pet: PetType, stage: PetStage): FlightGesture =
            FlightGesture(pet, stage, gentle = false, ritual = true)

        // Adult v4 cells 2 and 3 lose the centre of the halo. Cell 3 also
        // ends abruptly at the wing tips. Use the intact open-wing recovery pose.
        fun angelHoverFrame(stage: PetStage, frame: Int): Int = when {
            stage == PetStage.BABY -> frame
            frame == 2 -> 0
            frame == 3 -> 15
            else -> frame
        }

        fun facesLeft(pet: PetType, frame: Int): Boolean = pet == PetType.DIABLILLO && frame in 7..9

        fun spontaneous(pet: PetType, stage: PetStage, energy: Int, gentleNext: Boolean, afterPlay: Boolean,
                        chapter: InstinctChapter?): FlightGesture {
            val active = chapter?.takeIf { energy >= GENTLE_ENERGY }
            val gentle = active == DISCOVERY || active == null && (energy < GENTLE_ENERGY || gentleNext && !afterPlay)
            return FlightGesture(pet, stage, gentle, active)
        }

        fun supports(pet: PetType): Boolean =
            pet == PetType.BLOOP || pet == PetType.ANGEL || pet == PetType.DIABLILLO
    }
}
