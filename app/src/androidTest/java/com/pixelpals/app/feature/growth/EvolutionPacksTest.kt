package com.pixelpals.app.feature.growth

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Release gate for every baby pack: complete assets, icon, care atlas and home art. */
class EvolutionPacksTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everyPetHasCompleteBabyPackAndLoadsItsArt(): Unit = runBlocking {
        for (pet in PetType.entries) {
            assertTrue("complete pack " + pet, BabyPackGuard.isComplete(context.assets, pet))
            assertNotNull("required assets " + pet, BabyPackGuard.requiredAssets(pet))
            assertNotEquals("baby icon " + pet, pet.spriteResId, PetStageVisuals.iconRes(pet, PetStage.BABY))
            val pack = CarePoseLoader.load(context.assets, pet, PetStage.BABY)
            assertEquals("care frames " + pet, 24, pack.spec.atlas.frameCount)
            assertTrue("care transparency " + pet, pack.bitmap.hasAlpha())
            pack.bitmap.recycle()
            HomeLocomotion.load(context, pet, PetStage.BABY)
        }
    }
}
