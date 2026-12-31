package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.sin

/** One visit owns the route and contact. The saved slot is always the equilibrium position. */
internal class RoomObjectPlay(
    val item: HomeDecorationEntity,
    private val pet: PetType,
    private val stage: PetStage,
    val balance: BalancePlay? = null,
) {
    val pose: HabitatEncounter = HabitatEncounter(pet, stage)
    private val baby: Boolean = stage == PetStage.BABY
    val center: Float = HomeGrid.centerX(item.column)
    val ground: Float = HomeGrid.centerY(item.row) + 52f
    private val webNode: Int = if (pet == PetType.TELA) TelaHomeWeb.nodeAbove(center, ground - 52f) else -1
    val spinning: Boolean = item.decorationId == "pinwheel" || item.decorationId == "ball" && pet == PetType.TARO
    private val starter: Boolean = item.decorationId == "ball"
    val pinwheel = if (pet == PetType.TARO && spinning)
        TaroPinwheelPlay(stage, center, HomeGrid.centerY(item.row), starter, pose) else null
    private val hinged: Boolean = starter && (pet == PetType.MOKI || pet == PetType.TELA)
    private val force: Float = if (baby) .72f else 1f
    private var side: Float = 1f
    private var blocked: Boolean = false

    fun approach(motion: CompanionMotion, placements: List<HomeDecorationEntity>, size: Float): Unit {
        balance?.let { it.begin(motion); return }
        if (webNode >= 0) return
        val route: RoomDiscovery = RoomDiscovery.beside(item, placements, motion.x, stage)
        side = if (route.facesLeft) -1f else 1f
        val gap: Float = if (pinwheel != null) 80f + size * .42f else 63f + size * when (pet) {
            PetType.PATITO, PetType.BLOOP -> .26f
            PetType.TARO -> .32f
            PetType.MOKI, PetType.DIABLILLO, PetType.ANGEL -> .24f
            else -> .31f
        }
        blocked = placements.any { it.row == item.row && it.column == item.column + side.toInt() }
        // Move into the foreground if the only available side is already occupied.
        val floor = if (pinwheel != null && route.floorY > ground + 2f)
            (route.floorY + 54f).coerceAtMost(680f) else route.floorY
        motion.visitPoint((center - side * gap).coerceIn(140f, 860f), floor, route.facesLeft)
    }

    /** Returns true only after the object has settled. Web travel never leaves the silk. */
    fun advance(seconds: Float, motion: CompanionMotion, web: TelaHomeWeb, tempo: Float, size: Float): Boolean {
        balance?.let { return it.advance(seconds, motion, tempo) }
        if (webNode >= 0) {
            web.advance(seconds, resting = pose.active, tempo = tempo, inspectNode = webNode)
            if (!web.atRestingNode || web.currentNodeIndex != webNode) return false
        } else if (!pose.active) {
            motion.advance(seconds, center, center, tempo, 0)
            if (motion.activity != CompanionActivity.OBSERVE || motion.isTurning ||
                motion.gingerPostureTransition != null || motion.gingerPostureEndpoint != null) return false
        }
        if (!pose.active) pose.beginContact(if (webNode >= 0) web.x else motion.x,
            if (webNode >= 0) web.y else motion.y, size, side < 0f)
        if (pinwheel != null) pinwheel.advance(seconds) else pose.advance(seconds)
        return !pose.active
    }

    // A quick impulse and a smaller rebound. Both decay to zero without changing the saved decoration.
    private val time: Float get() = ((pose.progress - .35f) / .60f).coerceIn(0f, 1f)
    private val pulse: Float get() = if (time >= 1f) 0f else sin(time * 6.283185f) * (1f - time) * force
    private val push: Float get() = if (time >= 1f) 0f else sin(time * 3.141593f) * force
    val lean: Float get() = pinwheel?.lean ?: if (webNode >= 0) 0f else side * pose.attention * (if (baby) 13f else 18f)
    val dx: Float get() = when {
        spinning || hinged -> 0f
        starter && pet == PetType.PATITO -> side * pulse * 17f
        starter && pet == PetType.MENTA -> side * pulse * 18f
        else -> side * push * if (blocked) 12f else 34f
    }
    val dy: Float get() = when {
        spinning || hinged -> 0f
        item.decorationId == "star_toy" -> -42f * push
        !starter -> -8f * push
        pet == PetType.BLOOP -> -49f * push
        pet == PetType.ANGEL -> -32f * push
        pet == PetType.DIABLILLO -> -39f * kotlin.math.abs(pulse)
        pet == PetType.PATITO -> -9f * push
        else -> 0f
    }
    val rotation: Float get() = pinwheel?.rotation ?: side * when {
        spinning -> 360f * (if (baby) 1 else 2) * time * time * (3f - 2f * time)
        hinged -> 16f * pulse
        starter && pet == PetType.PATITO -> 24f * pulse
        starter && pet == PetType.ANGEL -> -22f * pulse
        starter && pet == PetType.MENTA -> 28f * pulse
        item.decorationId == "star_toy" -> 28f * pulse
        else -> dx * side * .97f
    }
    val anchored: Boolean get() = hinged || starter && (pet == PetType.PATITO || pet == PetType.MENTA)
}

/** Two completed invitations build familiarity. Every third outing explores a different placed toy. */
internal class RoomToyChoice(private val pet: PetType, private val stage: PetStage) {
    var remaining: Float = if (stage == PetStage.BABY) 24f else 30f
        private set
    private var previous: String? = null
    private var visits: Int = 0

    fun elapse(seconds: Float): Unit { remaining = (remaining - seconds).coerceAtLeast(0f) }

    fun restAfterVisit(): Unit { remaining = maxOf(remaining, 12f) }

    fun defer(): Unit { remaining = if (stage == PetStage.BABY) 47f else 61f }

    fun choose(toys: List<HomeDecorationEntity>, learned: String?, favorite: String?): HomeDecorationEntity? {
        defer()
        val native: String = when (pet) {
            PetType.GINGER, PetType.TELA, PetType.MENTA -> "yarn"
            PetType.LUMI, PetType.ANGEL, PetType.BLOOP -> "star_toy"
            PetType.TARO, PetType.MOKI -> "pinwheel"
            else -> "ball"
        }
        val explore: Boolean = ++visits % 3 == 0 && toys.size > 1
        val chosen: HomeDecorationEntity? = toys.maxByOrNull {
            when {
                explore && it.decorationId == previous -> -1
                it.decorationId == learned -> 4
                it.decorationId == favorite -> 3
                it.decorationId == native -> 2
                else -> 1
            }
        }
        previous = chosen?.decorationId
        return chosen
    }
}
