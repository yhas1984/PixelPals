package com.pixelpals.app.feature.home

import android.os.SystemClock
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.DefaultPetRandom
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.runtime.PetBondStage
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.PetStatusSnapshot
import com.pixelpals.app.status.PetMood
import java.time.LocalTime
import java.util.EnumMap

internal enum class Invitation(val action: CareSceneAction, val moment: BondMoment) {
    CUDDLE(CareSceneAction.PET, BondMoment.PET),
    GAME(CareSceneAction.PLAY, BondMoment.PLAY);

    fun label(pet: PetType, familiar: Boolean = false): Int = if (familiar) when {
        this == CUDDLE -> R.string.habit_invite_pet
        pet == PetType.CORGI -> R.string.habit_invite_ball
        pet == PetType.GINGER -> R.string.habit_invite_yarn
        else -> R.string.habit_invite_star
    } else when (this) {
        CUDDLE -> when (pet) {
            PetType.CORGI -> R.string.invite_corgi_touch
            PetType.GINGER -> R.string.invite_ginger_touch
            PetType.LUMI -> R.string.invite_lumi_touch
            else -> error("Unsupported invitation for $pet")
        }
        GAME -> requireNotNull(CompanionGreetings.bubble(pet, BondMoment.PLAY, 0))
    }
}

/** Main-thread session memory. Changing surfaces must not make a pet ask again. */
internal class InvitationMemory(private val random: PetRandom = DefaultPetRandom()) {
    val stories = StorySessions()
    private class History {
        var nextAt: Long = 0L
        var last: Invitation? = null
        var previous: Invitation? = null
    }
    private val histories = EnumMap<PetType, History>(PetType::class.java)

    fun offer(pet: PetType, bond: Int, now: Long, preferred: Invitation,
              personality: LearnedPersonality = LearnedPersonality.initial,
              growth: EmotionalGrowth? = null, fixed: Boolean = false): Invitation? {
        val history = histories.getOrPut(pet) { History() }
        if (now < history.nextAt) return null
        val interval = when (PetBondStage.fromBond(bond)) {
            PetBondStage.NEW -> 300_000L
            PetBondStage.CLOSE -> 240_000L
            PetBondStage.TRUSTED -> 180_000L
            PetBondStage.SOULMATE -> 150_000L
        }
        val delay = (interval * personality.invitationDelay() * (growth?.invitationSpacing ?: 1f))
            .toLong().coerceAtLeast(150_000L)
        history.nextAt = now + delay * if (history.last != null) 2 else 1
        val selected: Invitation = if (fixed) preferred else chooseOffer(pet, preferred, history)
        history.previous = history.last
        history.last = selected
        return selected
    }

    /** Vary unanswered requests only. A changed preference immediately takes precedence. */
    private fun chooseOffer(pet: PetType, preferred: Invitation, history: History): Invitation {
        if (history.last != preferred) return preferred
        val change: Boolean = when {
            history.previous == preferred -> true
            history.previous == null && pet == PetType.CORGI -> false
            history.previous == null && pet == PetType.GINGER -> true
            else -> random.nextFloat() < when (pet) {
                PetType.CORGI -> .35f
                PetType.GINGER -> .65f
                else -> .5f
            }
        }
        if (!change) return preferred
        return if (preferred == Invitation.GAME) Invitation.CUDDLE else Invitation.GAME
    }

    fun acknowledge(pet: PetType, now: Long) {
        stories.discardPending(pet)
        val history = histories.getOrPut(pet) { History() }
        history.last = null
        history.previous = null
        history.nextAt = maxOf(history.nextAt, now + 60_000L)
    }

    /** A gift uses the same breathing room as an invitation, without counting an unanswered turn. */
    fun reserveGesture(pet: PetType, now: Long): Boolean {
        val history: History = histories.getOrPut(pet) { History() }
        if (now < history.nextAt) return false
        history.nextAt = now + 150_000L
        return true
    }

    companion object {
        val shared = InvitationMemory()
    }
}

