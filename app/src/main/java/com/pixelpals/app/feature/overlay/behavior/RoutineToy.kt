package com.pixelpals.app.feature.overlay.behavior

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import java.io.IOException
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Silent play stays inside the pet canvas. No additional hit region, overlay or care session. */
internal class RoutineToy(context: Context, pet: PetType, scope: CoroutineScope) {
    private val yarn = pet == PetType.GINGER
    private val bounds = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var bitmap: Bitmap? = null
    val loaded: Boolean get() = bitmap != null
    private var ticket: Long? = null

    fun clearTarget() {
        ticket = null
        bounds.setEmpty()
    }

    fun hits(x: Float, y: Float): Long? = ticket?.takeIf { bounds.contains(x, y) }

    internal fun targetBounds(): RectF = RectF(bounds)

    init {
        val assets = context.assets
        scope.launch {
            bitmap = withContext(Dispatchers.IO) {
                try {
                    assets.open("home3d/starters/${pet.name.lowercase()}_toy.webp").use { BitmapFactory.decodeStream(it) }
                } catch (_: IOException) { null }
            }
        }
    }

    fun draw(canvas: Canvas, size: Float, left: Boolean, baseline: Float, progress: Float, runId: Long? = null) {
        clearTarget()
        val art = bitmap ?: return
        val t = progress.coerceIn(0f, 1f)
        val r = size * if (yarn) .104f else .09f
        val side = if (left) -1f else 1f
        val reach = min(canvas.width / 2f - r - 2f, size * .5f).coerceAtLeast(0f)
        val nudge = if (yarn) t else sin(t * 3.141593f)
        val x = canvas.width / 2f + side * reach * (1f - .42f * nudge)
        val y = min(canvas.height - r - 2f, canvas.height / 2f + baseline - r)
        bounds.set(x - r, y - r, x + r, y + r)
        paint.alpha = (255f * min(t * 6f, (1f - t) * 5f).coerceIn(0f, 1f)).toInt()
        if (paint.alpha >= 60) ticket = runId
        canvas.drawBitmap(art, null, bounds, paint)
    }
}
