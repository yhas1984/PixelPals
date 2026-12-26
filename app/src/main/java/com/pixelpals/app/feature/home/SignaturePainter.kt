package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Local coordinates match the 192 px room art. Mirror the whole mechanism on the right. */
internal class SignaturePainter {
    private val bounds: RectF = RectF(0f, 0f, 192f, 192f)
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rim: Path = Path().apply {
        moveTo(16f, 112f)
        quadTo(94f, 157f, 176f, 112f)
        lineTo(176f, 192f)
        lineTo(16f, 192f)
        close()
    }

    fun draw(canvas: Canvas, bitmap: Bitmap, spot: SignatureSpot, pet: PetType, visit: SignatureVisit?, front: Boolean) {
        if (front && (visit == null || visit.contact == 0f)) return
        val scale: Float = spot.width / bounds.width()
        canvas.save()
        canvas.translate(visit?.objectX ?: spot.x, spot.floor)
        val width = if (pet == PetType.PATITO) PatitoPondPlay.widthFor(spot) else spot.width
        canvas.scale(width / bounds.width() * spot.direction, scale)
        canvas.translate(-96f, -192f)
        if (!front) {
            paint.alpha = 255
            canvas.save()
            transform(canvas, pet, visit)
            canvas.drawBitmap(bitmap, null, bounds, paint)
            canvas.restore()
        } else if (visit != null) {
            drawContact(canvas, bitmap, visit)
        }
        canvas.restore()
    }

    private fun transform(canvas: Canvas, pet: PetType, v: SignatureVisit?) {
        val focus: Float = v?.pose?.attention ?: 0f
        when (pet) {
            PetType.TARO -> canvas.rotate(POUR_ANGLE * focus, PIVOT_X, PIVOT_Y)
            else -> Unit
        }
    }

    private fun drawContact(c: Canvas, bitmap: Bitmap, v: SignatureVisit) {
        when (v.pet) {
            PetType.PATITO -> {
                if (v.contact > .65f) {
                    c.save()
                    c.clipPath(rim)
                    paint.alpha = (255f * (v.contact - .65f) / .35f).toInt().coerceIn(0, 255)
                    c.drawBitmap(bitmap, null, bounds, paint)
                    c.restore()
                }
            }
            PetType.CORGI, PetType.LUMI, PetType.MOKI -> Unit
            PetType.YUKI -> Unit
            PetType.DIABLILLO -> Unit
            PetType.MENTA -> Unit
            PetType.TARO -> water(c, v)
            PetType.ANGEL -> Unit
            PetType.BLOOP -> Unit
            PetType.TELA -> Unit
            PetType.GINGER -> Unit
        }
    }

    private fun tint(color: Int, amount: Float) {
        paint.color = color
        paint.alpha = (amount * 255f).toInt().coerceIn(0, 255)
    }

    private fun water(c: Canvas, v: SignatureVisit) {
        val pouring: Float = v.pose.attention
        val t = v.progress
        val soil = v.pose.approach
        if (soil <= 0f) return
        // The rose on the 192-unit can is centred on (28, 85). Start on its lower lip.
        val angle = POUR_ANGLE * pouring * PI.toFloat() / 180f
        val dx = 22f - PIVOT_X
        val dy = 93f - PIVOT_Y
        val x = PIVOT_X + dx * cos(angle) - dy * sin(angle)
        val y = PIVOT_Y + dx * sin(angle) + dy * cos(angle)
        val root = -23f
        tint(0xff663e32.toInt(), .84f * soil)
        c.drawOval(root - 21f, 177f, root + 21f, 188f, paint)
        tint(0xffb87442.toInt(), soil)
        c.drawOval(root - 17f, 175f, root + 17f, 183f, paint)
        val flow = GroundGait.progress(pouring - .2f, .5f)
        if (flow > 0f) repeat(8) { i ->
            val fall = (t * 6f + i / 8f) % 1f
            val dropX = x + (root - x + (i % 3 - 1) * 9f) * fall
            val dropY = y + (178f - y) * fall * fall
            tint(0xff298ba9.toInt(), flow)
            c.drawOval(dropX - 3.6f, dropY - 5f, dropX + 3.6f, dropY + 5f, paint)
            tint(0xffbdfaff.toInt(), flow)
            c.drawCircle(dropX, dropY - 1f, 2.7f, paint)
        }
        val growth = GroundGait.progress(t - .32f, .32f)
        if (growth <= 0f) return
        val fade = 1f - GroundGait.progress(t - .81f, .17f)
        c.save()
        c.translate(root, 180f)
        c.scale(growth, growth)
        tint(0xff35764c.toInt(), fade)
        c.drawRoundRect(-2.6f, -32f, 2.6f, 0f, 2f, 2f, paint)
        for (side in -1..1 step 2) {
            c.save()
            c.rotate(side * 48f, 0f, -4f)
            tint(0xff387447.toInt(), fade)
            c.drawOval(-7f, -24f, 7f, -2f, paint)
            tint(0xffa6e05c.toInt(), fade)
            c.drawOval(-5f, -22f, 5f, -4f, paint)
            c.restore()
        }
        val bloom = GroundGait.progress(t - .52f, .18f)
        c.translate(0f, -32f)
        c.scale(bloom, bloom)
        tint(if (v.memory.favorite) 0xffff99bc.toInt() else 0xfffff8dd.toInt(), fade)
        repeat(5) { index ->
            val a = index * 2f * PI.toFloat() / 5f
            c.drawCircle(cos(a) * 10f, sin(a) * 10f, 7f, paint)
        }
        tint(0xfff29b22.toInt(), fade)
        c.drawCircle(0f, 0f, 7.5f, paint)
        tint(0xffffdf54.toInt(), fade)
        c.drawCircle(0f, -1f, 5.5f, paint)
        c.restore()
    }

    private companion object {
        const val POUR_ANGLE = -22f
        const val PIVOT_X = 74f
        const val PIVOT_Y = 164f
    }
}
