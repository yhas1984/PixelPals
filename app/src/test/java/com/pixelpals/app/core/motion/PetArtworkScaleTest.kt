package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetArtworkScaleTest {
    @Test
    fun `overlay window wraps larger artwork without shrinking below the pet`() {
        val size = 80
        assertEquals(100, PetArtworkScale.overlayWindowSize(PetType.CORGI, size))
        assertEquals(100, PetArtworkScale.overlayWindowSize(PetType.TELA, size))
        assertTrue(PetType.entries.all { PetArtworkScale.overlayWindowSize(it, size) >= size })
    }

    @Test
    fun `patito baby keeps the calibrated source camera and remains visibly smaller`() {
        val sprite = 240f
        assertEquals(.72f, PetArtworkScale.speciesSize(PetType.PATITO), .0001f)
        val adultScale = PetArtworkScale.forPet(PetType.PATITO, PetStage.ADULT)
        val babyScale = PetArtworkScale.forPet(PetType.PATITO, PetStage.BABY)
        assertEquals(1.317f * .72f, adultScale, .0001f)
        assertEquals(adultScale * .822f * .78f, babyScale, .0001f)

        val adultVisibleHeight = 175f / 256f * sprite * adultScale
        val babyVisibleHeight = 213f / 256f * sprite * babyScale
        assertEquals(adultVisibleHeight * .78f, babyVisibleHeight, .5f)
        assertTrue("Patito adulto debe ser claramente menor que la referencia", adultVisibleHeight < 165f)

        assertEquals(300, PetArtworkScale.overlayWindowSize(PetType.PATITO, 240, PetStage.ADULT))
        assertEquals(300, PetArtworkScale.overlayWindowSize(PetType.PATITO, 240, PetStage.BABY))
        assertEquals(PetArtworkScale.forPet(PetType.PATITO), adultScale, 0f)
    }

    @Test
    fun `imp packing guard preserves the desktop camera before growth`() {
        val adult = PetArtworkScale.forPet(PetType.DIABLILLO)
        val baby = PetArtworkScale.forPet(PetType.DIABLILLO, PetStage.BABY)
        assertEquals(adult * .72f, baby * 384f / 416f, .0001f)
    }

    @Test
    fun `growth only scales the reviewed baby packs`() {
        for (pet in PetType.entries) {
            val ratio = PetArtworkScale.speciesSize(pet, PetStage.BABY) / PetArtworkScale.speciesSize(pet)
            if (pet == PetType.BLOOP) {
                assertTrue(2.41f * ratio * ratio in 0.65f..0.80f)
            } else if (pet == PetType.TELA) {
                assertTrue(1.67f * ratio * ratio in .58f.. .70f)
            } else if (pet in setOf(PetType.YUKI, PetType.MENTA, PetType.MOKI, PetType.TARO, PetType.PATITO, PetType.ANGEL, PetType.DIABLILLO)) {
                assertTrue(ratio in 0.70f..0.80f)
            } else assertEquals(1f, ratio, .001f)
        }
    }
}
