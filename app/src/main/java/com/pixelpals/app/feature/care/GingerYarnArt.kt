package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.GingerYarnPlay
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared Ginger/yarn art for every surface that plays the reactive yarn game. */
internal class GingerYarnArt(val locomotion: HomeLocomotion, val ball: Bitmap, val stage: PetStage) {
    fun drawPet(
        canvas: Canvas,
        motion: CompanionMotion,
        centerX: Float,
        baselineY: Float,
        height: Float,
        play: GingerYarnPlay,
        paint: Paint,
        colorFilter: ColorFilter? = null,
    ): Unit {
        val target: RectF = RectF(centerX - height / 2f, baselineY - height, centerX + height / 2f, baselineY)
        paint.color = Color.WHITE
        paint.colorFilter = colorFilter
        canvas.save()
        if (play.facingLeft) canvas.scale(-1f, 1f, centerX, baselineY)
        locomotion.draw(canvas, paint, target, motion, false, play.clip, play.clipSeconds)
        canvas.restore()
        paint.colorFilter = null
    }

    fun drawBall(canvas: Canvas, centerX: Float, bottomY: Float, size: Float, rotation: Float, paint: Paint): Unit {
        val box: RectF = RectF(centerX - size / 2f, bottomY - size, centerX + size / 2f, bottomY)
        val scale: Float = minOf(box.width() / ball.width, box.height() / ball.height)
        val width: Float = ball.width * scale
        val height: Float = ball.height * scale
        val left: Float = box.centerX() - width / 2f
        val top: Float = box.bottom - height
        val destination: RectF = RectF(left, top, left + width, top + height)
        canvas.save()
        canvas.rotate(rotation, destination.centerX(), destination.centerY())
        canvas.drawBitmap(ball, null, destination, paint)
        canvas.restore()
    }

    companion object {
        suspend fun load(context: Context, stage: PetStage): GingerYarnArt? = withContext(Dispatchers.IO) {
            val locomotion: HomeLocomotion = HomeLocomotion.load(context, PetType.GINGER, stage)
            val ball: Bitmap? = try {
                context.assets.open("home3d/starters/ginger_toy.webp").use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
            if (ball == null) null else GingerYarnArt(locomotion, ball, stage)
        }
    }
}