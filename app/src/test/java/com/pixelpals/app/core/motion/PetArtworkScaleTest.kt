package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetArtworkScaleTest {
    @Test
    fun `overlay window wraps larger artwork without shrinking below the pet`() {
        val size = 80
        assertEquals(130, PetArtworkScale.overlayWindowSize(PetType.JELLY, size))
        assertEquals(100, PetArtworkScale.overlayWindowSize(PetType.CORGI, size))
        assertEquals(100, PetArtworkScale.overlayWindowSize(PetType.TELA, size))
        assertTrue(PetType.entries.all { PetArtworkScale.overlayWindowSize(it, size) >= size })
    }
}
