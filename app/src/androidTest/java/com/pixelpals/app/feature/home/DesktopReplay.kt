package com.pixelpals.app.feature.home

import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel

/** Offscreen counterparts of HomeSceneView.loadPet(stage) and reviewSeed. */
internal fun IsolatedHomeContext.replayDesktop(
    pet: PetType, stage: PetStage, size: Int = 288, random: PetRandom = SeededPetRandom(42)
) = PetView(this, 1080, 2400, size, pet, petStage = stage, motionRandom = random)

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
