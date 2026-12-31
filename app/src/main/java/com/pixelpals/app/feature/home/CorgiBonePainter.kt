package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.pixelpals.app.core.stage.PetStage

/** The same chew toy on the floor and between the jaws. Its shadow stays on the floor. */
internal class CorgiBonePainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val adultLip = Path().apply {
        moveTo(-20f,-32f); lineTo(-16f,-12f); quadTo(-10f,-12f,-3f,-5f)
        quadTo(3f,1f,9f,-3f); lineTo(13f,0f); quadTo(25f,1f,25f,-15f); lineTo(26f,-34f); close()
    }
    private val puppyLip = Path().apply {
        moveTo(-17f,-32f); lineTo(-13f,-13f); quadTo(-7f,-6f,-2f,-5f)
        quadTo(9f,-5f,16f,-12f); lineTo(16f,-32f); close()
    }
    private val grip = Path().apply {
        moveTo(-23f, -32f)
        quadTo(-21f, -9f, 0f, -11f)
        quadTo(21f, -9f, 23f, -32f)
        close()
    }

    fun draw(canvas: Canvas, toy: Bitmap, spot: SignatureSpot, stage: PetStage, play: CorgiBonePlay?) {
        val held = play?.held == true
        val width = play?.toyWidth ?: CorgiBonePlay.width(spot, stage)
        val x = if (held) play.mouthX else spot.x
        val y = if (held) play.mouthY else CorgiBonePlay.slotY(spot)
        canvas.save()
        canvas.translate(x, y)
        if (!held) {
            paint.color = 0x22371911
            canvas.drawOval(-width * .53f, width * .08f, width * .53f, width * .29f, paint)
            canvas.drawOval(-width * .43f, width * .12f, width * .43f, width * .26f, paint)
        }
        val low = play?.firefighter == true && play.frame == CorgiBonePlay.NOSE
        if (low) {
            val scale = width / (if (stage == PetStage.BABY) 88f else 122f)
            val dir = if (play.facingLeft) -1f else 1f
            canvas.scale(dir*scale,scale)
            canvas.clipOutPath(if(stage == PetStage.BABY) puppyLip else adultLip)
            canvas.scale(dir/scale,1f/scale)
        }
        canvas.rotate(play?.tilt ?: (-12f * spot.direction))
        canvas.scale(width / WIDTH, width / WIDTH * (1f - .16f * (play?.bite ?: 0f)))
        if (held && !low) canvas.clipOutPath(grip)
        paint.color = android.graphics.Color.WHITE
        canvas.drawBitmap(toy, -WIDTH / 2f, -HEIGHT / 2f, paint)
        canvas.restore()
    }

    companion object {
        private const val WIDTH = 256
        private const val HEIGHT = 112

        /** Rasterize once during room loading. The turquoise rubber distinguishes it from treasure. */
        fun create(): Bitmap {
            val art = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(art)
            val bone = Path().apply {
                moveTo(66f, 33f)
                lineTo(190f, 33f)
                cubicTo(202f, -13f, 274f, 9f, 235f, 53f)
                cubicTo(274f, 91f, 209f, 131f, 190f, 81f)
                lineTo(66f, 81f)
                cubicTo(47f, 131f, -18f, 91f, 21f, 53f)
                cubicTo(-18f, 9f, 54f, -13f, 66f, 33f)
                close()
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 8f, 0f, 106f, intArrayOf(0xffffefb8.toInt(),
                0xfffffcdb.toInt(), 0xffffd68b.toInt(), 0xffc4753a.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawPath(bone, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = 0xff793e20.toInt()
            paint.strokeWidth = 5f
            canvas.drawPath(bone, paint)
            paint.style = Paint.Style.FILL
            for (x in listOf(34f, 222f)) {
                paint.color = 0xe6ffffff.toInt()
                canvas.drawOval(x - 11f, 17f, x + 5f, 25f, paint)
                canvas.drawOval(x - 14f, 58f, x - 5f, 64f, paint)
                paint.color = 0x80e38743.toInt()
                canvas.drawCircle(x, 78f, 4f, paint)
                canvas.drawCircle(x + 11f, 72f, 3f, paint)
            }
            val sleeve = RectF(85f, 30f, 171f, 84f)
            paint.shader = LinearGradient(0f, 30f, 0f, 84f, intArrayOf(0xff9af5d9.toInt(),
                0xff33c9bc.toInt(), 0xff159da4.toInt(), 0xff135773.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sleeve, 9f, 9f, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = 0xff165465.toInt()
            canvas.drawRoundRect(sleeve, 9f, 9f, paint)
            paint.strokeCap = Paint.Cap.ROUND
            for (x in listOf(94f, 104f, 152f, 162f)) {
                paint.color = 0x80004e64.toInt()
                canvas.drawLine(x, 37f, x, 77f, paint)
                paint.color = 0x9de2ffeb.toInt()
                canvas.drawLine(x + 3f, 36f, x + 3f, 65f, paint)
            }
            paint.color = 0x99ffffff.toInt()
            canvas.drawLine(112f, 39f, 144f, 39f, paint)
            return art
        }
    }
}
