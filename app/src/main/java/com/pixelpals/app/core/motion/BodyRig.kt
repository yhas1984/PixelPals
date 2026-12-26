package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.cos
import kotlin.math.sin

/** Joint positions in a 384-unit source cell, before camera scaling and mirroring. */
internal class BodyRig private constructor(
    private val neckX: Float, private val neckY: Float,
    private val earX: Float, private val earY: Float,
    private val tailX: Float, private val tailY: Float,
    private val tailSide: Float,
    val plantedY: Float = 320f,
) {
    private val head: FloatArray = FloatArray(COUNT)
    private val ear: FloatArray = FloatArray(COUNT)
    private val tail: FloatArray = FloatArray(COUNT)
    private val chest: FloatArray = FloatArray(COUNT)
    private val paws: FloatArray = FloatArray(COUNT)
    val vertices: FloatArray = FloatArray(COUNT * 2)

    init {
        for (i: Int in 0 until COUNT) {
            val x: Float = (i % STRIDE) * STEP
            val y: Float = (i / STRIDE) * STEP
            val planted: Float = fade((plantedY - y) / 56f)
            val lower: Float = if (tailSide < 0f || tailY > 300f) fade((y - tailY + 120f) / 74f)
                else fade((y - tailY + 240f) / 90f)
            val flank: Float = if (tailSide == 0f) 0f else fade(((x - tailX) * tailSide + 24f) / 68f) * lower
            tail[i] = flank * fade((tailY + 48f - y) / 64f) * planted
            head[i] = fade((neckY + 42f - y) / 96f) * (1f - tail[i]) * planted
            ear[i] = fade((earY - y) / 48f) * fade((94f - kotlin.math.abs(x - earX)) / 60f) * head[i]
            chest[i] = fade((y - neckY + 18f) / 58f) * planted * (1f - flank)
            // Only used while carried. Alternate fore and hind paws on the dog.
            paws[i] = fade((y - 284f) / 82f) * if (tailSide < 0f) 2f * fade((x - 128f) / 72f) - 1f else 1f
        }
    }

    /** Rotate around the ear root, then around the neck. The feet have zero weight. */
    fun pose(motion: BodyMotion): Unit {
        val headSin: Float = sin(motion.nod)
        val headCos: Float = cos(motion.nod) - 1f
        val earSin: Float = sin(motion.flick)
        val earCos: Float = cos(motion.flick) - 1f
        val tailSin: Float = sin(motion.wag)
        val tailCos: Float = cos(motion.wag) - 1f
        for (i: Int in 0 until COUNT) {
            val x: Float = (i % STRIDE) * STEP
            val y: Float = (i / STRIDE) * STEP
            val dx: Float = ear[i] * ((x - earX) * earCos - (y - earY) * earSin)
            val dy: Float = ear[i] * ((x - earX) * earSin + (y - earY) * earCos)
            val hx: Float = x + dx - neckX
            val hy: Float = y + dy - neckY
            // Limit the lever arm beyond the tip so the outer edge cannot fold into the legs.
            val tx: Float = (x - tailX).coerceIn(-92f, 92f)
            vertices[2 * i] = x + dx + head[i] * (hx * headCos - hy * headSin) +
                tail[i] * (tx * tailCos - (y - tailY) * tailSin) +
                chest[i] * (x - neckX) * motion.breath * .006f -
                kotlin.math.abs(paws[i]) * motion.tuck * (x - SIZE * .5f).coerceIn(-74f, 74f) * .11f
            vertices[2 * i + 1] = y + dy + head[i] * (hx * headSin + hy * headCos + motion.dip - motion.breath) +
                tail[i] * (tx * tailSin + (y - tailY) * tailCos) - chest[i] * motion.breath -
                paws[i] * motion.pawLift - kotlin.math.abs(paws[i]) * motion.tuck * 13f
        }
    }

    private fun fade(value: Float): Float {
        val t: Float = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        const val GRID: Int = 24
        const val SIZE: Float = 384f
        private const val STEP: Float = SIZE / GRID
        private const val STRIDE: Int = GRID + 1
        private const val COUNT: Int = STRIDE * STRIDE

        // The standing dog's paws start one mesh row higher than the seated poses.
        const val CORGI_STANDING_Y: Float = 19 * STEP

        fun create(pet: PetType, stage: PetStage, frame: Int): BodyRig {
            val baby: Boolean = stage == PetStage.BABY
            return when (pet) {
                PetType.CORGI -> when (frame) {
                    22 -> if (baby) BodyRig(194f, 265f, 132f, 179f, 130f, 266f, 0f)
                        else BodyRig(195f, 249f, 152f, 166f, 132f, 248f, 0f)
                    2 -> if (baby) BodyRig(240f, 280f, 283f, 207f, 105f, 214f, -1f)
                        else BodyRig(247f, 259f, 220f, 190f, 120f, 250f, -1f)
                    else -> if (baby) BodyRig(223f, 264f, 251f, 184f, 121f, 279f, -1f, CORGI_STANDING_Y)
                        else BodyRig(241f, 246f, 206f, 175f, 98f, 242f, -1f, CORGI_STANDING_Y)
                }
                PetType.GINGER -> if (frame == 16) BodyRig(170f, 230f, 130f, 120f, 254f, 333f, 1f)
                    else if (baby) BodyRig(184f, 245f, 109f, 111f, 265f, 331f, 1f)
                    else BodyRig(190f, 217f, 116f, 108f, 251f, 324f, 1f)
                PetType.LUMI -> if (baby) BodyRig(143f, 225f, 83f, 157f, 242f, 289f, 1f)
                    else BodyRig(145f, 215f, 94f, 156f, 233f, 293f, 1f)
                else -> error("Unsupported body rig for $pet")
            }
        }
    }
}
