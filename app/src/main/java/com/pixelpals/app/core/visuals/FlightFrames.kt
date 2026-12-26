package com.pixelpals.app.core.visuals

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.pixelpals.app.R
import com.pixelpals.app.core.stage.PetStage

/** Keep the same pose indices for loose drawables and their equivalent sheet on both hosts. */
internal object FlightFrames {
    fun bloop(stage: PetStage): List<Int> =
        if (stage == PetStage.BABY) {
            listOf(
                R.drawable.bloop_baby_2d_float,
                R.drawable.bloop_baby_2d_peek,
                R.drawable.bloop_baby_2d_boo,
                R.drawable.bloop_baby_2d_giggle,
                R.drawable.bloop_baby_2d_shy,
                R.drawable.bloop_baby_2d_tender,
                R.drawable.bloop_baby_2d_poof,
                R.drawable.bloop_baby_2d_sleep,
            )
        } else {
            listOf(
                R.drawable.bloop_adult_2d_float,
                R.drawable.bloop_adult_2d_peek,
                R.drawable.bloop_adult_2d_boo,
                R.drawable.bloop_adult_2d_giggle,
                R.drawable.bloop_adult_2d_shy,
                R.drawable.bloop_adult_2d_tender,
                // The old poof contains a piece of the next cloud and a hollow face.
                // Fade the complete silhouette through the animated wisps instead.
                R.drawable.bloop_adult_2d_float,
                R.drawable.bloop_adult_2d_sleep,
            )
        }

    // The old loose PNG cuts through the adult's side and cloud. Read only the
    // complete rest pose (18) used by Home. Keep the same camera as the fitting room.
    @Suppress("DEPRECATION")
    private fun adultRest(resources: Resources, sample: Int): Bitmap {
        val pose = resources.assets.open("pets/bloop/care_v1.png").use {
            val decoder = requireNotNull(BitmapRegionDecoder.newInstance(it, false))
            try {
                val side = decoder.width / 4
                check(side * 6 == decoder.height)
                requireNotNull(decoder.decodeRegion(Rect(2 * side, 4 * side, 3 * side, 5 * side), null))
            } finally {
                decoder.recycle()
            }
        }
        val side = (768 / sample.coerceAtLeast(1)).coerceIn(1, 320)
        val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val bounds = Rect(0, 0, side, side).apply { inset(side / 10, side / 10) }
        Canvas(output).drawBitmap(pose, null, bounds, Paint(Paint.FILTER_BITMAP_FLAG))
        pose.recycle()
        return output
    }

    /** Apply the sprite boundaries once, before the room measures the opaque area or the
     * desktop scales and caches the frame. Coordinates are in the original 768 px cells. */
    fun decode(resources: Resources, id: Int, options: BitmapFactory.Options? = null): Bitmap? {
        if (id == R.drawable.bloop_adult_2d_sleep) return adultRest(resources, options?.inSampleSize ?: 1)
        val masked = id == R.drawable.bloop_baby_2d_poof || id == R.drawable.bloop_adult_2d_tender ||
            id == R.drawable.bloop_adult_2d_peek || id == R.drawable.diablillo_8
        if (!masked) return BitmapFactory.decodeResource(resources, id, options)
        val opts = options ?: BitmapFactory.Options()
        opts.inMutable = true
        val bitmap = BitmapFactory.decodeResource(resources, id, opts) ?: return null
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width / 768f, bitmap.height / 768f)
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        when (id) {
            R.drawable.bloop_baby_2d_poof -> canvas.drawRect(586f, 0f, 768f, 768f, clear)
            R.drawable.bloop_adult_2d_tender -> canvas.drawRect(480f, 0f, 768f, 768f, clear)
            R.drawable.bloop_adult_2d_peek -> canvas.drawRect(0f, 0f, 270f, 768f, clear)
            // The adult flame ends in a vertical seam at x=27. Taper only the outer
            // flame, leaving the hot core, mouth, and body anchored at the same pivot.
            R.drawable.diablillo_8 -> canvas.drawPath(Path().apply {
                moveTo(0f, 0f)
                lineTo(76f, 0f)
                lineTo(76f, 188f)
                cubicTo(68f, 241f, 45f, 237f, 87f, 291f)
                quadTo(68f, 289f, 42f, 271f)
                cubicTo(48f, 311f, 106f, 314f, 33f, 356f)
                quadTo(55f, 373f, 81f, 367f)
                cubicTo(74f, 399f, 40f, 386f, 35f, 429f)
                quadTo(48f, 417f, 84f, 418f)
                quadTo(68f, 474f, 96f, 536f)
                lineTo(0f, 536f)
                close()
            }, clear)
        }
        return bitmap
    }

    val imp: List<Int> = listOf(
        R.drawable.diablillo_0, R.drawable.diablillo_1, R.drawable.diablillo_2, R.drawable.diablillo_3, R.drawable.diablillo_4,
        R.drawable.diablillo_5, R.drawable.diablillo_6, R.drawable.diablillo_7, R.drawable.diablillo_8, R.drawable.diablillo_9,
    )
}
