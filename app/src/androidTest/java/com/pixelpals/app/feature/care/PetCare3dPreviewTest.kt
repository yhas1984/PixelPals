package com.pixelpals.app.feature.care

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every pet with 3D art resolves it; the remaining roster keeps the 2D fallback. */
class PetCare3dPreviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val petsWithout3d = setOf(PetType.NUBE_MICHI, PetType.JELLY, PetType.PIRU)

    @Test fun everySupportedPetHasBackdropStartersIconsAndBloopPoses() {
        runBlocking {
            for (pet in PetType.entries) {
                val art = PetCare3dPreview.load(context, pet)
                if (pet in petsWithout3d) {
                    assertNull("preview art fallback " + pet, art)
                    continue
                }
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
                    val icon = PetCare3dPreview.loadIcon(context, pet, action)
                    if (pet in petsWithout3d) assertNull(pet.name + "/" + action.name, icon)
                    else assertNotNull(pet.name + "/" + action.name, icon)
                }
            }
        }
    }
}
