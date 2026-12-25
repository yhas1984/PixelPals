package com.pixelpals.app.feature.home

import androidx.annotation.StringRes
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.sin

/** Permanent furniture is part of the room, never an inventory item or a paid placement. */
internal data class SignatureSpot(val x: Float, val floor: Float, val width: Float) {
    val direction: Float = if (x < 500f) 1f else -1f
    fun contains(px: Float, py: Float): Boolean =
        px in (x - width * .46f)..(x + width * .46f) && py in (floor - width * .9f)..floor

    companion object {
        fun find(items: List<HomeDecorationEntity>): SignatureSpot {
            // Keep the walkable centre free. A full room still has its original corner.
            for (row in 0..2) for (column in intArrayOf(0, 4)) {
                if (items.none { it.column == column && it.row == row }) {
                    val above = items.any { it.column == column && it.row == row - 1 }
                    return SignatureSpot(HomeGrid.centerX(column).coerceIn(164f, 836f), HomeGrid.centerY(row) + 60f,
                        if (above) 134f else 202f)
                }
            }
            return SignatureSpot(894f, 746f, 108f)
        }

        @StringRes fun action(pet: PetType): Int = when (pet) {
            PetType.GINGER -> R.string.home_explore_tree
            PetType.CORGI -> R.string.home_disc
            PetType.LUMI -> R.string.home_glow_tree
            PetType.MOKI -> R.string.home_terrarium
            PetType.TARO -> R.string.home_water
            PetType.PATITO -> R.string.home_pond
            PetType.BLOOP -> R.string.home_wisp
            PetType.ANGEL -> R.string.home_harp
            PetType.DIABLILLO -> R.string.home_jack
            PetType.MENTA -> R.string.home_stone
            PetType.YUKI -> R.string.home_sled
            PetType.TELA -> R.string.home_loom
        }
    }
}

/** Walk to a usable side, make contact, perform the pet's gesture and retrace the route. */
internal class SignatureVisit(
    val pet: PetType,
    stage: PetStage,
    val spot: SignatureSpot,
    val rhythm: SignatureRhythm? = null,
    val memory: FurnitureMemory = FurnitureMemory(),
    val sailor: Boolean = false,
    val illusionist: Boolean = false,
) {
    enum class Phase { APPROACH, BOARD, ACTION, DISMOUNT, RETURN, DONE }

    val pose: HabitatEncounter = HabitatEncounter(pet, stage, disc = pet == PetType.CORGI, pond = sailor && pet == PetType.PATITO)
    val baby: Boolean = stage == PetStage.BABY
    private val silk: Boolean = pet == PetType.TELA
    private val destination: Int = if (silk) TelaHomeWeb.nodeAbove(spot.x, spot.floor - 60f) else -1
    private var originNode: Int = 0
    private var originX: Float = 0f
    private var originY: Float = 0f
    private val mounted: Boolean = pet in setOf(PetType.YUKI, PetType.MENTA, PetType.MOKI, PetType.PATITO)
    private val distance: Float = spot.width * .42f + if (baby) 63f else 82f
    private val boardTime: Float = when {
        silk -> 1.16f
        mounted -> if (baby) .94f else .78f
        else -> if (baby) .66f else .52f
    }
    private var elapsed: Float = 0f
    var phase: Phase = Phase.APPROACH
        private set
    val contact: Float get() = when (phase) {
        Phase.BOARD -> ease(elapsed / boardTime)
        Phase.ACTION -> 1f
        Phase.DISMOUNT -> 1f - ease(elapsed / boardTime)
        else -> 0f
    }
    val progress: Float get() = if (pose.active) pose.progress else 0f
    val pulse: Float get() = sin(progress * Math.PI.toFloat()).coerceAtLeast(0f)
    val accent: Float get() = 1f + memory.intensity * (if (baby) .11f else .17f)
    val ride: Float get() = if (pet == PetType.YUKI) pulse * pulse * (1f + .38f * (accent - 1f)) * (if (baby) 189f else 285f) * (rhythm?.amplitude ?: 1f) else 0f
    val objectX: Float get() = spot.x + spot.direction * ride
    val threadX: Float get() = spot.x + spot.direction * spot.width * (.36f - .25f * pose.attention)
    val threadY: Float get() = spot.floor - spot.width * .34f - 18f * pose.beat
    private val reach: Float get() = when (pet) {
        PetType.CORGI -> 14f + 12f * pose.attention
        PetType.BLOOP -> 78f + 36f * pose.attention
        PetType.ANGEL -> 47f + 24f * pose.attention
        PetType.DIABLILLO -> 47f - 36f * pose.beat
        PetType.LUMI -> 29f + 16f * pose.attention
        PetType.TARO -> 36f + 19f * pose.attention
        else -> 0f
    }
    val offsetX: Float get() = spot.direction * (ride - (if (mounted) distance else reach) * contact)
    val lift: Float get() {
        val support: Float = when (pet) {
            PetType.MOKI -> .725f
            PetType.MENTA -> .45f
            PetType.PATITO -> if (sailor && !baby) .21f else .24f
            PetType.YUKI -> .50f
            PetType.BLOOP -> .21f + .38f * pose.beat
            else -> 0f
        }
        val hop: Float = if (mounted) contact * (1f - contact) * (if (baby) 174f else 226f) else 0f
        return (spot.width * support - (spot.floor - 680f).coerceAtLeast(0f)) * contact + hop
    }

    fun start(motion: CompanionMotion, web: TelaHomeWeb): Unit {
        originX = motion.x
        originY = motion.y
        originNode = web.currentNodeIndex
        if (!silk) motion.visitPoint(spot.x + spot.direction * distance, spot.floor.coerceAtMost(680f),
            if (pet == PetType.YUKI) spot.direction < 0f else spot.direction > 0f)
    }

    private fun arrive(dt: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float): Boolean {
        if (silk) {
            val node: Int = if (phase == Phase.RETURN) originNode else destination
            web.advance(dt, tempo = tempo, inspectNode = node)
            return web.atRestingNode && web.currentNodeIndex == node
        }
        motion.advance(dt, spot.x, spot.x, tempo, 0)
        return motion.activity == CompanionActivity.OBSERVE && !motion.isTurning
    }

    fun advance(delta: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float, size: Float): Unit {
        val dt: Float = delta.coerceIn(0f, .1f)
        val gestureTime: Float = dt * (rhythm?.tempo ?: 1f)
        elapsed += gestureTime
        if (silk && phase != Phase.APPROACH && phase != Phase.RETURN) web.advance(dt, resting = true)
        when (phase) {
            Phase.APPROACH -> if (arrive(dt, motion, web, tempo)) enter(Phase.BOARD)
            Phase.BOARD -> if (elapsed >= boardTime) {
                pose.beginContact(motion.x, motion.y, size, motion.isFacingLeft)
                enter(Phase.ACTION)
            }
            Phase.ACTION -> {
                pose.advance(gestureTime * memory.tempo * if (baby) .67f else .63f)
                if (!pose.active) enter(Phase.DISMOUNT)
            }
            Phase.DISMOUNT -> if (elapsed >= boardTime) {
                if (!silk) motion.visitPoint(originX, originY)
                enter(Phase.RETURN)
            }
            Phase.RETURN -> if (arrive(dt, motion, web, tempo)) enter(Phase.DONE)
            Phase.DONE -> Unit
        }
    }

    private fun enter(next: Phase): Unit {
        phase = next
        elapsed = 0f
    }

    private fun ease(value: Float): Float {
        val t: Float = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
