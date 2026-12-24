package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.hypot

/**
 * A return trip up Ginger's 3D cat tree using existing feline pounce/landing poses:
 * floor -> low cubby platform -> middle platform -> top perch -> floor.
 */
internal class GingerTreeVisit(val startX: Float, val startY: Float,
                               stage: PetStage = PetStage.ADULT,
                               private val takeoff: Float = GingerCatTree.TAKEOFF_X,
                               val rhythm: SignatureRhythm? = null,
                               val memory: FurnitureMemory = FurnitureMemory()) {
    private val kitten: Boolean = stage == PetStage.BABY
    private var swingTime: Float = -1f
    val pompomDegrees: Float get() = if (swingTime < 0f) 0f else
        (if (kitten) 21f else 32f) * (rhythm?.amplitude ?: 1f) * (1f + .22f * memory.intensity) * sin(8.5f * swingTime) * exp(-1.45f * swingTime)
    val supported: Boolean get() = !onFloor && !isAirborne

    enum class Phase {
        APPROACH, COIL, ASCEND_LOW, LAND_LOW, COIL_LOW, ASCEND_MID, LAND_MID,
        COIL_MID, ASCEND_TOP, LAND_TOP, PERCH, COIL_TOP, DESCEND, LAND_FLOOR, RETURN, DONE,
    }

    var phase: Phase = Phase.APPROACH
        private set
    var elapsed: Float = 0f
        private set
    var x: Float = startX
        private set
    var y: Float = startY
        private set

    private val approachDuration = GroundGait.duration(
        hypot(startX - takeoff, startY - GingerCatTree.FLOOR_Y),
        85f,
        .8f,
    )
    val isAirborne: Boolean
        get() = phase == Phase.ASCEND_LOW || phase == Phase.ASCEND_MID ||
            phase == Phase.ASCEND_TOP || phase == Phase.DESCEND
    val onFloor: Boolean
        get() = phase == Phase.APPROACH || phase == Phase.COIL ||
            phase == Phase.LAND_FLOOR || phase == Phase.RETURN || phase == Phase.DONE
    val facingLeft: Boolean
        get() = when (phase) {
            Phase.APPROACH -> takeoff < startX
            Phase.DESCEND, Phase.LAND_FLOOR, Phase.COIL_TOP -> false
            Phase.RETURN, Phase.DONE -> startX < takeoff
            else -> true
        }
    val clip: String
        get() = when (phase) {
            Phase.APPROACH, Phase.RETURN -> "walk"
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP,
            Phase.ASCEND_LOW, Phase.ASCEND_MID, Phase.ASCEND_TOP, Phase.DESCEND -> "pounce"
            Phase.LAND_MID -> if (elapsed < .27f) "land" else "groom"
            Phase.PERCH -> if (elapsed in .7f..1.7f) "groom" else "idle"
            Phase.LAND_LOW, Phase.LAND_TOP, Phase.LAND_FLOOR -> "land"
            else -> "idle"
        }
    val clipSeconds: Float
        get() = when (phase) {
            Phase.APPROACH -> hypot(x - startX, y - startY) / 105f * .54f
            Phase.RETURN -> hypot(x - takeoff, y - GingerCatTree.FLOOR_Y) / 105f * .54f
            Phase.ASCEND_LOW, Phase.ASCEND_MID, Phase.ASCEND_TOP, Phase.DESCEND -> .13f
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP -> 0f
            // Both Ginger packs raise a paw on the second grooming frame (360 ms).
            Phase.LAND_MID -> if (elapsed < .27f) elapsed else .36f + elapsed - .27f
            Phase.PERCH -> if (elapsed in .7f..1.7f) elapsed - .7f else elapsed
            else -> elapsed
        }

    fun advance(delta: Float) {
        if (phase == Phase.DONE) return
        val dt = delta.coerceIn(0f, .1f)
        elapsed += dt
        if (swingTime >= 0f) swingTime += dt
        else if (phase == Phase.LAND_MID && elapsed >= .27f) swingTime = 0f
        val duration = when (phase) {
            Phase.APPROACH, Phase.RETURN -> approachDuration
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP -> .35f
            Phase.ASCEND_LOW -> (if (kitten) .94f else .85f) + (takeoff - GingerCatTree.TAKEOFF_X) / 460f
            Phase.ASCEND_MID -> .6f
            Phase.ASCEND_TOP -> .6f
            Phase.LAND_MID -> if (kitten) 1.58f else 1.32f
            Phase.LAND_LOW, Phase.LAND_TOP, Phase.LAND_FLOOR -> .3f
            Phase.PERCH -> (when (rhythm) {
                SignatureRhythm.GENTLE -> 4.5f
                SignatureRhythm.LIVELY -> 2.2f
                else -> 3f
            }) / memory.tempo
            Phase.DESCEND -> 1.1f
            Phase.DONE -> return
        }
        val t = (elapsed / duration).coerceIn(0f, 1f)
        val smooth = GroundGait.progress(elapsed, duration)
        when (phase) {
            Phase.APPROACH -> {
                x = lerp(startX, takeoff, smooth)
                y = lerp(startY, GingerCatTree.FLOOR_Y, smooth)
            }
            Phase.RETURN -> {
                x = lerp(takeoff, startX, smooth)
                y = lerp(GingerCatTree.FLOOR_Y, startY, smooth)
            }
            Phase.ASCEND_LOW -> jump(takeoff, GingerCatTree.FLOOR_Y, GingerCatTree.LOW_X, GingerCatTree.LOW_Y, t, 70f)
            Phase.ASCEND_MID -> jump(GingerCatTree.LOW_X, GingerCatTree.LOW_Y, GingerCatTree.MID_X, GingerCatTree.MID_Y, t, 45f)
            Phase.ASCEND_TOP -> jump(GingerCatTree.MID_X, GingerCatTree.MID_Y, GingerCatTree.TOP_X, GingerCatTree.TOP_Y, t, 55f)
            Phase.DESCEND -> jump(GingerCatTree.TOP_X, GingerCatTree.TOP_Y, takeoff, GingerCatTree.FLOOR_Y, t, 110f)
            Phase.LAND_LOW -> { x = GingerCatTree.LOW_X; y = GingerCatTree.LOW_Y }
            Phase.LAND_MID -> { x = GingerCatTree.MID_X; y = GingerCatTree.MID_Y }
            Phase.LAND_TOP -> { x = GingerCatTree.TOP_X; y = GingerCatTree.TOP_Y }
            Phase.LAND_FLOOR -> { x = takeoff; y = GingerCatTree.FLOOR_Y }
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP, Phase.PERCH -> Unit
            Phase.DONE -> return
        }
        if (t >= 1f) {
            phase = Phase.entries[phase.ordinal + 1]
            elapsed = 0f
        }
    }

    private fun jump(fromX: Float, fromY: Float, toX: Float, toY: Float, t: Float, arc: Float) {
        x = lerp(fromX, toX, t)
        y = lerp(fromY, toY, t) - 4f * arc * t * (1f - t)
    }

    private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t
}