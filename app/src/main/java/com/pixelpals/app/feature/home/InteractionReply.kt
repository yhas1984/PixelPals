package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction

/** A local acknowledgement is separate from the lasting emotion shared by the two hosts. */
internal class InteractionReply {
    private var effect: EmotionalEffect? = null
    private var requestedAt: Long = 0L
    private var lastStroke: Long? = null
    val pending: Boolean get() = effect != null

    fun offer(action: CareSceneAction, now: Long, direct: Boolean = false): Boolean {
        if (direct && lastStroke?.let { now - it in 0 until STROKE_INTERVAL_MS } == true) return false
        clear()
        if (action == CareSceneAction.REST) return false
        val emotion: CompanionEmotion = CompanionEmotion.after(action) ?: return false
        if (direct) lastStroke = now
        requestedAt = now
        effect = EmotionalEffect(emotion, if (direct) .65f else .85f)
        return true
    }

    /** Wait for a safe footprint. Never play yesterday's response after a long pause. */
    fun take(now: Long, planted: Boolean): EmotionalEffect? {
        val current: EmotionalEffect = effect ?: return null
        if (now - requestedAt !in 0 until MAX_WAIT_MS) {
            clear()
            return null
        }
        if (!planted) return null
        clear()
        return current
    }

    fun clear(): Unit { effect = null }

    private companion object {
        const val STROKE_INTERVAL_MS: Long = 1_200L
        const val MAX_WAIT_MS: Long = 6_000L
    }
}
