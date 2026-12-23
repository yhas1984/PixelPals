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
    fun `patito baby uses adult-sized artwork and a tighter overlay window`() {
        val sprite = 240f
        assertEquals(.72f, PetArtworkScale.speciesSize(PetType.PATITO), .0001f)
        val adultScale = PetArtworkScale.forPet(PetType.PATITO, PetStage.ADULT)
        val babyScale = PetArtworkScale.forPet(PetType.PATITO, PetStage.BABY)
        assertEquals(1.317f * .72f, adultScale, .0001f)
        assertEquals(adultScale * .822f, babyScale, .0001f)

        val adultVisibleHeight = 175f / 256f * sprite * adultScale
        val babyVisibleHeight = 213f / 256f * sprite * babyScale
        assertEquals(adultVisibleHeight, babyVisibleHeight, .5f)
        assertTrue("Patito adulto debe ser claramente menor que la referencia", adultVisibleHeight < 165f)

        assertEquals(300, PetArtworkScale.overlayWindowSize(PetType.PATITO, 240, PetStage.ADULT))
        assertEquals(300, PetArtworkScale.overlayWindowSize(PetType.PATITO, 240, PetStage.BABY))
        assertEquals(PetArtworkScale.forPet(PetType.PATITO), adultScale, 0f)
    }
}