/** Only an explicit user action can start care. No timers run in the background. */
internal class CompanionInitiative(
    private val pet: PetType,
    private val memory: InvitationMemory = InvitationMemory.shared,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val hour: () -> Int = { LocalTime.now().hour },
) {
    private val id = pet.name.lowercase()
    private var visibleSeconds = 0f
    private var expiresAt = 0L
    var active: Invitation? = null
        private set
    var isSharedRoutine: Boolean = false
        private set
    var isRediscovery: Boolean = false
        private set
    var gameTimedOut: Boolean = false
        private set
    var story: PlayStory? = null
        private set
    var resumedStory: Boolean = false
        private set
    var ritual: CompanionRitual? = null
        private set
    val presenting: Boolean get() = active != null || ritual != null
    val visitingCorner: Boolean get() = ritual == CompanionRitual.CORNER
    val farewell: Float? get() = if (ritual != CompanionRitual.GOODNIGHT) null else
        (1f - (expiresAt - clock()).toFloat() / CompanionRitual.FAREWELL_MS).coerceIn(0f, 1f)
    private var observingCorner = false

    fun beginCornerVisit(exploring: Boolean) {
        observingCorner = exploring
    }

    fun handOff() {
        val run = story ?: return
        memory.stories.release(run.ticket, clock())
    }

    fun acceptsStory(id: Long, status: PetStatusSnapshot?): Boolean {
        val run = story ?: return false
        return run.ticket.id == id && current(status) == Invitation.GAME
    }

    fun endStoryQuietly() {
        if (story == null) return
        reset()
        gameTimedOut = true
    }
    private var followUpAt: Long? = null
    private var gameStarted: Boolean = false

    // The response window is independent of the animation speed. Only the presentation changes.
    private val gameAge: Long get() = RESPONSE_MS - (expiresAt - clock())
    val toyProgress: Float? get() {
        story?.let { return if (pet == PetType.LUMI) null else it.toyProgress }
        if (active != Invitation.GAME || !gameStarted || pet == PetType.LUMI) return null
        val age = gameAge
        val duration = if (pet == PetType.GINGER) 4_200L else 3_300L
        return if (age in 0L..<duration) age.toFloat() / duration else null
    }

    /** The second beat is optional. Never restart an offer or interrupt a moving actor to show it. */
    fun gamePose(stage: PetStage, personality: LearnedPersonality, ready: Boolean): ContextPose? {
        if (visitingCorner) {
            if (!ready || gameStarted || gameAge < 350L) return null
            if (observingCorner) {
                observingCorner = false
                followUpAt = gameAge + 1150L
                return ContextPose.WATCH
            }
            if (gameAge < (followUpAt ?: 0L)) return null
            gameStarted = true
            return ContextPose.BLINK
        }
        if (ritual == CompanionRitual.BALL) {
            story?.advance(clock(), stage, personality, false)
            if (!ready || gameStarted || resumedStory || story != null && gameAge < 650L) return null
            gameStarted = true
            return ContextPose.INVITE
        }
        story?.let { return it.advance(clock(), stage, personality, ready) }
        if (active != Invitation.GAME || isRediscovery || !ready) return null
        val age = gameAge
        if (age !in 0L..5_000L) return null
        if (!gameStarted) {
            gameStarted = true
            val pause = when (pet) {
                PetType.CORGI -> 2_300L
                PetType.GINGER -> 1_900L
                else -> 2_800L
            }
            val pace = personality.invitationDelay().coerceIn(.9f, 1.15f)
            followUpAt = age + (pause * pace * if (stage == PetStage.BABY) .88f else 1f).toLong()
            return when (pet) {
                PetType.CORGI -> ContextPose.INVITE
                PetType.GINGER -> ContextPose.WATCH
                else -> ContextPose.MAGIC
            }
        }
        if (age < (followUpAt ?: return null)) return null
        followUpAt = null
        return when (pet) {
            PetType.CORGI -> ContextPose.LOOK
            PetType.GINGER -> ContextPose.TAIL
            else -> ContextPose.GLOW
        }
    }

    fun label(offer: Invitation): Int = if (!isRediscovery) offer.label(pet, isSharedRoutine) else when (pet) {
        PetType.CORGI -> R.string.moment_ball
        PetType.GINGER -> R.string.moment_yarn
        else -> R.string.moment_star
    }

    fun reset() {
        story?.let { memory.stories.finish(it.ticket) }
        story = null
        ritual = null
        observingCorner = false
        resumedStory = false
        gameTimedOut = false
        gameStarted = false
        followUpAt = null
        active = null
        isSharedRoutine = false
        isRediscovery = false
        visibleSeconds = 0f
    }

    fun acknowledge() {
        memory.acknowledge(pet, clock())
        reset()
    }

    fun current(status: PetStatusSnapshot?): Invitation? = active?.takeIf {
        clock() < expiresAt && status != null && canInvite(status) &&
            story?.let { run -> memory.stories.owns(run.ticket, clock()) } != false &&
            (it != Invitation.GAME || status.energy >= PLAY_ENERGY)
    }

    fun advance(delta: Float, status: PetStatusSnapshot?, home: CompanionHomeEntity?, canStart: Boolean,
                visit: CompanionMemory? = null, surface: CareSceneOrigin? = null, storyAvailable: Boolean = false) {
        gameTimedOut = false
        if (status == null || !canInvite(status)) {
            reset()
            return
        }
        if (ritual == CompanionRitual.GOODNIGHT) {
            if (clock() >= expiresAt) reset()
            return
        }
        if (active != null) {
            if (story != null && !storyAvailable) {
                endStoryQuietly()
                return
            }
            if (current(status) == null) {
                val expired = active == Invitation.GAME && !isRediscovery && status.energy >= PLAY_ENERGY &&
                    clock() >= expiresAt
                reset()
                gameTimedOut = expired
            }
            return
        }
        if (visit?.greetingDue == true) return
        if (surface != null && canStart) {
            val now = clock()
            val ticket = memory.stories.take(pet, surface, now)
            if (ticket != null) {
                visibleSeconds = 0f
                if (!storyAvailable || status.energy < PLAY_ENERGY || ticket.deadline - now < 700L) {
                    memory.stories.finish(ticket)
                    gameTimedOut = true
                    return
                }
                active = Invitation.GAME
                isSharedRoutine = ticket.familiar
                isRediscovery = ticket.rediscovery
                expiresAt = ticket.deadline
                story = PlayStory(ticket)
                if (ticket.ritualBall) ritual = CompanionRitual.BALL
                resumedStory = true
                return
            }
        }
        visibleSeconds += delta.coerceIn(0f, .1f)
        if (!canStart || visibleSeconds < WARMUP_SECONDS) return
        val now = clock()
        // A second host must not spend a ritual or rediscovery before it owns the game.
        if (surface != null && !memory.stories.available(pet, now)) return
        val current = visit?.takeIf { it.pet == pet }
        val personality = current?.personality ?: LearnedPersonality.initial
        val growth: EmotionalGrowth? = current?.growth()
        visibleSeconds = 0f
        val habit: SharedHabit? = current?.sharedHabit()
        val special = current?.chooseSpecial(home, status)
        if (special?.kind == SpecialKind.ANNIVERSARY &&
            (habit == null || habit.invitation != null)) {
            if (memory.reserveGesture(pet, now)) current.showSpecial(special)
            return
        }
        if (habit != null) {
            val learned = current.ritual(habit)
            if (learned != null) {
                if (learned == CompanionRitual.BALL && status.energy < PLAY_ENERGY) return
                val offer = if (learned == CompanionRitual.GOODNIGHT) null else habit.invitation
                val claimed = current.present(habit) {
                    if (offer == null) memory.reserveGesture(pet, now)
                    else memory.offer(pet, status.bond, now, offer, personality, growth, fixed = true) != null
                }
                if (!claimed) return
                ritual = learned
                isSharedRoutine = true
                if (offer == null) expiresAt = now + CompanionRitual.FAREWELL_MS
                else beginOffer(offer, now, surface, storyAvailable)
                return
            }
            val invitation: Invitation = habit.invitation ?: return
            if (invitation == Invitation.GAME && status.energy < PLAY_ENERGY) return
            if (!current.canOfferHabit()) return
            // Keep the normal cooldown, but never substitute a different game for a learned invitation.
            memory.offer(pet, status.bond, now, invitation, personality, growth, fixed = true) ?: return
            current.markHabitOffered()
            isSharedRoutine = true
            beginOffer(invitation, now, surface, storyAvailable)
            return
        }
        val ritual = current?.recall()?.takeIf { it.isRitual }?.action
        if (ritual == null && current != null) {
            if (special != null) {
                if (special.kind == SpecialKind.REDISCOVER) {
                    memory.offer(pet, status.bond, now, Invitation.GAME, personality, growth, fixed = true) ?: return
                    isRediscovery = true
                    beginOffer(Invitation.GAME, now, surface, storyAvailable)
                    if (active == null) return
                } else if (!memory.reserveGesture(pet, now)) return
                current.showSpecial(special)
                return
            }
        }
        val preference = when (personality.temperament) {
            Temperament.DEVELOPING -> CompanionBond.habit(pet, home, status.bond)
            Temperament.VERSATILE -> null
            Temperament.CALM -> BondMoment.PET
            else -> personality.temperament.gesture
        }
        val preferred = when (ritual ?: current?.preferredResponse() ?: preference) {
            BondMoment.PET -> Invitation.CUDDLE
            BondMoment.PLAY -> Invitation.GAME
            else -> routine(hour())
        }
        val tired: Boolean = status.energy < PLAY_ENERGY
        val offer: Invitation = memory.offer(pet, status.bond, now, if (tired) Invitation.CUDDLE else preferred,
            personality, growth, fixed = tired || ritual == BondMoment.PET || ritual == BondMoment.PLAY) ?: return
        beginOffer(offer, now, surface, storyAvailable)
    }

    private fun beginOffer(offer: Invitation, now: Long, surface: CareSceneOrigin?, available: Boolean) {
        if (offer == Invitation.GAME && surface != null && available) {
            val ticket = memory.stories.begin(pet, surface, now, isSharedRoutine,
                ritual == CompanionRitual.BALL, isRediscovery) ?: return reset()
            story = PlayStory(ticket)
        }
        active = offer
        expiresAt = now + RESPONSE_MS
    }

    internal fun canInvite(status: PetStatusSnapshot): Boolean =
        CompanionBond.supports(pet) && status.petId == id && status.condition == PetCondition.HEALTHY &&
            status.mood != PetMood.SLEEPY && status.mood != PetMood.HUNGRY && status.mood != PetMood.DIRTY &&
            status.energy >= 35 && status.hunger >= 35 && status.hygiene >= 40

    private fun routine(hour: Int): Invitation {
        val playful = when (pet) {
            PetType.CORGI -> hour in 7..18
            PetType.GINGER -> hour in 7..9 || hour in 17..20
            PetType.LUMI -> hour in 16..22
            else -> false
        }
        return if (playful) Invitation.GAME else Invitation.CUDDLE
    }

    companion object {
        private const val PLAY_ENERGY = 50
        private const val WARMUP_SECONDS = 20f
        const val RESPONSE_MS = 10_000L
    }
}
