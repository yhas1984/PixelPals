package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity

/** Short room-only visits. A bed uses the same sleep and wake poses as an ordinary nap. */
internal class FurnitureVisit(
    val item: HomeDecorationEntity,
    private val pet: PetType,
    private val stage: PetStage,
    val invited: Boolean,
    val memory: FurnitureMemory = FurnitureMemory(),
) {
    enum class Phase { APPROACH, SETTLE, NAP, WAKE, PEEK, LEAVE, DONE }
    val bed: Boolean = DecorationCatalog.find(item.decorationId)?.kind == DecorationKind.BED
    val center: Float = HomeGrid.centerX(item.column)
    val ground: Float = HomeGrid.centerY(item.row) + 42.5f
    private val node: Int = if (pet == PetType.TELA) TelaHomeWeb.nodeAbove(center, ground - 42.5f) else -1
    val pose = HabitatEncounter(pet, stage)
    var phase: Phase = Phase.APPROACH
        private set
    var seconds: Float = 0f
        private set
    private var side: Float = 1f
    private val baby: Boolean = stage == PetStage.BABY
    private val settling: Float = if (node >= 0) 1.15f else if (baby) .54f else .42f
    val contact: Float get() = when (phase) {
        Phase.APPROACH, Phase.DONE -> 0f
        Phase.SETTLE -> ease(seconds / settling)
        Phase.LEAVE -> 1f - ease(seconds / settling)
        else -> 1f
    }
    // The sniffing muzzle and the turtle's extended neck reach past the standing silhouette.
    private val reach = when (pet) {
        PetType.CORGI -> if (baby) 22f else 36f
        PetType.TARO -> 14f
        else -> 0f
    }
    private val gap = if (baby) 114f else 132f
    val slide: Float get() = if (bed) 0f else side * contact *
        ((if (baby) 53f else 65f) - pose.attention * (47f + reach))
    val webY: Float get() = ground - if (bed) 0f else 50f
    val webX: Float get() = if (bed) center else center - side * gap + slide
    val cushionLift: Float get() = if (bed) 14f * contact else 0f

    fun start(motion: CompanionMotion, placements: List<HomeDecorationEntity>): Unit {
        val route = RoomDiscovery.beside(item, placements, motion.x, stage)
        side = if (route.facesLeft) -1f else 1f
        if (node >= 0) return
        val approachX: Float = if (bed) center else center - side * gap
        motion.visitPoint(approachX, if (bed) ground else ground - 10f, if (bed) center < 500f else route.facesLeft)
    }

    private fun arrive(dt: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float): Boolean {
        if (node >= 0) {
            web.advance(dt, tempo = tempo, inspectNode = node)
            return web.atRestingNode && web.currentNodeIndex == node
        }
        motion.advance(dt, center, center, tempo, 0)
        return motion.activity == CompanionActivity.OBSERVE && !motion.isTurning &&
            motion.gingerPostureTransition == null && motion.gingerPostureEndpoint == null
    }

    fun advance(delta: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float, size: Float): Unit {
        val dt = delta.coerceIn(0f, .1f)
        seconds += dt
        if (node >= 0 && phase != Phase.APPROACH) web.advance(dt, resting = true)
        when (phase) {
            Phase.APPROACH -> if (arrive(dt, motion, web, tempo)) enter(Phase.SETTLE)
            Phase.SETTLE -> if (seconds >= settling) {
                if (bed) {
                    motion.settleWithoutMovement(true)
                    enter(Phase.NAP)
                } else {
                    pose.beginContact(motion.x, motion.y, size, side < 0f)
                    enter(Phase.PEEK)
                }
            }
            Phase.NAP -> {
                motion.advanceSettledRest(dt)
                if (seconds >= (if (baby) 4.8f else 3.8f) / memory.tempo) {
                    motion.wakeFromVisit()
                    enter(Phase.WAKE)
                }
            }
            Phase.WAKE -> if (!motion.advanceScheduledWake(dt)) enter(Phase.LEAVE)
            Phase.PEEK -> {
                pose.advance(dt * memory.tempo)
                if (!pose.active) enter(Phase.LEAVE)
            }
            Phase.LEAVE -> if (seconds >= settling) enter(Phase.DONE)
            Phase.DONE -> Unit
        }
    }

    private fun enter(next: Phase): Unit {
        phase = next
        seconds = 0f
    }

    private fun ease(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        fun accepts(item: HomeDecorationEntity, pet: PetType): Boolean {
            val kind = DecorationCatalog.find(item.decorationId)?.kind
            return item.petId == pet.name.lowercase() && HomeGrid.isValid(item.column, item.row) &&
                (kind == DecorationKind.BED || kind == DecorationKind.DISPLAY)
        }

        fun choose(items: List<HomeDecorationEntity>, pet: PetType, favorite: String?,
                   previous: String?, energy: Int): HomeDecorationEntity? {
            val available = items.filter { accepts(it, pet) }
            val candidates = if (available.size > 1) available.filter { it.decorationId != previous } else available
            return candidates.maxByOrNull {
                val bed = DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.BED
                when {
                    bed && energy < 60 -> 4
                    it.decorationId == favorite -> 3
                    bed -> 1
                    else -> 2
                }
            }
        }
    }
}
