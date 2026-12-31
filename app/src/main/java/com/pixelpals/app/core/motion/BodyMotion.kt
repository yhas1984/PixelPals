package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** Angles in radians, displacement in source units. All signals follow the visible pose clock. */
internal class BodyMotion(private val pet: PetType, private val stage: PetStage) {
    var nod: Float = 0f
        private set
    var dip: Float = 0f
        private set
    var wag: Float = 0f
        private set
    var flick: Float = 0f
        private set
    var breath: Float = 0f
        private set
    var pawLift: Float = 0f
        private set
    var tuck: Float = 0f
        private set

    fun sample(frame: Int, elapsed: Float, energy: Int, bond: Int, gesture: String? = null, suspension: Float = 1f): Unit {
        val t: Float = elapsed.coerceAtLeast(0f)
        val vigor: Float = (.55f + energy.coerceIn(0, 100) * .004f + bond.coerceIn(0, 100) * .002f)
        val pace: Float = if (stage == PetStage.BABY) 1.18f else 1f
        val cycle: Float = t * pace % 3.4f
        breath = 2.8f * pulse(cycle, 3.4f)
        flick = .15f * twitch(cycle - .12f, .52f)
        dip = 0f
        nod = 0f
        wag = 0f
        pawLift = 0f
        tuck = 0f
        when (pet) {
            PetType.CORGI -> corgi(frame, t, cycle, gesture)
            PetType.GINGER -> ginger(frame, t, cycle, gesture)
            PetType.LUMI -> lumi(frame, t, cycle)
            else -> Unit
        }
        if (gesture == "followToy" && pet == PetType.CORGI && frame == 0) {
            val gaze = suspension.coerceIn(-1f, 1f)
            nod = .15f * gaze
            dip = 6f * gaze
            wag = .18f * twitch(t, 1.48f, 3)
        } else if (gesture == "offer" && pet == PetType.CORGI) {
            dip -= 12f * suspension
            nod += .12f * suspension
        } else if (gesture == "sniff" || gesture == "shake" || gesture == "drowsy") {
            signal(gesture, t)
        } else if (gesture == "carry") {
            val ease: Float = (t / .22f).coerceIn(0f, 1f) * suspension
            pawLift = ease * 12f
            if (pet == PetType.CORGI) {
                val beat: Float = t * pace
                tuck = ease * (if (stage == PetStage.BABY) 1f else .85f)
                pawLift = 12f * tuck * sin(beat * 10f)
                wag = .18f * sin(beat * 12f) * ease
                nod = (-.045f + .045f * sin(beat * 6f)) * ease
                flick = .12f * sin(beat * 8f) * ease
            }
            dip = if (pet == PetType.GINGER) ease * 8f else 0f
        } else if (gesture == "launch") {
            dip = 6f * pulse(t, .18f)
            flick = -.105f * pulse(t, .18f)
        }
        nod *= vigor
        dip *= vigor
        wag *= vigor
        flick *= vigor
        breath *= vigor
        pawLift *= vigor
    }

    private fun signal(gesture: String, t: Float): Unit {
        val side: Float = if (pet == PetType.CORGI) 1f else -1f
        val lift: Float = pulse(t - .15f, 1.65f)
        wag *= .45f
        when (gesture) {
            "sniff" -> {
                val nose: Float = pulse(t - .18f, .52f) + pulse(t - .84f, .63f)
                nod = .095f * side * nose
                dip = 12f * nose
                flick = .14f * twitch(t - .08f, .42f)
            }
            "shake" -> {
                val shake: Float = twitch(t - .18f, 1.55f, 3)
                nod = .114f * shake
                flick = -.16f * twitch(t - .24f, 1.6f, 3)
                wag = -.09f * shake
                dip = 4f * lift
            }
            "drowsy" -> {
                nod = side * .09f * pulse(t, 3.2f)
                dip = 14f * pulse(t, 3.2f)
                flick = 0f
                wag = 0f
            }
        }
    }

