package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.hypot

/**
 * A return trip up Ginger's 3D cat tree using existing feline pounce/landing poses:
 * floor -> low cubby platform -> middle platform -> top perch -> floor.
 */
internal class GingerTreeVisit(val startX: Float, val startY: Float) {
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
        hypot(startX - GingerCatTree.TAKEOFF_X, startY - GingerCatTree.FLOOR_Y),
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
            Phase.APPROACH -> GingerCatTree.TAKEOFF_X < startX
            Phase.DESCEND, Phase.LAND_FLOOR, Phase.COIL_TOP -> false
            Phase.RETURN, Phase.DONE -> startX < GingerCatTree.TAKEOFF_X
            else -> true
        }
    val clip: String
        get() = when (phase) {
            Phase.APPROACH, Phase.RETURN -> "walk"
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP,
            Phase.ASCEND_LOW, Phase.ASCEND_MID, Phase.ASCEND_TOP, Phase.DESCEND -> "pounce"
            Phase.LAND_LOW, Phase.LAND_MID, Phase.LAND_TOP, Phase.LAND_FLOOR -> "land"
            else -> "idle"
        }
    val clipSeconds: Float
        get() = when (phase) {
            Phase.APPROACH -> hypot(x - startX, y - startY) / 105f * .54f
            Phase.RETURN -> hypot(x - GingerCatTree.TAKEOFF_X, y - GingerCatTree.FLOOR_Y) / 105f * .54f
            Phase.ASCEND_LOW, Phase.ASCEND_MID, Phase.ASCEND_TOP, Phase.DESCEND -> .13f
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP -> 0f
            else -> elapsed
        }

    fun advance(delta: Float) {
        if (phase == Phase.DONE) return
        elapsed += delta.coerceIn(0f, .1f)
        val duration = when (phase) {
            Phase.APPROACH, Phase.RETURN -> approachDuration
            Phase.COIL, Phase.COIL_LOW, Phase.COIL_MID, Phase.COIL_TOP -> .35f
            Phase.ASCEND_LOW -> .85f
            Phase.ASCEND_MID -> .6f
            Phase.ASCEND_TOP -> .6f
            Phase.LAND_LOW, Phase.LAND_MID, Phase.LAND_TOP, Phase.LAND_FLOOR -> .3f
            Phase.PERCH -> 3f
            Phase.DESCEND -> 1.1f
            Phase.DONE -> return
        }
        val t = (elapsed / duration).coerceIn(0f, 1f)
        val smooth = GroundGait.progress(elapsed, duration)
        when (phase) {
            Phase.APPROACH -> {
                x = lerp(startX, GingerCatTree.TAKEOFF_X, smooth)
                y = lerp(startY, GingerCatTree.FLOOR_Y, smooth)
            }
            Phase.RETURN -> {
                x = lerp(GingerCatTree.TAKEOFF_X, startX, smooth)
                y = lerp(GingerCatTree.FLOOR_Y, startY, smooth)
            }
            Phase.ASCEND_LOW -> jump(GingerCatTree.TAKEOFF_X, GingerCatTree.FLOOR_Y, GingerCatTree.LOW_X, GingerCatTree.LOW_Y, t, 70f)
            Phase.ASCEND_MID -> jump(GingerCatTree.LOW_X, GingerCatTree.LOW_Y, GingerCatTree.MID_X, GingerCatTree.MID_Y, t, 45f)
            Phase.ASCEND_TOP -> jump(GingerCatTree.MID_X, GingerCatTree.MID_Y, GingerCatTree.TOP_X, GingerCatTree.TOP_Y, t, 55f)
            Phase.DESCEND -> jump(GingerCatTree.TOP_X, GingerCatTree.TOP_Y, GingerCatTree.TAKEOFF_X, GingerCatTree.FLOOR_Y, t, 110f)
            Phase.LAND_LOW -> { x = GingerCatTree.LOW_X; y = GingerCatTree.LOW_Y }
            Phase.LAND_MID -> { x = GingerCatTree.MID_X; y = GingerCatTree.MID_Y }
            Phase.LAND_TOP -> { x = GingerCatTree.TOP_X; y = GingerCatTree.TOP_Y }
            Phase.LAND_FLOOR -> { x = GingerCatTree.TAKEOFF_X; y = GingerCatTree.FLOOR_Y }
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