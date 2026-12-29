package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

internal data class StoreRoomArt(
    val pet: PetType,
    val stage: PetStage,
    val environment: HomeEnvironment,
    val backdrop: Bitmap? = null,
    val portrait: Bitmap? = null,
    val loading: Boolean = false,
)

/** Static comparison, isolated from the editable room and its placement grid. */
class StoreDecorationStage(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds = RectF()
    private val painter by lazy { HomeScenePainter() }
    internal var room: StoreRoomArt? = null
        private set
    private var item: Decoration? = null
    private var sprite: Bitmap? = null
    internal val hasSprite: Boolean get() = sprite != null
    private var featured: Boolean = false
    internal var labelBottom: Int = 0
        set(value) {
            if (value == field) return
            field = value
            invalidate()
        }

    init {
        background = HomeUi.surface(context.getColor(R.color.surface_subtle), HomeUi.dp(context, 15).toFloat())
        clipToOutline = true
    }

    internal fun clearArtwork() {
        room = null
        sprite = null
        item = null
        invalidate()
    }

    internal fun bind(scene: StoreRoomArt, decoration: Decoration, bitmap: Bitmap?, inRoom: Boolean) {
        room = scene
        item = decoration
        sprite = bitmap
        featured = inRoom
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val scene = room ?: return
        val decoration = item ?: return
        if (!featured) {
            val side = minOf(width, height) * .92f
            drawItem(canvas, scene, decoration, width * .5f, (height + side) * .5f, side)
            return
        }
        // The procedural room is a fallback for missing art, not a second scene to flash during decode.
        if (scene.loading) return
        // Crop the upper wall, keeping the floor and the full silhouette of both objects.
        val scale = maxOf(width / 1000f, height / 760f)
        canvas.save()
        canvas.translate((width - 1000 * scale) / 2f, height - 760 * scale)
        canvas.scale(scale, scale)
        val background = scene.backdrop
        if (background != null && scene.environment == HomeEnvironment.COZY) {
            bounds.set(0f, 0f, 1000f, 760f)
            canvas.drawBitmap(background, null, bounds, paint)
        } else {
            painter.drawBackground(canvas, scene.environment, if (scene.environment == HomeEnvironment.NIGHT) 22 else 12, scene.pet)
        }
        canvas.restore()
        val foot = height * .88f
        val available = (foot - labelBottom - HomeUi.dp(context, 9)).coerceAtLeast(0f)
        val size = minOf(width * .405f, height * .71f, available)
        val left = width * .29f
        val right = width * .705f
        paint.color = 0x362D1A12
        val extent = size * .29f
        canvas.drawOval(left - extent, foot - size * .09f, left + extent, foot + size * .028f, paint)
        paint.color = android.graphics.Color.WHITE
        scene.portrait?.let { bitmap ->
            drawSprite(canvas, bitmap, left, foot, if (scene.stage == PetStage.BABY) size * .81f else size)
        }
        val scaleByKind = when (decoration.kind) {
            DecorationKind.TOY -> .52f
            DecorationKind.BOWL -> .66f
            DecorationKind.PLANT, DecorationKind.LAMP -> .78f
            DecorationKind.DISPLAY -> .88f
            DecorationKind.BED -> 1f
        }
        drawItem(canvas, scene, decoration, right, foot, size * scaleByKind)
    }

    private fun drawItem(canvas: Canvas, scene: StoreRoomArt, decoration: Decoration, x: Float, y: Float, size: Float) {
        val image = sprite
        if (image != null) drawSprite(canvas, image, x, y, size)
        else {
            bounds.set(x - size / 2, y - size, x + size / 2, y)
            painter.drawObject(canvas, decoration, bounds, pet = scene.pet)
        }
    }

    private fun drawSprite(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        val factor = size / maxOf(bitmap.width, bitmap.height)
        val half = bitmap.width * factor * .5f
        bounds.set(x - half, y - bitmap.height * factor, x + half, y)
        canvas.drawBitmap(bitmap, null, bounds, paint)
    }
}