    private fun corgi(frame: Int, t: Float, cycle: Float, gesture: String?): Unit {
        if (gesture == "offer") {
            val invite = pulse(t, 1.52f)
            nod = .13f * twitch(t, 1.52f)
            dip = -11f * invite + 7f * twitch(t, 1.52f, 2)
            flick = .18f * twitch(t, .62f)
            return
        }
        if (gesture == "brace" || gesture == "land") {
            val bend: Float = pulse(t, if (gesture == "land") .32f else .52f)
            dip = 10f * bend
            nod = .06f * bend
            wag = .19f * sin(t * 15f)
            flick = -.18f * bend
            return
        }
        if (gesture == "wag") {
            wag = .26f * twitch(t, 1.65f, 4)
            nod = -.085f * pulse(t, 1.4f)
            return
        }
        if (gesture == "bow" && stage == PetStage.ADULT) {
            val bend: Float = pulse(t, .5f)
            dip = 16f * bend
            nod = .115f * bend
            wag = .28f * twitch(t, .5f)
            flick = -.12f * twitch(t, .45f)
            return
        }
        when (frame) {
            22 -> {
                nod = -.145f * pulse(t, .5f)
                flick = .12f * twitch(t - .08f, .36f)
            }
            2 -> {
                dip = 8f * pulse(t, .46f)
                nod = .055f * pulse(t, .46f)
                wag = .28f * twitch(t, .5f)
            }
            else -> {
                wag = .24f * twitch(cycle, 1.2f, 2)
                nod = -.065f * pulse(cycle - .3f, 1.32f)
            }
        }
    }

    private fun ginger(frame: Int, t: Float, cycle: Float, gesture: String?): Unit {
        if (frame == 16) {
            nod = .105f * pulse(t - .19f, .57f)
            flick = -.16f * twitch(t - .2f, .52f)
            return
        }
        val tailTime: Float = if (gesture == "tail") t else cycle
        val tailDuration: Float = if (stage == PetStage.BABY) 1.25f else 1.65f
        wag = (if (gesture == "tail") .19f else .09f) * pulse(tailTime, tailDuration)
        flick = -.18f * twitch(if (gesture == "ear") t else cycle - .42f, .64f)
        nod = -.07f * pulse(cycle - .08f, 1.16f)
    }

    private fun lumi(frame: Int, t: Float, cycle: Float): Unit {
        if (frame >= 24) {
            nod = -.09f * pulse(t - .1f, 1.58f)
            dip = 6f * pulse(t - .65f, 1.05f)
            flick = .15f * twitch(t - .2f, .6f)
            // The raised paw passes in front of the cheek. Keep this contact fixed.
            if (frame == 26) breath = 0f
        } else {
            nod = .082f * pulse(cycle - .28f, 1.56f)
            dip = 3f * pulse(cycle - 1.8f, 1.1f)
        }
        wag = .072f * twitch(cycle - .24f, 2.95f)
    }

    private fun pulse(t: Float, duration: Float): Float {
        if (t <= 0f || t >= duration) return 0f
        val lift: Float = sin(PI.toFloat() * t / duration)
        return lift * lift
    }

    private fun twitch(t: Float, duration: Float, cycles: Int = 1): Float =
        pulse(t, duration) * sin(2f * PI.toFloat() * cycles * t / duration)

    companion object {
        // Preserve the raised-paw and recovery beats. Only shorten the closed-eye hold.
        fun lumiGreetingFrame(seconds: Float): Int = when {
            seconds < 1.62f -> 0
            seconds < 1.8f -> 1
            seconds < 2.7f -> 2
            else -> 3
        }

        /** Keep the glance and the open-eyed recovery, then release the eyelids promptly. */
        fun lumiIdleFrame(seconds: Float): Int = when (seconds % 3.6f) {
            in 0f..<.90f -> 0
            in .90f..<1.69f -> 1
            in 1.69f..<1.87f -> 2
            else -> 3
        }
    }
}
