package com.pixelpals.app.feature.home

import android.content.Context
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.Instant
import java.time.ZoneId

internal enum class Reunion { HOURS, DAYS, RITUAL, SPECIAL, CHILDHOOD }

internal data class MemoryCue(val reunion: Reunion, val moment: BondMoment, val special: SpecialMoment? = null) {
    val usesWelcome: Boolean get() = reunion == Reunion.DAYS ||
        (reunion == Reunion.HOURS && moment == BondMoment.RETURN)

    fun text(context: Context, pet: PetType): String = if (special?.kind == SpecialKind.ANNIVERSARY)
        context.getString(label(pet), special.days) else context.getString(label(pet))

    fun label(pet: PetType): Int = when (reunion) {
        Reunion.CHILDHOOD -> when {
            moment == BondMoment.PET -> R.string.childhood_touch
            moment == BondMoment.FEED -> R.string.childhood_food
            pet == PetType.CORGI -> R.string.childhood_ball
            pet == PetType.GINGER -> R.string.childhood_yarn
            else -> R.string.childhood_star
        }
        Reunion.SPECIAL -> when {
            special?.kind == SpecialKind.ANNIVERSARY -> R.string.moment_anniversary
            pet == PetType.CORGI -> R.string.moment_corgi
            pet == PetType.GINGER -> R.string.moment_ginger
            else -> R.string.moment_lumi
        }
        Reunion.DAYS -> when (pet) {
            PetType.CORGI -> R.string.reunion_dog_days
            PetType.GINGER -> R.string.reunion_cat_days
            else -> R.string.reunion_fox_days
        }
        Reunion.HOURS -> when (pet) {
            PetType.CORGI -> R.string.reunion_dog_hours
            PetType.GINGER -> R.string.reunion_cat_hours
            else -> R.string.reunion_fox_hours
        }
        Reunion.RITUAL -> when (moment) {
            BondMoment.PLAY -> when (pet) {
                PetType.CORGI -> R.string.ritual_ball
                PetType.GINGER -> R.string.ritual_yarn
                else -> R.string.ritual_star
            }
            BondMoment.FEED -> R.string.ritual_food
            else -> R.string.ritual_pet
        }
    }
}

/** Main-thread visit shared through one local presence timestamp per pet.
 * Only real room and overlay hosts supply a history. Previews never mark a visit. */
