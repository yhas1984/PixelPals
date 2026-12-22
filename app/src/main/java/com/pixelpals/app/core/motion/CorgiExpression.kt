package com.pixelpals.app.core.motion

import com.pixelpals.app.core.stage.PetStage

/** Planted poses from the motion atlas. A glance retraces the turn without changing heading. */
internal enum class CorgiExpression(val frames: List<Int>) {
    LOOK(listOf(0, 20, 21, 22, 22, 22, 22, 22, 21, 20, 0)),
    INVITE(listOf(0, 2, 2, 2, 2, 2, 0, 0, 20, 21, 22, 22, 22, 21, 20, 0)),
    SNIFF(listOf(0, 3, 3, 3, 3, 3, 3, 3, 0)),
    BLINK(listOf(0, 15, 16, 16, 17, 17, 17, 18, 19, 18, 17, 17, 17, 16, 16, 15, 0));

    val durationSeconds: Float get() = frames.size * STEP_MS / 1000f

    fun frameAt(seconds: Float): Int = frames[(seconds * 1000f / STEP_MS).toInt().coerceIn(frames.indices)]

    companion object {
        const val STEP_MS: Int = 100

        // Cell 2 is a grounded bow only in the puppy pack. The adult is mid-stride.
        fun bowFrame(stage: PetStage): Int = if (stage == PetStage.BABY) 2 else 0
    }
}

/** Presentation only. Shorter outings and more invitations for puppies, longer investigations for adults. */
internal class CorgiTemperament(private val stage: PetStage, private val random: PetRandom) {
    private var previous: CorgiExpression? = null

    fun nextWalkSeconds(): Float = if (stage == PetStage.BABY) 2.4f + random.nextFloat() * 1.6f
        else 3.8f + random.nextFloat() * 2.2f

    fun nextExpression(bond: Int): CorgiExpression {
        val roll: Float = random.nextFloat()
        val invitation: Float = (if (stage == PetStage.BABY) .35f else .18f) + bond.coerceIn(0, 100) * .001f
        val choice: CorgiExpression = when {
            roll < invitation -> CorgiExpression.INVITE
            roll < invitation + .22f -> CorgiExpression.LOOK
            roll < .78f -> CorgiExpression.SNIFF
            else -> CorgiExpression.BLINK
        }
        return remember(if (choice != previous) choice else when (choice) {
            CorgiExpression.LOOK -> CorgiExpression.SNIFF
            CorgiExpression.INVITE -> CorgiExpression.LOOK
            CorgiExpression.BLINK -> CorgiExpression.INVITE
            CorgiExpression.SNIFF -> CorgiExpression.BLINK
        })
    }

    fun greet(): CorgiExpression = remember(if (previous == CorgiExpression.INVITE) CorgiExpression.LOOK else CorgiExpression.INVITE)

    private fun remember(expression: CorgiExpression): CorgiExpression = expression.also { previous = it }
}
