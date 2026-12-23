package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/** Fixed desktop source-camera calibration, shared with render review fixtures. */
object PetArtworkScale {
    /**
     * Species proportions are independent of atlas camera calibration. Tela is a
     * small spider and Patito is a duck, so both stay visibly smaller than the rest
     * on every surface (overlay, Inicio, cuidados y nubes de sueño).
     */
    fun speciesSize(petType: PetType, stage: PetStage = PetStage.ADULT): Float = growthScale(petType, stage) * when (petType) {
        PetType.TELA -> .60f
        PetType.PATITO -> PATITO_SPECIES_SIZE
        else -> 1f
    }

    /** Relative body size after compensating for how much of a cell the artwork fills. */
    fun growthScale(petType: PetType, stage: PetStage): Float = if (stage == PetStage.ADULT) 1f else when (petType) {
        // At the adult camera these three babies cover up to 128% of adult pixels.
        PetType.CORGI -> .73f
        PetType.GINGER -> .70f
        PetType.LUMI -> .76f
        PetType.MOKI -> .72f
        PetType.TARO -> .74f
        PetType.PATITO -> .78f
        // Bloop's round baby silhouette fills 2.4 times the adult's area at 1:1.
        PetType.BLOOP -> .55f
        PetType.ANGEL -> .73f
        PetType.DIABLILLO -> .72f
        PetType.YUKI -> .74f
        PetType.MENTA -> .76f
        // Baby Tela fills 1.67x the adult silhouette area at the same camera.
        PetType.TELA -> .61f
    }
    /** Care atlases have their own source camera, independent of the desktop bank. */
    fun desktopCare(petType: PetType): Float = when (petType) {
        // Angel's care bank has a tighter face/halo camera than its native hover sheet.
        // Keep one stable bank scale so wings and prayer poses retain their proportions.
        PetType.ANGEL -> .70f
        else -> .94f * speciesSize(petType)
    }

    fun forPet(petType: PetType, stage: PetStage = PetStage.ADULT): Float =
        forPetAdult(petType) * speciesSize(petType, stage) * stageArtworkScale(petType, stage)

    /** Normalize the source camera before applying [growthScale]. */
    fun stageArtworkScale(petType: PetType, stage: PetStage): Float =
        if (stage == PetStage.ADULT) 1f else when (petType) {
            PetType.PATITO -> PATITO_BABY_ARTWORK_SCALE
            // The desktop atlas includes a 16px guard on each side of the original 384px camera.
            PetType.DIABLILLO -> 416f / 384f
            else -> 1f
        }

    private fun forPetAdult(petType: PetType): Float = when (petType) {
        PetType.MOKI -> 1.000f          // referencia: idle perch 0.802
        PetType.CORGI -> 0.996f         // idle REST corgi_6 0.805 -> 0.802
        PetType.BLOOP -> 1.112f         // idle fantasma_1 0.721 -> 0.802
        PetType.ANGEL -> 0.875f         // hover/prayer (celda sheet) 0.917 -> 0.802
        PetType.GINGER -> 0.875f        // sit/groom (celda sheet) 0.917 -> 0.802
        PetType.DIABLILLO -> 0.929f     // idle 0.863 -> 0.802
        PetType.PATITO -> 1.317f        // calibración del banco adulto; speciesSize lo reduce
        PetType.YUKI -> 0.901f          // idle alto Pixar opaco 0.891 -> 0.802
        PetType.TARO -> 0.929f          // idle tortuga (hoja nueva) 0.863 -> 0.802
        PetType.MENTA -> 0.908f         // idle serpiente Pixar opaco 0.883 -> 0.802
        PetType.TELA -> 0.880f
        PetType.LUMI -> 0.963f          // idle Lumi V2 0.833 -> 0.802
    }

    /**
     * Tight overlay window (px) that wraps the drawn pet with a small margin
     * for animation. A smaller touchable window prevents transparent margins
     * from swallowing touches meant for the app below.
     */
    fun overlayWindowSize(petType: PetType, petSpriteSize: Int, stage: PetStage = PetStage.ADULT): Int {
        val wrap: Float = maxOf(1f, forPet(petType, stage)) * OVERLAY_ANIMATION_MARGIN
        return (petSpriteSize * wrap).toInt().coerceAtLeast(petSpriteSize)
    }

    private const val OVERLAY_ANIMATION_MARGIN: Float = 1.25f
    /** Un pato debe leerse como mascota pequeña frente a zorros, gatos o tortugas. */
    private const val PATITO_SPECIES_SIZE: Float = 0.72f
    /** 175 / 213: alto visible del Patito adulto entre el del bebé en la celda. */
    private const val PATITO_BABY_ARTWORK_SCALE: Float = 0.822f
}
