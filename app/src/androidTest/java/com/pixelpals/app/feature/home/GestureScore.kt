package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** Absolute milliseconds. Coordinates in the same 384-square as BodyRig, clockwise radians. */
internal class GestureScore(val pet: PetType, val stage: PetStage) {
    val young = stage == PetStage.BABY
    val duration = when (pet) {
        PetType.CORGI -> 1300
        PetType.GINGER -> 1600
        PetType.LUMI -> 1500
        else -> error("No prototype for $pet")
    }
    var turn = 0f
    var sink = 0f
    var lean = 0f
    var tail = 0f
    var advance = 0f
    var first = 0f
    var second = 0f
    var gaze = 0f
    var t = 0
    var pressure = 0f
    private fun ease(start: Int, end: Int): Float {
        val x = ((t - start).toFloat() / (end - start)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
    private fun lift(start: Int, peak: Int, end: Int) = ease(start, peak) - ease(peak, end)

    fun seek(millis: Int) {
        t = millis.coerceIn(0, duration)
        when (pet) {
            PetType.CORGI -> {
                // Step, transfer weight to the far foreleg, two taps and a deliberate wait.
                val bow = ease(120, 420) - ease(if (young) 880 else 955, 1280)
                val tap = lift(335, 425, 515) + lift(530, 617, 695)
                val ask = ease(665, 815) - ease(1005, 1250)
                val returnStep = lift(975, 1100, 1230)
                first = 12f * lift(80, 175, 285) + (if (young) 14f else 17f) * tap + returnStep * 9f
                second = 6f * lift(201, 280, 343) + lift(920, 1020, 1115) * 5f
                advance = (if (young) 11f else 21f) * (ease(122, 313) - ease(1000, 1195))
                turn = (if (young) .133f else .197f) * bow - .14f * ask
                sink = bow * (if (young) 17f else 27f) - lift(0, 80, 145) * 5f - 4f * tap - 5f * ask
                lean = 4f * bow - 4f * tap
                tail = wave(if (young) 245 else 310) * .27f * (ease(0, 145) - ease(895, duration))
            }
            PetType.GINGER -> {
                // Each supporting leg stays on the floor. The shoulders move towards that leg.
                val beat = if (young) 680 else 340
                first = 0f
                second = 0f
                pressure = 0f
                for (i in 0 until if (young) 2 else 4) {
                    val start = 80 + beat * i
                    val up = lift(start, start + beat * 2 / 5, start + beat * 3 / 4)
                    if (i % 2 == 0) first += up else second += up
                    pressure += lift(start + beat / 2, start + beat * 4 / 5, start + beat + 50)
                }
                val side = first - second
                val settle = ease(0, 180) - ease(1360, duration)
                lean = side * (if (young) 10f else 9f)
                turn = -.058f * side
                sink = settle * 4f + 8f * pressure
                tail = .085f * wave(710) * settle
                first *= if (young) 21f else 18f
                second *= if (young) 21f else 18f
            }
            PetType.LUMI -> {
                val raise = ease(0, 325) - ease(365, 807)
                val sweep = ease(360, 825) - ease(903, 1350)
                val bow = lift(847, 1110, 1475)
                tail = if (young) -.107f * raise + .124f * sweep else -.145f * raise + .195f * sweep
                gaze = ease(74, 389) - ease(920, 1300)
                turn = .092f * gaze - (if (young) .038f else .152f) * bow
                lean = (if (young) 7f else 3f) * gaze - 3f * bow
                sink = -4f * raise + (if (young) 6f else 18f) * bow
            }
            else -> error("Unsupported")
        }
    }

    private fun wave(period: Int) = sin(t * 2 * PI / period).toFloat()
}
