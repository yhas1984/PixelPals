package com.pixelpals.app.core.visuals

import android.graphics.ColorMatrixColorFilter
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/**
 * Map black and white independently, preserving the painted detail and alpha mask.
 * The small lift at the dark end keeps the baby linework soft. The night pass picks up
 * the room's cool light without applying the backdrop's heavy tint to eyes or fur.
 * All values are materialised at selection time, never in the animation loop.
 */
internal class CompanionPalette private constructor(
    ink: Int, paper: Int, accentRgb: Int, val footprint: Float, baby: Boolean,
) {
    val accent = accentRgb or 0xff000000.toInt()
    val rim = mix(0x302339, accentRgb, .38f)
    val enamel = mix(0xfffcf4, accentRgb, if (baby) .16f else .09f)
    val sky = mix(0x555880, accentRgb, .30f)
    val daylight = tone(ink, paper, baby, false)
    val moonlight = tone(ink, paper, baby, true)

    companion object {
        private val palettes = Array(PetType.entries.size) { i ->
            Array(PetStage.entries.size) { j -> lazy { create(PetType.entries[i], PetStage.entries[j]) } }
        }

        fun forPet(pet: PetType, stage: PetStage): CompanionPalette = palettes[pet.ordinal][stage.ordinal].value

        private fun create(pet: PetType, stage: PetStage): CompanionPalette {
            val baby = stage == PetStage.BABY
            // Shadow, highlight, accent, half-width of the supporting surface in body units.
            return when (pet) {
                PetType.CORGI -> CompanionPalette(0x100807, 0xfff9e9, 0xf06948, .34f, baby)
                PetType.GINGER -> CompanionPalette(0x120910, 0xfff2e7, 0xf16d91, .27f, baby)
                PetType.LUMI -> CompanionPalette(0x0b0917, 0xfffbe9, 0x24c4cb, .30f, baby)
                PetType.MOKI -> CompanionPalette(0x031515, 0xe7fff9, 0x19bda0, .35f, baby)
                PetType.TARO -> CompanionPalette(0x0c1004, 0xf7ffdc, 0x93bd32, .40f, baby)
                PetType.PATITO -> CompanionPalette(0x190e05, 0xfff7dc, 0xf2a125, .27f, baby)
                PetType.BLOOP -> CompanionPalette(0x100b23, 0xe8e5ff, 0x9674ef, .29f, baby)
                PetType.ANGEL -> CompanionPalette(0x15091c, 0xf1e3cc, 0xe4a342, .25f, baby)
                PetType.DIABLILLO -> CompanionPalette(0x22101a, 0xffebdc, 0xea4955, .28f, baby)
                PetType.YUKI -> CompanionPalette(0x04132a, 0xe8f5ff, 0x459be6, .32f, baby)
                PetType.MENTA -> CompanionPalette(0x041807, 0xeeffea, 0x52bb6d, .37f, baby)
                PetType.TELA -> CompanionPalette(0x1c0c2e, 0xffecff, 0xc077e8, .33f, baby)
            }
        }

        private fun mix(a: Int, b: Int, weight: Float): Int {
            fun channel(shift: Int) = (((a shr shift) and 255) * (1f - weight) +
                ((b shr shift) and 255) * weight).toInt() shl shift
            return 0xff000000.toInt() or channel(16) or channel(8) or channel(0)
        }

        private fun tone(ink: Int, paper: Int, baby: Boolean, night: Boolean): ColorMatrixColorFilter {
            val matrix = FloatArray(20)
            for (i in 0..2) {
                val shift = 16 - i * 8
                val low = ((ink shr shift) and 255) + (if (baby) 6f else 0f) + (if (night) i * 2f else 0f)
                val high = ((paper shr shift) and 255) * (if (night) .89f + .055f * i else 1f)
                matrix[i * 6] = (high - low) / 255f
                matrix[i * 5 + 4] = low
            }
            matrix[18] = 1f
            return ColorMatrixColorFilter(matrix)
        }
    }
}
