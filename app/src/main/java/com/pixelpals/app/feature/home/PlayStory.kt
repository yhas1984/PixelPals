package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import java.util.EnumMap

internal enum class StoryStep { PREPARE, ACTION, WAIT, CLOSE }

/** Only this intent crosses surfaces. All geometry and input belong to the visible host. */
internal data class StoryTicket(
    val id: Long,
    val pet: PetType,
    val surface: CareSceneOrigin,
    val deadline: Long,
    val familiar: Boolean,
    val ritualBall: Boolean = false,
    val rediscovery: Boolean = false,
)

/** Main-thread ownership. Handing off replaces the ticket, invalidating stale taps and callbacks. */
internal class StorySessions {
    private var sequence: Long = 0L
    private val current = EnumMap<PetType, StoryTicket>(PetType::class.java)
    private val paused = EnumMap<PetType, StoryTicket>(PetType::class.java)

    fun available(pet: PetType, now: Long): Boolean {
        expire(pet, now)
        return pet !in current && pet !in paused
    }

    fun begin(pet: PetType, surface: CareSceneOrigin, now: Long, familiar: Boolean,
              ritualBall: Boolean = false, rediscovery: Boolean = false): StoryTicket? {
        if (!available(pet, now)) return null
        return StoryTicket(++sequence, pet, surface, now + CompanionInitiative.RESPONSE_MS, familiar, ritualBall, rediscovery)
            .also { current[pet] = it }
    }

    fun owns(ticket: StoryTicket, now: Long): Boolean =
        current[ticket.pet] === ticket && now < ticket.deadline

    fun release(ticket: StoryTicket, now: Long) {
        if (current[ticket.pet] !== ticket) return
        current.remove(ticket.pet)
        if (now < ticket.deadline) paused[ticket.pet] = ticket
    }

    fun take(pet: PetType, surface: CareSceneOrigin, now: Long): StoryTicket? {
        expire(pet, now)
        val pending = paused[pet] ?: return null
        if (pending.surface == surface) return null
        paused.remove(pet)
        return pending.copy(surface = surface).also { current[pet] = it }
    }

    fun finish(ticket: StoryTicket) {
        if (current[ticket.pet] === ticket) current.remove(ticket.pet)
    }

    fun discardPending(pet: PetType) { paused.remove(pet) }

    private fun expire(pet: PetType, now: Long) {
        if (current[pet]?.let { now >= it.deadline } == true) current.remove(pet)
        if (paused[pet]?.let { now >= it.deadline } == true) paused.remove(pet)
    }
}

/** Skip missed beats instead of queuing gestures behind a turn, a conversation or a handoff. */
internal class PlayStory(val ticket: StoryTicket) {
    private var delivered: StoryStep? = null
    var step: StoryStep = StoryStep.PREPARE
        private set
    var progress: Float = 0f
        private set
    val toyProgress: Float get() = when {
        progress < .24f -> progress * 2f
        progress < .87f -> .48f + (progress - .24f) * .22f
        else -> .6186f + (progress - .87f) * .3814f / .13f
    }.coerceIn(0f, 1f)

    fun advance(now: Long, stage: PetStage, personality: LearnedPersonality, ready: Boolean): ContextPose? {
        val left = ticket.deadline - now
        if (left <= 0L) return null
        progress = (1f - left.toFloat() / CompanionInitiative.RESPONSE_MS).coerceIn(0f, 1f)
        val pace = personality.invitationDelay().coerceIn(.9f, 1.15f) * if (stage == PetStage.BABY) .9f else 1f
        step = when {
            progress < .135f * pace -> StoryStep.PREPARE
            progress < .34f * pace -> StoryStep.ACTION
            progress < .93f -> StoryStep.WAIT
            else -> StoryStep.CLOSE
        }
        if (!ready || delivered == step) return null
        delivered = step
        return when (step) {
            StoryStep.PREPARE -> when (ticket.pet) {
                PetType.CORGI -> ContextPose.SNIFF
                PetType.GINGER -> ContextPose.WATCH
                else -> ContextPose.SPARK
            }
            StoryStep.ACTION -> when (ticket.pet) {
                PetType.CORGI -> ContextPose.INVITE
                PetType.GINGER -> ContextPose.TAIL
                else -> ContextPose.MAGIC
            }
            StoryStep.WAIT -> when (ticket.pet) {
                PetType.CORGI -> ContextPose.LOOK
                PetType.GINGER -> ContextPose.STALK
                else -> ContextPose.GLOW
            }
            StoryStep.CLOSE -> null
        }
    }
}
