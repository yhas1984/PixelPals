package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect

/** Shared by Home and the overlay before building any hit mask or measuring the sprite. */
internal object PetMotionAtlas {
    private const val GINGER_BABY: String = "pets/ginger/baby/ginger_motion_v2.png"
    private const val GINGER_CARE: String = "pets/ginger/baby/care_v1.png"
    private const val LUMI_ADULT: String = "pets/lumi/lumi_motion_v2.png"
    private const val CELL: Int = 384

    // Reviewed gaps between the back and tail, in source pixels (four columns).
    // Eye reflections and the pale tip of the tail must stay outside the key.
    private val gaps: Map<Int, Rect> = mapOf(
        0 to Rect(238, 224, 300, 278),
        1 to Rect(216, 234, 264, 274),
        16 to Rect(222, 226, 266, 268),
        18 to Rect(186, 142, 268, 230),
    )

    private val careGaps: Map<Int, Rect> = mapOf(
        5 to Rect(160, 86, 178, 99),
        8 to Rect(150, 166, 184, 194),
        9 to Rect(150, 165, 184, 192),
        11 to Rect(154, 156, 193, 188),
        15 to Rect(151, 148, 187, 184),
        20 to Rect(150, 149, 187, 181),
        22 to Rect(147, 145, 185, 182),
    )

    fun decode(assets: AssetManager, path: String, sample: Int = 1): Bitmap? {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inMutable = path == GINGER_BABY || path == GINGER_CARE || path == LUMI_ADULT
        }
        val bitmap: Bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        if (path == LUMI_ADULT && sample in 1..2 && bitmap.width * sample == CELL * 8 &&
            bitmap.height * sample == CELL * 5) {
            // Only the triangular white matte between the legs in front_social's raised-paw pose.
            val x: Int = 2 * CELL
            val y: Int = 3 * CELL
            for (row in (y + 312) / sample until (y + 364) / sample) {
                for (col in (x + 158) / sample until (x + 208) / sample) {
                    val pixel: Int = bitmap.getPixel(col, row)
                    if (Color.blue(pixel) > 206 && kotlin.math.abs(Color.red(pixel) - Color.blue(pixel)) < 22 &&
                        Color.green(pixel) > 206) bitmap.setPixel(col, row, Color.TRANSPARENT)
                }
            }
        } else if (path == GINGER_CARE && sample == 1 && bitmap.width == 1024 && bitmap.height == 1536) {
            for ((frame, bounds) in careGaps) {
                keyGap(bitmap, Rect(bounds).apply { offset(frame % 4 * 256, frame / 4 * 256) })
            }
        } else if (path == GINGER_BABY && sample in 1..2 &&
            bitmap.width * sample == CELL * 4 && bitmap.height * sample == CELL * 5) {
            for ((frame, bounds) in gaps) {
                val x: Int = (frame % 4 * CELL + bounds.left) / sample
                val y: Int = (frame / 4 * CELL + bounds.top) / sample
                keyGap(bitmap, Rect(x, y, x + bounds.width() / sample, y + bounds.height() / sample))
            }
        }
        return bitmap
    }

    private fun keyGap(bitmap: Bitmap, area: Rect): Unit {
        val width: Int = area.width()
        val height: Int = area.height()
        val pixels: IntArray = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, area.left, area.top, width, height)
        val white: BooleanArray = BooleanArray(pixels.size) { i ->
            val color: Int = pixels[i]
            // The lightest tail strands are cream, with slightly less blue than the matte.
            Color.alpha(color) > 128 && Color.blue(color) >= 246 && Color.green(color) >= 246 &&
                Color.red(color) >= 246 && Color.red(color) - Color.blue(color) <= 8
        }
        // Isolated white pixels in the fluffy tail are highlights. Require a solid patch.
        val core: BooleanArray = BooleanArray(pixels.size)
        for (row in 0 until height - 1) for (column in 0 until width - 1) {
            val i: Int = row * width + column
            if (white[i] && white[i + 1] && white[i + width] && white[i + width + 1]) {
                core[i] = true
                core[i + 1] = true
                core[i + width] = true
                core[i + width + 1] = true
            }
        }
        for (i in pixels.indices) {
            if (core[i]) pixels[i] = Color.TRANSPARENT
            else if (i % width in 1 until width - 1 && i >= width && i < pixels.size - width &&
                (core[i - 1] || core[i + 1] || core[i - width] || core[i + width])) {
                pixels[i] = softenEdge(pixels[i])
            }
        }
        bitmap.setPixels(pixels, 0, width, area.left, area.top, width, height)
    }

    /** Retain the warm whisker strands where the original white backdrop blended into them. */
    private fun softenEdge(color: Int): Int {
        val blue: Int = Color.blue(color)
        val coverage: Int = (Color.red(color) - blue - 12).coerceIn(0, 52)
        if (blue < 190 || coverage == 52) return color
        if (coverage == 0) return Color.TRANSPARENT
        fun unblend(channel: Int): Int = (255 - (255 - channel) * 52 / coverage).coerceAtLeast(0)
        return Color.argb(Color.alpha(color) * coverage / 52, unblend(Color.red(color)),
            unblend(Color.green(color)), unblend(blue))
    }
}
