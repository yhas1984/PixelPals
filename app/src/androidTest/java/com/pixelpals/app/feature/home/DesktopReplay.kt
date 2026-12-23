package com.pixelpals.app.feature.home

import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.ImpBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.cancel

/** Offscreen counterparts of HomeSceneView.loadPet(stage) and reviewSeed. */
internal fun IsolatedHomeContext.replayDesktop(
    pet: PetType, stage: PetStage, size: Int = 288, random: PetRandom = SeededPetRandom(42)
) = PetView(this, 1080, 2400, size, pet, petStage = stage, motionRandom = random)

/** An offscreen loop runs thousands of ticks without yielding the main thread.
 * The adult imp publishes eight frames before the last two breath poses arrive. */
internal suspend fun PetView.awaitInstinctActor(): BaseBehavior {
    val actor = PetView::class.java.getDeclaredField("behaviorLazy").apply { isAccessible = true }.get(this) as BaseBehavior
    val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
    val status = PetView::class.java.getDeclaredField("statusLoaded").apply { isAccessible = true }
    withTimeout(10_000) {
        while (loading.getBoolean(actor) || !status.getBoolean(this@awaitInstinctActor) ||
            actor is ImpBehavior && !actor.readyForInstinct) delay(25)
    }
    return actor
}

/** Reproduce the nap that interrupted a blink before the end of a greeting or special moment. */
internal fun greetingRandom(pet: PetType): PetRandom = if (pet == PetType.GINGER) {
    object : PetRandom by SeededPetRandom(42) {
        override fun nextFloat() = .70f
    }
} else SeededPetRandom(42)

/** Offscreen views never receive onDetachedFromWindow. Stop their work before deleting preferences. */
internal fun PetView.releaseReplay() {
    fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(this)
    pauseAnimation()
    (field("behaviorLazy") as? BaseBehavior)?.destroy()
    (field("uiScope") as CoroutineScope).cancel()
}
