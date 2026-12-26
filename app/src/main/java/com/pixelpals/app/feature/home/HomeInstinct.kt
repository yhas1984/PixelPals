package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.DuckHop
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PauseRoutine
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.MokiInsect
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs

/** An idle outing borrows the room's own motion and yields it at the current footprint. */
internal class HomeInstinct(
    private val pet: PetType,
    private val stage: PetStage,
    private val motion: CompanionMotion,
    private val clock: InstinctClock,
    private val claimEmotion: () -> EmotionalEffect? = { null },
    private val onReached: (HomeDecorationEntity) -> Unit = {},
    private val story: InstinctStory? = null,
    private val canTellStory: () -> Boolean = { true },
    private val claimRitual: () -> CompanionRitual? = { null },
    private val recall: (Int) -> EmotionalEffect? = { null },
    private val hasDesktopReply: () -> Boolean = { false },
) {
    val reply: InteractionReply = InteractionReply()
    private var checkedGreeting: Boolean = false
    private val pause: PauseRoutine? = if (PauseGesture.supports(pet)) {
        PauseRoutine(pet, stage, clock, story, canTellStory, claimRitual = { claimRitual() != null },
            recall = { energy -> recall(energy)?.pauseAccent() }) {
            claimEmotion()?.pauseAccent()
        }
    } else null
    var webDestination: Int? = null
        private set
    val gesture: PauseGesture? get() = pause?.gesture
    private enum class Visit { OUT, WATCH, BACK }
    private var visit: Visit? = null
    private var originX = 0f
    private var originY = 0f
    private var watch = 0f
    var wheel: HomeDecorationEntity? = null
        private set
    var wheelPlay: RoomObjectPlay? = null
        private set
    var hunt: MokiHunt? = null
        private set
    val insect = if (pet == PetType.MOKI) MokiInsect(stage) else null
    private var gentleNext: Boolean = false
    var flight: FlightGesture? = null
        private set
    var hop: DuckHop? = null
        private set
    var expression: InstinctExpression? = null
        private set
    val chapter: InstinctChapter? get() = story?.chapter
    var ritual: CompanionRitual? = null
        private set
    var wheelTurn: Float = 0f
        private set
    var indicated: HomeDecorationEntity? = null
        private set
    val active: Boolean get() = gesture != null || flight != null || hunt != null || hop != null || visit != null || expression != null || indicated != null
    val frame: Int? get() = gesture?.frame ?: flight?.frame ?: expression?.frame ?: hunt?.frame ?: hop?.frame ?: wheelPlay?.pinwheel?.frame ?: if (visit == Visit.WATCH)
        36 + (watch / TaroPinwheel.STEP).toInt().coerceIn(0, 3) else null
    val watching: Boolean get() = visit == Visit.WATCH

    fun learn(personality: LearnedPersonality) {
        clock.idle.learned = personality.preferredActivity
    }

    fun onHostHidden(): Unit {
        clock.onHostHidden()
        cancel()
    }

    fun cancel() {
        reply.clear()
        checkedGreeting = false
        pause?.cancel()
        webDestination = null
        story?.cancel()
        ritual = null
        if (!active) return
        // The web owns Tela's position. Cancelling an inspection must preserve scheduled sleep.
        if (pet != PetType.TELA) motion.finishExcursion(hop?.leftward ?: motion.isFacingLeft, hop?.x ?: motion.x, motion.y)
        flight = null
        hunt = null
        hop = null
        wheel = null
        wheelPlay = null
        visit = null
        expression = null
        indicated = null
    }

    private fun finishOuting(): Unit {
        val greeting: EmotionalEffect? = when {
            !canTellStory() -> null
            ritual != null -> EmotionalEffect(CompanionEmotion.CLOSE, 1f)
            else -> story?.finish()
        }
        cancel()
        if (greeting != null) expression = InstinctExpression(pet, stage, greeting)
    }

    fun inspect(item: HomeDecorationEntity, items: List<HomeDecorationEntity>) {
        cancel()
        indicated = item
        if (pet == PetType.TELA) {
            webDestination = TelaHomeWeb.nodeAbove(HomeGrid.centerX(item.column), HomeGrid.centerY(item.row))
        } else motion.inspect(RoomDiscovery.beside(item, items, motion.x, stage))
    }

    /** A foreground toy can cover the waving paw if the visit began directly behind it. */
    private fun returnX(items: List<HomeDecorationEntity>): Float {
        val target = wheel ?: return originX
        if (ritual != CompanionRitual.PINWHEEL || abs(originY - HomeGrid.centerY(target.row)) > 165f) return originX
        val center = HomeGrid.centerX(target.column)
        val clearance = if (stage == PetStage.BABY) 140f else 165f
        if (abs(originX - center) >= clearance) return originX
        val direction = if (motion.x < center) -1f else 1f
        val nearby = items.filter { it.petId == target.petId && abs(originY - HomeGrid.centerY(it.row)) < 130f }
        return listOf(70f, 130f, 190f, 0f).map { (motion.x + it * direction).coerceIn(140f, 860f) }
            .firstOrNull { x -> nearby.none { abs(x - HomeGrid.centerX(it.column)) < clearance } } ?: motion.x
    }

    private fun inspectAtDestination() {
        val item: HomeDecorationEntity = indicated ?: return
        indicated = null
        webDestination = null
        onReached(item)
        when {
            pause != null -> pause.inspect()
            FlightGesture.supports(pet) -> flight = FlightGesture(pet, stage, gentle = true)
            else -> expression = InstinctExpression(pet, stage, EmotionalEffect(CompanionEmotion.CURIOUS, .85f))
        }
        if (pause == null) clock.started()
    }

    fun answerIfReady(now: Long, allowed: Boolean, stopped: Boolean) {
        if (!reply.pending) return
        val awake: Boolean = motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET
        if (!allowed || !awake || active) {
            reply.clear()
            return
        }
        val effect: EmotionalEffect = reply.take(now, stopped && !motion.isTurning && motion.speed <= 0f) ?: return
        motion.reserveOpeningPause(.5f)
        if (pause != null) pause.respond(effect.pauseAccent())
        else {
            clock.started()
            expression = InstinctExpression(pet, stage, effect, reply = true)
        }
    }

    fun advanceOnWeb(dt: Float, allowed: Boolean, web: TelaHomeWeb, items: List<HomeDecorationEntity>,
                     energy: Int): Boolean {
        if (!allowed || indicated?.let { it !in items } == true) {
            cancel()
            return false
        }
        if (webDestination != null) {
            if (!web.atRestingNode || web.currentNodeIndex != webDestination) return false
            inspectAtDestination()
            return true
        }
        return pause?.advance(dt, true, web.atRestingNode, energy) == true
    }

    fun advance(dt: Float, allowed: Boolean, items: List<HomeDecorationEntity>, tempo: Float, energy: Int = 100): Boolean {
        wheelTurn = 0f
        if (!allowed || (wheel ?: indicated)?.let { it !in items } == true) {
            cancel()
            clock.due(dt, false)
            return false
        }
        if (indicated != null) {
            motion.advance(dt, 500f, 500f, tempo, 0)
            if (motion.activity == CompanionActivity.OBSERVE && !motion.isTurning) inspectAtDestination()
            return true
        }
        // Check storage once on entry. Only the normal planted gesture may consume the event.
        if (!checkedGreeting && !clock.hasStarted && !motion.isTurning &&
            (motion.activity == CompanionActivity.GREET || motion.activity == CompanionActivity.OBSERVE) && canTellStory()) {
            checkedGreeting = true
            if (hasDesktopReply()) motion.reserveOpeningPause(clock.prepareFirstReply())
        }
        pause?.let {
            val awake = motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.WAKE &&
                motion.activity != CompanionActivity.APPROACH_BED
            return it.advance(dt, awake, motion.activity == CompanionActivity.OBSERVE && !motion.isTurning, energy)
        }
        if (!active) {
            if (!clock.due(dt, motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.WAKE &&
                    motion.activity != CompanionActivity.APPROACH_BED) ||
                motion.activity != CompanionActivity.OBSERVE || motion.isTurning) return false
            clock.started()
            expression = claimEmotion()?.let { InstinctExpression(pet, stage, it) }
        }
        flight?.let { gesture ->
            if ((gesture.ritual || gesture.chapter != null) && (!canTellStory() || energy < FlightGesture.GENTLE_ENERGY)) {
                cancel()
            } else if (!gesture.advance(dt)) {
                gentleNext = !gesture.gentle
                finishOuting()
            }
            return true
        }
        val afterPlay: Boolean = expression?.continuesToPlay == true
        expression?.let {
            if (it.advance(dt)) return true
            if (!it.continuesToPlay) {
                cancel()
                motion.reserveOpeningPause(.55f)
                return true
            }
            expression = null
        }
        if (!active) {
            if (canTellStory()) {
                if (!afterPlay) ritual = claimRitual()
                if (!afterPlay && ritual == null) recall(energy)?.let {
                    expression = InstinctExpression(pet, stage, it, reply = true)
                    return true
                }
                if (ritual == null) story?.begin(afterPlay, energy)
                if (!afterPlay && ritual == null && story != null && chapter == null && clock.idle.canVary(energy)) {
                    val choice = clock.idle.choose(stage, energy)
                    clock.idle.started(choice)
                    InstinctExpression.idleEffect(choice)?.let {
                        expression = InstinctExpression(pet, stage, it)
                        return true
                    }
                }
            }
            if (FlightGesture.supports(pet)) {
                flight = if (ritual != null) FlightGesture.ritual(pet, stage)
                    else FlightGesture.spontaneous(pet, stage, energy, gentleNext, afterPlay, chapter)
                return true
            }
            val size = 290f * PetArtworkScale.speciesSize(pet, stage)
            when (pet) {
                PetType.MOKI -> hunt = MokiHunt(stage, chapter, ritual == CompanionRitual.LOOKOUT)
                PetType.PATITO -> hop = DuckHop(motion.x, 140f, 860f, size, stage, motion.isFacingLeft,
                    motion.y - size, chapter, roundTrip = ritual == CompanionRitual.ROUND_TRIP)
                PetType.TARO -> {
                    val target = items.firstOrNull { it.petId == "taro" && it.decorationId == "pinwheel" }
                        ?: items.firstOrNull { it.petId == "taro" && it.decorationId == "ball" }
                    originX = motion.x
                    originY = motion.y
                    wheel = target
                    if (target != null) motion.inspect(RoomDiscovery.beside(target, items, originX, stage))
                    else motion.visitPoint(originX + if (originX > 500f) -size * .72f else size * .72f, originY)
                    visit = Visit.OUT
                }
                else -> return false
            }
        }
        hunt?.let { if (!it.advance(dt)) finishOuting() }
        hop?.let { if (!it.advance(dt)) finishOuting() }
        when (visit) {
            Visit.OUT, Visit.BACK -> {
                // No deadline. Even a slow baby must arrive before the blades can turn.
                motion.advance(dt, 500f, 500f, tempo, 0)
                if (motion.activity == CompanionActivity.OBSERVE && !motion.isTurning) {
                    if (visit == Visit.BACK) finishOuting() else {
                        visit = Visit.WATCH
                        watch = 0f
                        // Keep the shared story, ritual and travelling toy on their own clocks.
                        val target = wheel
                        if (target != null && chapter == null && ritual == null) {
                            wheelPlay = RoomObjectPlay(target, pet, stage).also {
                                val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
                                it.pose.beginContact(motion.x, motion.y, size, motion.isFacingLeft)
                            }
                        }
                    }
                }
            }
            Visit.WATCH -> {
                wheelPlay?.let { play ->
                    requireNotNull(play.pinwheel).advance(dt)
                    if (!play.pose.active) {
                        wheelPlay = null
                        motion.visitPoint(returnX(items), originY)
                        visit = Visit.BACK
                    }
                    return true
                }
                val ritualStage = if (ritual == CompanionRitual.PINWHEEL) stage else null
                val angle: Float = TaroPinwheel.angle(watch, chapter, ritualStage)
                watch += dt.coerceIn(0f, .1f)
                wheelTurn = TaroPinwheel.angle(watch, chapter, ritualStage) - angle
                if (watch >= TaroPinwheel.WATCH) {
                    motion.visitPoint(returnX(items), originY)
                    visit = Visit.BACK
                }
            }
            null -> Unit
        }
        return true
    }
}
