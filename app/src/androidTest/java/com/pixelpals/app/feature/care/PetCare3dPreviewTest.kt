package com.pixelpals.app.feature.care

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every pet must resolve the shared 3D preview art during the debug integration pass. */
class PetCare3dPreviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everyPetHasBackdropStartersIconsAndBloopPoses() {
        runBlocking {
            for (pet in PetType.entries) {
                val art = PetCare3dPreview.load(context, pet)
                assertNotNull("preview art " + pet, art)
                assertNotNull("backdrop " + pet, art!!.backdrop)
                assertEquals("Bloop-only poses " + pet, pet == PetType.BLOOP, art.hasPoses)
                assertTrue("starter sprites " + pet, art.decor.size >= 24)
                if (pet == PetType.BLOOP) {
                    for (action in CareSceneAction.entries) assertNotNull(action.name, art.poseFor(action))
                }
            }
        }
    }

    @Test fun everyPetAndActionResolvesItsCloudIcon() {
        runBlocking {
            for (pet in PetType.entries) {
                for (action in CareSceneAction.entries) {
                    assertNotNull(pet.name + "/" + action.name, PetCare3dPreview.loadIcon(context, pet, action))
                }
            }
        }
    }
}