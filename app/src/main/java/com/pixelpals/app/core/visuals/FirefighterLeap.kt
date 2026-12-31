package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.motion.CorgiLeap
import com.pixelpals.app.core.stage.PetStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Only the requested side is leased. A cancelled decode releases its own lease after IO. */
internal class FirefighterLeap(assets: AssetManager, stage: PetStage, left: Boolean) : AutoCloseable {
    val clock = CorgiLeap(stage)
    private var lease: MotionSheetCache.Use? = null
    private var sheet: Bitmap? = null
    private val src = Rect()
    private val dest = RectF()
    val ready: Boolean get() = sheet != null
    private val load = CoroutineScope(Dispatchers.Main.immediate).launch {
        val owner = MotionSheetCache.Use()
        try {
            sheet = withContext(Dispatchers.IO) {
                BomberoSheets.obtain(assets, stage, owner, if (left) "bombero_i" else "bombero")
            }
            lease = owner
        } catch (_: IOException) {
            // The regular gait remains available if an optional asset cannot be opened.
        } finally {
            if (lease == null) owner.close()
        }
    }

    override fun close() {
        load.cancel()
        sheet = null
        lease?.close()
        lease = null
    }

    fun draw(canvas: Canvas, paint: Paint, cell: RectF, seconds: Float, airborneWindow: Boolean) {
        val bitmap = sheet ?: return
        val index = clock.frame(seconds)
        val side = bitmap.width / 3
        val x = index % 3 * side
        val y = index / 3 * side
        src.set(x, y, x + side, y + side)
        dest.set(cell)
        val lift = if (airborneWindow) 0f else clock.lift(seconds)
        dest.offset(0f, (GROUND_SHIFT - lift) * dest.height())
        canvas.drawBitmap(bitmap, src, dest, paint)
    }

    fun hit(seconds: Float, x: Int, y: Int): Boolean {
        val bitmap = sheet ?: return false
        val index = clock.frame(seconds)
        val side = bitmap.width / 3
        val row = y - (GROUND_SHIFT * side + .5f).toInt()
        return x in 0 until side && row in 0 until side &&
            bitmap.getPixel(index % 3 * side + x, index / 3 * side + row) ushr 24 >= 32
    }

    private companion object {
        const val GROUND_SHIFT = com.pixelpals.app.core.motion.CorgiArtworkScale.ORIGINAL_GROUND - 238f / 256f
    }
}
