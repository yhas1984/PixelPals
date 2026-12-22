package com.pixelpals.app.feature.home

import android.os.SystemClock
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.runtime.PetBondStage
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
internal class InvitationMemory {
    private class History(var nextAt: Long = 0L, var turns: Int = 0, var unanswered: Boolean = false)
    private val histories = EnumMap<PetType, History>(PetType::class.java)

    fun offer(pet: PetType, bond: Int, now: Long, preferred: Invitation,
              personality: LearnedPersonality = LearnedPersonality.initial): Invitation? {
        val history = histories.getOrPut(pet) { History() }
        if (now < history.nextAt) return null
        val interval = when (PetBondStage.fromBond(bond)) {
            PetBondStage.NEW -> 300_000L
            PetBondStage.CLOSE -> 240_000L
            PetBondStage.TRUSTED -> 180_000L
            PetBondStage.SOULMATE -> 150_000L
        }
        val delay = (interval * personality.invitationDelay()).toLong().coerceAtLeast(150_000L)
        history.nextAt = now + delay * if (history.unanswered) 2 else 1
        history.unanswered = true
        history.turns++
        return if (history.turns % 3 != 0) preferred
        else if (preferred == Invitation.GAME) Invitation.CUDDLE else Invitation.GAME
    }

    fun acknowledge(pet: PetType, now: Long) {
        val history = histories.getOrPut(pet) { History() }
        history.unanswered = false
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

    fun label(offer: Invitation): Int = if (!isRediscovery) offer.label(pet, isSharedRoutine) else when (pet) {
        PetType.CORGI -> R.string.moment_ball
        PetType.GINGER -> R.string.moment_yarn
        else -> R.string.moment_star
    }

    fun reset() {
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
            (it != Invitation.GAME || status.energy >= PLAY_ENERGY)
    }

    fun advance(delta: Float, status: PetStatusSnapshot?, home: CompanionHomeEntity?, canStart: Boolean,
                visit: CompanionMemory? = null) {
        if (status == null || !canInvite(status)) {
            reset()
            return
        }
        if (active != null) {
            if (current(status) == null) reset()
            return
        }
        visibleSeconds += delta.coerceIn(0f, .1f)
        if (!canStart || visibleSeconds < WARMUP_SECONDS) return
        val now = clock()
        val current = visit?.takeIf { it.pet == pet }
        val personality = current?.personality ?: LearnedPersonality.initial
        visibleSeconds = 0f
        val habit: SharedHabit? = current?.sharedHabit()
        if (habit != null) {
            val invitation: Invitation = habit.invitation ?: return
            if (invitation == Invitation.GAME && status.energy < PLAY_ENERGY) return
            if (!current.canOfferHabit()) return
            // Keep the normal cooldown, but never substitute a different game for a learned invitation.
            memory.offer(pet, status.bond, now, invitation, personality) ?: return
            current.markHabitOffered()
            isSharedRoutine = true
            active = invitation
            expiresAt = now + RESPONSE_MS
            return
        }
        val ritual = current?.recall()?.takeIf { it.isRitual }?.action
        if (ritual == null && current != null) {
            val special: SpecialMoment? = current.chooseSpecial(home, status)
            if (special != null) {
                if (special.kind == SpecialKind.REDISCOVER) {
                    memory.offer(pet, status.bond, now, Invitation.GAME, personality) ?: return
                    isRediscovery = true
                    active = Invitation.GAME
                    expiresAt = now + RESPONSE_MS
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
        val offer = memory.offer(pet, status.bond, now, preferred, personality)
        if (offer == null) return
        active = if (status.energy < PLAY_ENERGY) Invitation.CUDDLE else offer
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
