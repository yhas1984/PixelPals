package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.AtlasOutfit

import androidx.annotation.StringRes
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.sin

/** Permanent furniture is part of the room, never an inventory item or a paid placement. */
internal data class SignatureSpot(val x: Float, val floor: Float, val width: Float) {
    val direction: Float = if (x < 500f) 1f else -1f
    fun contains(px: Float, py: Float, drawnWidth: Float = width): Boolean =
        px in (x - drawnWidth * .46f)..(x + drawnWidth * .46f) && py in (floor - width * .9f)..floor

    companion object {
        fun find(items: List<HomeDecorationEntity>, pet: PetType? = null): SignatureSpot {
            // Keep the walkable centre free. A full room still has its original corner.
            for (row in 0..2) for (column in intArrayOf(0, 4)) {
                if (items.none { it.column == column && it.row == row }) {
                    val above = items.any { it.column == column && it.row == row - 1 }
                    // Leave soil beneath the spout, clear of the pots in the greenhouse corners.
                    val next = if (column == 0) 1 else 3
                    if (pet == PetType.TARO && row == 0 &&
                        items.none { it.row <= 1 && (it.column == next || it.column == 2) }) {
                        return SignatureSpot(if (column == 0) 320f else 680f, HomeGrid.centerY(row) + 84f, 202f)
                    }
                    return SignatureSpot(HomeGrid.centerX(column).coerceIn(164f, 836f), HomeGrid.centerY(row) + 60f,
                        if (above) 134f else 202f)
                }
            }
            return SignatureSpot(894f, 746f, 108f)
        }

        @StringRes fun action(pet: PetType): Int = when (pet) {
            PetType.GINGER -> R.string.home_explore_tree
            PetType.CORGI -> R.string.home_bone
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

/** A short-lived target shared by the room's touch and accessibility actions. */
internal interface RoomInvitation {
    val invitationLabel: Int?
    fun invitationContains(x: Float, y: Float): Boolean
    fun answerInvitation(): Boolean
    fun answerAt(x: Float, y: Float): Boolean = answerInvitation()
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
    lumiReach: LumiReach? = null,
    mokiReach: MokiReach? = null,
    angelReach: AngelReach? = null,
    impReach: ImpReach? = null,
    aviator: Boolean = false,
    mentaFit: MentaFit? = null,
    loomOutfit: AtlasOutfit? = null,
    firefighter: FirefighterArt? = null,
) : RoomInvitation {
    enum class Phase { APPROACH, BOARD, ACTION, DISMOUNT, RETURN, DONE }

    val pose: HabitatEncounter = HabitatEncounter(pet, stage, pond = pet == PetType.PATITO)
    val baby: Boolean = stage == PetStage.BABY
    val stone = if (pet == PetType.MENTA) MentaStonePlay(stage, this, mentaFit) else null
    val sled = if (pet == PetType.YUKI) YukiSledPlay(stage, this, aviator) else null
    val box = if (pet == PetType.DIABLILLO) ImpBoxPlay(stage, this, impReach) else null
    val harp = if (pet == PetType.ANGEL) AngelHarpPlay(stage, this, angelReach) else null
    val lantern = if (pet == PetType.BLOOP) BloopLanternPlay(stage, this) else null
    val pond = if (pet == PetType.PATITO) PatitoPondPlay(stage, this) else null
    val terrarium = if (pet == PetType.MOKI)
        MokiTerrariumPlay(stage, spot, pose, mokiReach, (rhythm?.amplitude ?: 1f) * accent) else null
    val tree = if (pet == PetType.LUMI)
        LumiTreePlay(stage, spot, pose, lumiReach, (rhythm?.amplitude ?: 1f) * accent) else null
    val bone: CorgiBonePlay? = if (pet == PetType.CORGI)
        CorgiBonePlay(stage, spot, pose, (rhythm?.amplitude ?: 1f) * accent, firefighter) else null
    val loom: TelaLoomPlay? = if (pet == PetType.TELA) TelaLoomPlay(this, loomOutfit) else null
    private var originNode: Int = 0
    private var originX: Float = 0f
    private var originY: Float = 0f
    private val distance: Float = stone?.standDistance ?: sled?.standDistance ?: box?.standDistance ?: harp?.standDistance ?:
        lantern?.standDistance ?: pond?.standDistance ?:
        terrarium?.standDistance ?: tree?.standDistance ?: bone?.standDistance ?:
        (spot.width * .42f + when {
            pet == PetType.TARO -> if (baby) 75f else 110f
            baby -> 63f
            else -> 82f
        })
    private val boardTime: Float = when {
        sled != null -> if (baby) 1.12f else .98f
        harp != null || box != null -> if (spot.width < 160f) .94f else .68f
        pond != null -> if (baby) 1.04f else .94f
        terrarium != null -> if (baby) .34f else .26f
        loom != null -> (if (baby) 1.64f else 1.44f) + (spot.floor - 462.5f).coerceAtLeast(0f) * .002f
        stone != null -> if (baby) 1.77f else 1.54f
        else -> if (baby) .66f else .52f
    }
    private var elapsed: Float = 0f
    val crossing: Float get() = (elapsed / boardTime).coerceIn(0f, 1f)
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
    val objectX: Float get() = stone?.stoneX ?: sled?.objectX ?: box?.boxX ?: harp?.harpX ?: (spot.x + (bone?.dogOffset ?: 0f))
    private val reach: Float get() = when (pet) {
        PetType.TARO -> 36f + 19f * pose.attention
        else -> 0f
    }
    val offsetX: Float get() = stone?.offsetX ?: sled?.offsetX ?: box?.offsetX ?: harp?.offsetX ?: lantern?.offsetX ?: pond?.offsetX ?:
        terrarium?.offsetX ?: tree?.offsetX ?: bone?.dogOffset ?:
        (-spot.direction * reach * contact)
    val floorOffset: Float get() = pond?.floorOffset ?: terrarium?.depth ?: ((tree?.floor ?: bone?.floor ?: 680f) - 680f).coerceAtLeast(0f) * contact +
        (bone?.depthOffset ?: 0f)
    val lift: Float get() {
        if (loom != null) return 0f
        if (stone != null) return stone.lift
        if (sled != null) return sled.lift
        if (box != null) return box.lift
        if (harp != null) return harp.lift
        if (lantern != null) return lantern.lift
        if (pond != null) return pond.lift
        if (terrarium != null) return terrarium.lift
        if (tree != null) return tree.lift
        return if (bone != null) 0f else -(spot.floor - 680f).coerceAtLeast(0f) * contact
    }

    fun start(motion: CompanionMotion, web: TelaHomeWeb): Unit {
        originX = motion.x
        originY = motion.y
        originNode = web.currentNodeIndex
        if (loom == null) motion.visitPoint(spot.x + spot.direction * distance, (tree?.floor ?: bone?.floor ?: spot.floor).coerceAtMost(680f),
            if (pet == PetType.YUKI) spot.direction < 0f else spot.direction > 0f)
    }

    private fun arrive(dt: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float): Boolean {
        if (loom != null) {
            val node: Int = if (phase == Phase.RETURN) originNode else loom.anchor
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
        if (loom != null && loom.playing) web.advance(dt, resting = true)
        when (phase) {
            Phase.APPROACH -> if (arrive(dt, motion, web, tempo)) enter(Phase.BOARD)
            Phase.BOARD -> if (elapsed >= boardTime) {
                pose.beginContact(motion.x, motion.y, size, motion.isFacingLeft)
                enter(Phase.ACTION)
                stone?.locate()
            }
            Phase.ACTION -> {
                if (pond != null || lantern != null || harp != null || box != null || sled != null || stone != null || loom != null) {
                    val deltaTime = gestureTime * memory.tempo
                    loom?.advance(deltaTime)
                    stone?.advance(deltaTime)
                    sled?.advance(deltaTime)
                    box?.advance(deltaTime)
                    harp?.advance(deltaTime)
                    pond?.advance(deltaTime)
                    lantern?.advance(deltaTime)
                    if (!pose.active) {
                        enter(Phase.DISMOUNT)
                        loom?.place(web, size)
                    }
                    return
                }
                val pace = when {
                    terrarium != null -> if (baby) .291f else .275f
                    tree != null -> if (baby) .327f else .305f
                    bone?.offering == true -> if (baby) .19f else .17f
                    bone != null -> if (baby) .282f else .26f
                    baby -> .67f
                    else -> .63f
                }
                pose.advance(gestureTime * memory.tempo * pace)
                if (!pose.active) enter(Phase.DISMOUNT)
            }
            Phase.DISMOUNT -> if (elapsed >= boardTime) {
                if (pond != null) motion.finishExcursion(pond.outgoingLeft)
                if (stone != null) motion.finishExcursion(spot.direction < 0f)
                if (sled != null) motion.finishExcursion(spot.direction > 0f, sled.endX, YukiSledPlay.END_Y)
                if (loom == null) motion.visitPoint(originX, originY)
                enter(Phase.RETURN)
            }
            Phase.RETURN -> if (arrive(dt, motion, web, tempo)) enter(Phase.DONE)
            Phase.DONE -> Unit
        }
        loom?.place(web, size)
    }

    override val invitationLabel: Int? get() = when {
        loom?.offering == true -> R.string.home_loom_heart
        stone?.offering == true -> R.string.home_stone_butterfly
        sled?.offering == true -> R.string.home_sled_boost
        box?.offering == true -> R.string.home_box_star
        harp?.offering == true -> R.string.home_harp_duet
        lantern?.offering == true -> R.string.home_call_bloop
        pond?.offering == true -> R.string.home_pop_pond_bubble
        terrarium?.offering == true -> R.string.home_catch_terrarium_bug
        tree?.offering == true -> R.string.home_catch_tree_star
        else -> null
    }

    override fun invitationContains(x: Float, y: Float) =
        loom?.contains(x, y) ?: stone?.contains(x, y) ?: sled?.contains(x, y) ?: box?.contains(x, y) ?: harp?.contains(x, y) ?:
        lantern?.contains(x, y) ?: pond?.contains(x, y) ?:
        terrarium?.contains(x, y) ?: tree?.contains(x, y) ?: false
    override fun answerInvitation() = loom?.pluck() ?: stone?.invite() ?: sled?.boost() ?: box?.bounce() ?: harp?.answer() ?: lantern?.callBack() ?: pond?.pop() ?:
        terrarium?.catchInsect() ?: tree?.catchStar() ?: false
    override fun answerAt(x: Float, y: Float): Boolean = when {
        loom != null -> loom.contains(x, y) && loom.pluck()
        stone != null -> stone.contains(x, y) && stone.invite()
        sled != null -> sled.contains(x, y) && sled.boost()
        box != null -> box.contains(x, y) && box.bounce()
        harp != null -> harp.contains(x, y) && harp.answer(x)
        else -> answerInvitation()
    }

    fun busyAt(x: Float, y: Float): Boolean =
        loom?.busyAt(x, y) == true ||
        stone?.busyAt(x, y) == true ||
        sled?.busyAt(x, y) == true ||
        box != null && !box.contains(x, y) && box.overToy(x, y) ||
        harp != null && !harp.offering && harp.overHarp(x, y) ||
        lantern != null && !lantern.offering && lantern.overGlass(x, y)

    private fun enter(next: Phase): Unit {
        phase = next
        elapsed = 0f
    }

    private fun ease(value: Float): Float {
        val t: Float = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
