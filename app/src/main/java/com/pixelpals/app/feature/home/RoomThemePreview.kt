package com.pixelpals.app.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CompanionPalette
import com.pixelpals.app.database.HomeDecorationEntity

/** Small static portraits and inventory sprites. A preview never starts a second running home. */
internal class RoomThemePreview(context: Context) : View(context) {
    private val painter = HomeScenePainter()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    private val shade = ContactShadow()
    private val bone by lazy { CorgiBonePainter() }
    private val fixed by lazy { SignaturePainter() }
    private val boxPainter by lazy { ImpBoxPainter() }
    private val sled by lazy { YukiSledPainter() }
    private val stone by lazy { MentaStonePainter() }
    private var fixtures: Home3dArtwork? = null
    private var spot = SignatureSpot.find(emptyList())
    private var actorX = HomeGrid.centerX(2)
    private var backOccupied = false
    private var tint: android.graphics.ColorFilter? = null
    private var light: ValueAnimator? = null
    private var seconds = 0f
    private var room: StoreRoomArt? = null
    private var wall: RoomWall? = null
    private var furniture = emptyList<Pair<HomeDecorationEntity, Bitmap?>>()
    internal var hour = 9
        private set
    internal val comparing get() = wall == null

    init {
        background = HomeUi.surface(context.getColor(R.color.surface_subtle), HomeUi.dp(context, 14).toFloat())
        clipToOutline = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, resolveSize((width * .76f).toInt(), heightMeasureSpec))
    }

    fun bind(scene: StoreRoomArt, theme: RoomWall?, at: Int, items: List<Pair<HomeDecorationEntity, Bitmap?>>,
             permanent: Home3dArtwork?) {
        fixtures = permanent
        if (furniture !== items || room?.pet != scene.pet) {
            val layout = items.map { it.first }
            spot = SignatureSpot.find(layout, scene.pet)
            // Fit the portrait to the user's layout. Never move an item to stage a preview.
            val column = intArrayOf(2, 1, 3).firstOrNull { col ->
                (scene.pet != PetType.GINGER || col != 1) &&
                    layout.none { it.column == col && it.row > 0 } &&
                    (col == 2 || kotlin.math.abs(spot.x - HomeGrid.centerX(col)) > 200f)
            } ?: 2
            actorX = HomeGrid.centerX(column)
            backOccupied = layout.any { it.column == column && it.row == 0 }
        }
        val palette = CompanionPalette.forPet(scene.pet, scene.stage)
        tint = if (at == 22) palette.moonlight else palette.daylight
        val changed = at != hour || theme !== wall
        room = scene
        furniture = items
        wall = theme
        hour = at
        if (changed) {
            stop()
            seconds = 0f
            if (at == 18 && theme != null && isShown && UiMotion.enabled(context)) {
                light = ValueAnimator.ofFloat(0f, 6.283185f).apply {
                    duration = 3400L
                    addUpdateListener { seconds = it.animatedValue as Float; invalidate() }
                    start()
                }
            }
        }
        invalidate()
    }

    fun stop() {
        light?.cancel()
        light = null
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun sprite(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        val scale = size / maxOf(bitmap.width, bitmap.height)
        val half = bitmap.width * scale / 2f
        box.set(x - half, y - bitmap.height * scale, x + half, y)
        canvas.drawBitmap(bitmap, null, box, ink)
    }

    override fun onDraw(canvas: Canvas) {
        val scene = room ?: return
        val theme = wall
        val free = scene.backdrop
        val checkpoint = canvas.save()
        canvas.scale(width / 1000f, height / 760f)
        if (theme != null) {
            val before = canvas.save()
            theme.draw(canvas, hour, seconds)
            canvas.restoreToCount(before)
        } else if (scene.environment == HomeEnvironment.COZY && free != null) {
            box.set(0f, 0f, 1000f, 760f)
            canvas.drawBitmap(free, null, box, ink)
        } else painter.drawBackground(canvas, scene.environment, hour, scene.pet)
        fixtures?.drawRoomForeground(canvas, ink, hour == 22 && (theme != null || scene.environment == HomeEnvironment.COZY), 0f)
        fixtures?.signature?.let { image ->
            when (scene.pet) {
                PetType.CORGI -> bone.draw(canvas, image, spot, scene.stage, null)
                PetType.GINGER -> sprite(canvas, image, 887.5f, 754f, minOf(175f, 92f * image.width / image.height))
                PetType.MENTA -> stone.draw(canvas, image, spot, null, false, hour == 22, tint)
                PetType.YUKI -> sled.draw(canvas, image, spot, null, false, tint)
                PetType.DIABLILLO -> boxPainter.draw(canvas, image, spot, null, false)
                else -> fixed.draw(canvas, image, spot, scene.pet, null, false)
            }
        }
        for (i in furniture.indices) {
            val (item, image) = furniture[i]
            val x = HomeGrid.centerX(item.column)
            val y = HomeGrid.centerY(item.row)
            if (image != null) sprite(canvas, image, x, y + 62f, 124f)
            else DecorationCatalog.find(item.decorationId)?.let {
                box.set(x - 62f, y - 62f, x + 62f, y + 62f)
                painter.drawObject(canvas, it, box, pet = scene.pet)
            }
        }
        scene.portrait?.let {
            val hover = scene.pet == PetType.BLOOP || scene.pet == PetType.ANGEL
            val floor = if (hover && !backOccupied) 620f else if (hover) 660f else 684f
            val heightLimit = if (backOccupied) floor - (HomeGrid.centerY(0) + 74f) else 253f
            val age = if (scene.stage == PetStage.BABY) .77f else 1f
            val size = minOf(208f / it.width, heightLimit / it.height) * maxOf(it.width, it.height) * age
            shade.draw(canvas, actorX, 678f, size * .42f, size * .07f, if (hover) .38f else .78f)
            sprite(canvas, it, actorX, floor, size)
        }
        canvas.restoreToCount(checkpoint)
    }
}