internal class CompanionMemory(
    val pet: PetType,
    private val preferences: CompanionPreferences,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    var history: List<CompanionJournalEntity> = emptyList()
        set(value) {
            field = value
            personality = LearnedPersonality.derive(pet, value, clock())
        }
    var personality: LearnedPersonality = LearnedPersonality.initial
        private set
    private var visiting = false
    private var checkedChildhood: Boolean = false
    private var waitingForEnergy: Boolean = false
    fun growth(): EmotionalGrowth? = preferences.emotionalGrowth(pet, clock(), personality.days)

    /** Home can keep this same memory instance across the cutscene. */
    fun stageChanged(): Unit {
        checkedChildhood = false
        waitingForEnergy = false
        dismiss()
    }

    private fun recallChildhood(status: PetStatusSnapshot): MemoryCue? {
        if (waitingForEnergy && status.energy < 50) return null
        checkedChildhood = true
        val profile: EmotionalGrowth = growth() ?: return null
        val moment: BondMoment = profile.childhoodMoment ?: return null
        if (!profile.canReminisce(clock())) return null
        if (moment == BondMoment.PLAY && status.energy < 50) {
            waitingForEnergy = true
            checkedChildhood = false
            return null
        }
        if (sharedHabit() != null || !preferences.claimChildhood(pet, profile.evolvedAt)) return null
        remaining = DISPLAY_SECONDS
        return MemoryCue(Reunion.CHILDHOOD, moment).also { active = it }
    }
    /** A planted pose only. Never replay a care action or start a new chapter from a memory. */
    fun claimInstinctRecall(stage: PetStage, energy: Int, home: CompanionHomeEntity? = null,
                            status: PetStatusSnapshot? = null): EmotionalEffect? {
        if (!InstinctClock.supportsContinuity(pet) || energy < PauseGesture.STORY_ENERGY) return null
        if (status != null && !InstinctExpression.eligible(pet, status)) return null
        val now: Long = clock()
        if (responses.emotions.snapshot(now) != null) return null
        val profile: EmotionalGrowth? = preferences.emotionalGrowth(pet, now, personality.days)
        if (profile != null && stage != profile.stage) return null
        val day: Long = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val childhood: EmotionalGrowth? = profile?.takeIf { it.canReminisce(now) }
        if (childhood != null && preferences.claimInstinctRecall(pet, day, childhood.evolvedAt)) {
            return recalledEffect(requireNotNull(childhood.childhoodMoment), 1f)
        }
        // An anniversary can follow evolution on the same day. Ordinary diary poses wait until tomorrow.
        if (status != null && home != null && habits.canOffer(now)) {
            val special: SpecialMoment? = specials.choose(home, this, now, status)
            if (special != null) {
                specials.markShown(special, now)
                preferences.claimInstinctRecall(pet, day, null)
                val emotion = if (special.kind == SpecialKind.REDISCOVER) CompanionEmotion.EXCITED else CompanionEmotion.CLOSE
                return EmotionalEffect(emotion, 1f, special.kind)
            }
        }
        val moment: SharedMoment = recall()?.takeIf { personality.established && it.daysAgo <= 7 } ?: return null
        if (!preferences.claimInstinctRecall(pet, day, null)) return null
        return recalledEffect(moment.action, .8f)
    }

    private fun recalledEffect(moment: BondMoment, strength: Float): EmotionalEffect? = when (moment) {
        BondMoment.PET -> EmotionalEffect(CompanionEmotion.CLOSE, strength)
        BondMoment.PLAY -> EmotionalEffect(CompanionEmotion.EXCITED, strength)
        BondMoment.FEED -> EmotionalEffect(CompanionEmotion.SERENE, strength)
        else -> null
    }

    private var sinceCheck = 0f
    private var pending: MemoryCue? = null
    internal val greetingDue: Boolean get() = pending != null || active != null
    private var remaining = 0f
    var active: MemoryCue? = null
        private set

    fun recall(): SharedMoment? = EmotionalHistory.recall(pet, history, clock())
    private val responses = preferences.responses(pet)
    private val habits: SharedHabits = preferences.habits(pet)
    private val specials: SpecialMoments = preferences.specialMoments(pet)

    fun chooseSpecial(home: CompanionHomeEntity?, status: PetStatusSnapshot): SpecialMoment? =
        specials.choose(home, this, clock(), status)

    fun showSpecial(choice: SpecialMoment): Unit {
        specials.markShown(choice, clock())
        if (choice.kind == SpecialKind.REDISCOVER) return
        active = MemoryCue(Reunion.SPECIAL, BondMoment.PET, choice)
        remaining = SPECIAL_SECONDS
    }
    fun sharedHabit(): SharedHabit? = habits.current(clock())
    fun ritual(habit: SharedHabit): CompanionRitual? = habits.ritual(habit, clock(), preferences.restSchedule)
    fun present(habit: SharedHabit, reserve: () -> Boolean): Boolean = habits.present(habit, clock(), reserve)
    fun canOfferHabit(): Boolean = habits.canOffer(clock())
    fun markHabitOffered(): Unit = habits.markOffered(clock())
    internal fun preferredResponse(): BondMoment? = responses.preferred

    fun hasLongAbsence(): Boolean = elapsed(clock()) >= HOURS_MS

    private fun elapsed(now: Long): Long {
        val last = preferences.lastSeen(pet)
        return if (last in 1L..now) now - last else 0L
    }

    /** Called only while the host actually displays this pet. Checkpoint long visits sparingly. */
    fun visit(delta: Float) {
        // Other species claim their memory only after reaching a safe resting point.
        if (!CompanionBond.supports(pet)) return
        sinceCheck += delta.coerceIn(0f, 1f)
        if (visiting && sinceCheck < CHECKPOINT_SECONDS) return
        val now = clock()
        if (!visiting) {
            val gap = elapsed(now)
            val memory = recall()
            val habit: SharedHabit? = habits.current(now)
            pending = when {
                gap >= DAYS_MS -> MemoryCue(Reunion.DAYS, BondMoment.PET)
                habit != null -> if (gap >= HOURS_MS) MemoryCue(Reunion.HOURS, BondMoment.PET) else null
                memory?.isRitual == true &&
                    (gap >= HOUR_MS || preferences.lastSeen(pet) == 0L) ->
                    MemoryCue(Reunion.RITUAL, memory.action)
                gap >= HOURS_MS -> MemoryCue(Reunion.HOURS,
                    memory?.action ?: preferredResponse() ?: personality.temperament.gesture ?: BondMoment.RETURN)
                else -> null
            }
            if (pending != null) checkedChildhood = true
            remaining = WAIT_SECONDS
            visiting = true
        }
        sinceCheck = 0f
        preferences.markSeen(pet, now)
    }

    /** A tired pet can welcome someone quietly, without asking for care or moving. */
    fun advanceGreeting(delta: Float, status: PetStatusSnapshot, ready: Boolean, quiet: Boolean,
                        visibleStage: PetStage = PetStage.ADULT): MemoryCue? {
        if (pending == null && active == null) {
            if (!visiting || checkedChildhood || !ready || quiet || visibleStage != PetStage.ADULT ||
                status.petId != pet.name.lowercase() ||
                status.condition != PetCondition.HEALTHY) return null
            return recallChildhood(status)
        }
        if (status.condition == PetCondition.HIBERNATING || status.petId != pet.name.lowercase() ||
            (quiet && ((pending ?: active)?.reunion == Reunion.RITUAL ||
                active?.reunion == Reunion.CHILDHOOD || active?.special != null))) {
            dismiss()
            return null
        }
        return advance(delta, ready, status.energy)
    }

    /** The wait for a safe pose and the visible greeting have independent deadlines. */
    fun advance(delta: Float, ready: Boolean, energy: Int): MemoryCue? {
        remaining -= delta.coerceIn(0f, .1f)
        if (remaining <= 0f) dismiss()
        val cue = pending ?: return null
        if (!ready) return null
        pending = null
        active = if (energy < 50 && (cue.moment == BondMoment.PLAY || cue.moment == BondMoment.RETURN))
            MemoryCue(Reunion.HOURS, BondMoment.PET) else cue
        remaining = DISPLAY_SECONDS
        return active
    }

    fun dismiss() {
        active = null
        pending = null
    }

    fun leave() {
        if (visiting) preferences.markSeen(pet, clock())
        visiting = false
        checkedChildhood = false
        waitingForEnergy = false
        dismiss()
    }

    companion object {
        private const val HOUR_MS = 3_600_000L
        private const val HOURS_MS = 4 * HOUR_MS
        private const val DAYS_MS = 48 * HOUR_MS
        private const val WAIT_SECONDS = 15f
        private const val DISPLAY_SECONDS = 6f
        private const val SPECIAL_SECONDS: Float = 3.2f
        private const val CHECKPOINT_SECONDS = 900f
    }
}
