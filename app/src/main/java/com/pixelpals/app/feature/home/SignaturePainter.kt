package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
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
        canvas.scale(scale * spot.direction, scale)
        canvas.translate(-96f, -192f)
        if (!front) {
            paint.alpha = 255
            canvas.save()
            transform(canvas, pet, visit)
            canvas.drawBitmap(bitmap, null, bounds, paint)
            canvas.restore()
            // Keep the pond ripple behind the face. The costume art supplies the near wave.
            if (pet == PetType.PATITO && visit?.sailor == true && visit.contact > 0f)
                ripple(canvas, 96f, 118f, visit.pulse * visit.accent, visit.progress * visit.accent)
        } else if (visit != null) {
            drawContact(canvas, bitmap, visit)
        }
        canvas.restore()
    }

    private fun transform(canvas: Canvas, pet: PetType, v: SignatureVisit?) {
        val beat: Float = if (v == null) 0f else v.pose.beat * v.accent
        val focus: Float = v?.pose?.attention ?: 0f
        when (pet) {
            PetType.CORGI -> {
                canvas.translate(32f * focus - 36f * beat, -90f * beat)
                canvas.scale(.84f, .62f, 96f, 189f)
                canvas.rotate(-46f * beat + 21f * focus, 96f, 135f)
            }
            PetType.YUKI -> canvas.scale(-1f, 1f, 96f, 96f)
            PetType.TARO -> canvas.rotate(-22f * focus, 74f, 164f)
            PetType.LUMI -> canvas.rotate(5f * beat - 3f * focus, 96f, 165f)
            PetType.DIABLILLO -> {
                canvas.translate(0f, -21f * beat)
                canvas.rotate(9f * focus - 18f * beat, 96f, 170f)
            }
            PetType.ANGEL -> canvas.rotate(-5f * focus + 8f * beat, 96f, 170f)
            else -> Unit
        }
    }

    private fun drawContact(c: Canvas, bitmap: Bitmap, v: SignatureVisit) {
        val t: Float = v.progress
        val strength: Float = v.pulse * v.accent
        when (v.pet) {
            PetType.PATITO -> {
                if (v.contact > .65f) {
                    c.save()
                    c.clipPath(rim)
                    paint.alpha = (255f * (v.contact - .65f) / .35f).toInt().coerceIn(0, 255)
                    c.drawBitmap(bitmap, null, bounds, paint)
                    c.restore()
                }
                if (!v.sailor) ripple(c, 96f, 118f, strength, t * v.accent)
                spray(c, 96f, 115f, v, 0xffc2fcff.toInt())
            }
            PetType.CORGI -> spray(c, 139f, 157f, v, 0xffffe0a1.toInt())
            PetType.YUKI -> spray(c, 43f, 155f, v, 0xffedfcff.toInt())
            PetType.DIABLILLO -> {
                glow(c, 72f, 32f, 0xffffa438.toInt(), v.pose.beat)
                spray(c, 74f, 35f, v, 0xffffdb62.toInt())
            }
            PetType.MOKI -> {
                ripple(c, 97f, 42f, strength, t * v.accent)
                leaves(c, t * v.accent, strength, 0xffa4ed75.toInt(), 84f)
            }
            PetType.MENTA -> leaves(c, t * v.accent, strength, 0xff63e0b0.toInt(), 128f)
            PetType.LUMI -> {
                glow(c, 97f, 70f, 0xffffd641.toInt(), strength)
                leaves(c, t * v.accent, strength, 0xffffde74.toInt(), 42f)
            }
            PetType.TARO -> water(c, v)
            PetType.ANGEL -> harp(c, t, strength)
            PetType.BLOOP -> wisp(c, t, strength, v.illusionist)
            PetType.TELA -> weave(c, v)
            PetType.GINGER -> Unit
        }
    }

    private fun tint(color: Int, amount: Float) {
        paint.color = color
        paint.alpha = (amount * 255f).toInt().coerceIn(0, 255)
    }

    private fun ripple(c: Canvas, x: Float, y: Float, strength: Float, t: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        repeat(2) { i ->
            val wave: Float = (t * 2f + i * .5f) % 1f
            val radius: Float = 28f + 58f * wave
            tint(0xffe6ffff.toInt(), strength * (1f - wave))
            c.drawOval(x - radius, y - radius * .18f, x + radius, y + radius * .18f, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun spray(c: Canvas, x: Float, y: Float, v: SignatureVisit, color: Int) {
        val flight: Float = ((v.progress - .35f) / .54f).coerceIn(0f, 1f)
        val height: Float = 4f * flight * (1f - flight) * (v.rhythm?.amplitude ?: 1f) * v.accent
        tint(color, height)
        repeat(if (v.baby) 6 else 10) { i ->
            val side: Int = if (i % 2 == 0) 1 else -1
            val px: Float = x + side * (28f + 9f * i) * flight
            val py: Float = y - height * (30f + 15f * (i % 4))
            c.drawCircle(px, py, 2.5f + i % 3, paint)
        }
    }

    private fun leaves(c: Canvas, t: Float, strength: Float, color: Int, y: Float) {
        paint.strokeWidth = 1.4f
        repeat(6) { i ->
            val angle: Float = t * 5f + i * (PI.toFloat() / 3f)
            val x: Float = 101f + 78f * cos(angle) + 52f * t
            val top: Float = y + 32f * sin(angle) - 48f * strength
            tint(color, strength * .95f)
            c.save()
            c.rotate(angle * 78f, x, top)
            c.drawOval(x - 9f, top - 4f, x + 9f, top + 4f, paint)
            tint(0xfffffcdc.toInt(), strength)
            c.drawLine(x - 6f, top, x + 7f, top, paint)
            c.restore()
        }
    }

    private fun water(c: Canvas, v: SignatureVisit) {
        val pouring: Float = v.pose.attention
        tint(0xff8ceaff.toInt(), pouring)
        repeat(7) { i ->
            val fall: Float = (v.progress * 3f + i / 7f) % 1f
            c.drawCircle(2f - fall * (14f + i * 2f), 107f + 74f * fall * fall, 3.3f, paint)
        }
        val growth: Float = v.pose.approach
        tint(0xff78d359.toInt(), growth)
        c.drawOval(-40f, 181f - growth * 17f, -20f, 182f, paint)
        c.drawOval(-20f, 181f - growth * 21f, -3f, 182f, paint)
        tint(0xffffd66b.toInt(), v.pose.beat)
        if (v.memory.favorite) {
            tint(0xffffacd1.toInt(), v.pose.beat)
            repeat(5) { index ->
                val angle = index * 2f * PI.toFloat() / 5f
                c.drawCircle(-21f + cos(angle) * 12f, 159f + sin(angle) * 12f, 8f, paint)
            }
            tint(0xffffd66b.toInt(), v.pose.beat)
        }
        c.drawCircle(-21f, 159f, 9f, paint)
    }

    private fun harp(c: Canvas, t: Float, strength: Float) {
        paint.strokeWidth = 2.6f
        repeat(7) { i ->
            val x: Float = 82f + i * 8f
            val wave: Float = sin(17f * t - i)
            tint(0xfffff2bc.toInt(), strength * (.62f + .38f * wave))
            c.drawLine(x, 58f, x + wave * 4f, 78f, paint)
            c.drawLine(x + wave * 4f, 78f, x, 132f - i * 9f, paint)
            c.drawCircle(x, 46f - strength * (18f + i * 7f), 4f, paint)
        }
    }

    private fun glow(c: Canvas, x: Float, y: Float, color: Int, strength: Float) {
        for (i in 6 downTo 1) {
            tint(color, strength * .115f)
            c.drawCircle(x, y, 13f * i, paint)
        }
    }

    private fun wisp(c: Canvas, t: Float, strength: Float, illusionist: Boolean) {
        val x: Float = 96f + (if (illusionist) -43f else 58f) * strength
        val y: Float = 115f - 143f * strength
        glow(c, 96f, 115f, 0xffb1fbff.toInt(), strength)
        tint(0xffdcffff.toInt(), strength)
        c.drawCircle(x, y, 13f, paint)
        c.drawCircle(x - 19f, y + 19f + sin(15f * t) * 8f, 5f, paint)
        if (!illusionist) return
        tint(0xffffd66b.toInt(), strength)
        repeat(3) { i ->
            val a: Float = 7f * t + i * 2f * PI.toFloat() / 3f
            val sx: Float = x + 26f * cos(a)
            val sy: Float = y + 22f * sin(a)
            val r: Float = 6f * strength
            c.drawOval(sx - r, sy - r * .27f, sx + r, sy + r * .27f, paint)
            c.drawOval(sx - r * .27f, sy - r, sx + r * .27f, sy + r, paint)
        }
    }

    private fun weave(c: Canvas, v: SignatureVisit) {
        val t: Float = v.progress
        paint.strokeWidth = 3.2f
        tint(0xffffeffb.toInt(), v.pulse)
        val shuttle: Float = 95f + 40f * sin(t * PI.toFloat() * 6f)
        c.drawLine(shuttle, 94f, 96f + (v.threadX - v.spot.x) * v.spot.direction * 192f / v.spot.width,
            70f, paint)
        c.drawCircle(shuttle, 94f, 6f, paint)
        repeat(if (v.memory.favorite) 10 else 8) { i ->
            tint(if (v.memory.favorite && i % 3 == 0) 0xff89ffff.toInt() else if (i % 2 == 0) 0xfff9d37d.toInt() else 0xfff8d2ff.toInt(),
                ((t * 12f - i).coerceIn(0f, 1f)) * (1f - t * t))
            c.drawLine(58f, 96f - 4f * i, 133f, 96f - 4f * i, paint)
        }
    }
}
