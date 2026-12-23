package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait.progress
import com.pixelpals.app.core.motion.PauseRitual
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Draw in cell coordinates. The host already mirrors the pet and rotates Tela's web. */
internal object PauseRitualPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private fun color(rgb: Int, opacity: Float) {
        ink.color = rgb
        ink.alpha = (255f * opacity).toInt().coerceIn(0, 255)
    }

    fun draw(canvas: Canvas, ritual: PauseRitual, t: Float, alpha: Float) {
        when (ritual.pet) {
            PetType.YUKI -> snowFriend(canvas, ritual, t, alpha)
            PetType.MENTA -> blossom(canvas, ritual, t, alpha)
            PetType.TELA -> silkStar(canvas, ritual, t, alpha)
            else -> Unit
        }
    }

    private fun snowFriend(c: Canvas, ritual: PauseRitual, t: Float, alpha: Float) {
        val x = .357f
        val r = .112f * progress(t, .29f)
        val head = ritual.headY(t)
        val ready = alpha * progress(t - (if (ritual.baby) .52f else .43f), .10f)
        color(0xff754533.toInt(), ready)
        ink.strokeWidth = .018f
        val arm = .72f + .57f * ritual.wave(t)
        c.drawLine(x + .074f, .26f, x + .074f + .11f * cos(arm), .26f - .11f * sin(arm), ink)
        c.drawLine(x - .074f, .26f, x - .15f, .22f, ink)
        fun ball(y: Float, radius: Float, opacity: Float) {
            color(0xff478cac.toInt(), opacity)
            c.drawCircle(x, y, radius, ink)
            color(0xffc1eaff.toInt(), opacity)
            c.drawCircle(x, y, radius * .9f, ink)
            color(0xfffffeff.toInt(), opacity)
            c.drawCircle(x - .007f, y - radius * .11f, radius * .79f, ink)
        }
        ball(.398f - r, r, alpha)
        ball(head, .091f * progress(t - .08f, .17f), alpha)
        color(0xffda324b.toInt(), ready)
        ink.strokeWidth = .032f
        c.drawLine(x - .072f, .197f, x + .072f, .197f, ink)
        c.drawLine(x + .034f, .197f, x + .067f, .265f, ink)
        color(0xff253654.toInt(), ready)
        c.drawCircle(x - .04f, head - .012f, .014f, ink)
        c.drawCircle(x + .026f, head - .012f, .014f, ink)
        c.drawCircle(x, .285f, .013f, ink)
        color(0xffff8426.toInt(), ready)
        ink.strokeWidth = .021f
        c.drawLine(x, head + .016f, x - .03f, head + .022f, ink)
    }

    private fun blossom(c: Canvas, ritual: PauseRitual, t: Float, alpha: Float) {
        // Keep the root planted while the head tilts.
        c.rotate(-ritual.lean(t), 0f, .40f)
        c.translate(.372f, .388f)
        val sprout = progress(t, .18f)
        color(0xff267357.toInt(), alpha)
        c.drawOval(-.074f * sprout, -.022f * sprout, .074f * sprout, .012f * sprout, ink)
        c.rotate(-2f * ritual.wave(t))
        val h = .54f * progress(t, .48f)
        ink.strokeWidth = .021f
        color(0xff217251.toInt(), alpha)
        c.drawLine(0f, 0f, 0f, -h, ink)
        repeat(2) { i ->
            val size = progress(t - .19f - i * .10f, .16f)
            if (size > 0f) {
                c.save()
                c.translate(0f, -.125f - i * .145f)
                c.scale(if (i == 0) size else -size, size)
                c.rotate(-32f)
                color(0xff217251.toInt(), alpha)
                c.drawOval(-.01f, -.043f, .137f, .043f, ink)
                color(0xff84e792.toInt(), alpha)
                c.drawOval(.002f, -.032f, .125f, .032f, ink)
                color(0xff217251.toInt(), alpha)
                ink.strokeWidth = .011f
                c.drawLine(0f, 0f, .083f, 0f, ink)
                c.restore()
            }
        }
        c.translate(0f, -h)
        val open = ritual.bloom(t)
        c.rotate(22f * open)
        if (open > 0f) repeat(ritual.petals) {
            color(0xffad3973.toInt(), alpha)
            c.drawOval(-.047f * open, -.135f * open, .047f * open, -.015f * open, ink)
            color(0xffffa7cd.toInt(), alpha)
            c.drawOval(-.035f * open, -.122f * open, .035f * open, -.024f * open, ink)
            color(0xffffdfe9.toInt(), alpha)
            c.drawOval(-.014f * open, -.112f * open, .013f * open, -.081f * open, ink)
            c.rotate(360f / ritual.petals)
        }
        val bud = progress(t - .28f, .16f)
        color(0xffb8602a.toInt(), alpha)
        c.drawCircle(0f, 0f, .048f * bud, ink)
        color(0xffffdd64.toInt(), alpha)
        c.drawCircle(0f, 0f, .035f * bud, ink)
    }

    // Follow the five diagonals continuously. A moving bead marks the end of the silk.
    private val starX = FloatArray(6) { .19f * sin(4f * PI.toFloat() * (it - 1) / 5f) }
    private val starY = FloatArray(6) { -.19f * cos(4f * PI.toFloat() * (it - 1) / 5f) }

    private fun silkStar(c: Canvas, ritual: PauseRitual, t: Float, alpha: Float) {
        val count = ritual.stitches(t)
        val reach = progress(t, .09f)
        val wave = if (count < 5f) 0f else sin(PI.toFloat() * progress(t - .63f, .32f) *
            (if (ritual.baby) 4f else 2f))
        c.translate(.30f, .28f)
        c.rotate(wave * if (ritual.baby) 12f else 8f)
        fun strand(x: Float, y: Float, endX: Float, endY: Float) {
            ink.strokeWidth = .043f
            color(0xff734098.toInt(), alpha)
            c.drawLine(x, y, endX, endY, ink)
            ink.strokeWidth = .022f
            color(0xffffeaff.toInt(), alpha)
            c.drawLine(x, y, endX, endY, ink)
        }
        // Attach the silk to the nearest point, keeping the centre of the star clear.
        strand(0f, 0f, (.29f + starX[0]) * reach, (-.33f + starY[0]) * reach)
        if (count <= 0f) return
        c.translate(.29f, -.33f)
        for (i in 0..4) {
            val part = (count - i).coerceIn(0f, 1f)
            if (part <= 0f) break
            val x = starX[i] + (starX[i + 1] - starX[i]) * part
            val y = starY[i] + (starY[i + 1] - starY[i]) * part
            strand(starX[i], starY[i], x, y)
            color(0xff8549af.toInt(), alpha)
            c.drawCircle(x, y, .049f, ink)
            color(0xffffe48d.toInt(), alpha)
            c.drawCircle(x, y, .034f, ink)
            color(0xffffffff.toInt(), alpha)
            c.drawCircle(x - .009f, y - .01f, .016f, ink)
        }
    }
}
