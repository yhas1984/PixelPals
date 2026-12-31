package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/**
 * One relay per companion in the study, shared by its two actors. Observe the existing
 * response first. Only the originating surface may finish it with the optional gesture.
 * Input times are monotonic milliseconds, supplied by the event source, never wall time.
 */
internal class GestureReply(private val pet: PetType) {
    enum class Surface { HOME, OVERLAY }
    private var lastEvent = -1L
    private var lastStart: Long? = null
    private var source: Surface? = null
    private var age: PetStage? = null
    private var playing = false
    private var duration = 0

    fun notice(event: Long, host: Surface, reaction: ContextReactions, equipped: Boolean): Boolean {
        if (event < 0 || event <= lastEvent) return false
        lastEvent = event
        cancel()
        val accepted = when (pet) {
            PetType.GINGER -> reaction.active == ContextCue.STROKE || reaction.active == ContextCue.CUDDLE
            PetType.CORGI, PetType.LUMI -> reaction.active == ContextCue.WELCOME
            else -> false
        }
        if (!equipped || !accepted || reaction.night || lastStart?.let { event - it < 90_000L } == true)
            return false
        source = host
        age = reaction.stage
        duration = GestureScore(pet, reaction.stage).duration
        return true
    }

    /** Null leaves the existing animation entirely in charge. A cancellation never queues a retry. */
    fun sample(host: Surface, now: Long, stage: PetStage, reaction: ContextReactions, available: Boolean): Int? {
        if (source != host) return null
        if (!available || stage != age || reaction.stage != stage || reaction.night || now < lastEvent ||
            now - lastEvent > 5_000L || (playing && !reaction.canRespond)) {
            cancel()
            return null
        }
        if (!playing) {
            if (!reaction.canRespond || reaction.awaitingFollowUp) return null
            playing = true
            lastStart = now
        }
        val time = now - requireNotNull(lastStart)
        if (time in 0L..duration.toLong()) return time.toInt()
        cancel()
        return null
    }

    fun cancel() {
        source = null
        age = null
        playing = false
    }
}
