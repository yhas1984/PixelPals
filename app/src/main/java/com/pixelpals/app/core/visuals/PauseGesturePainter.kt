package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.InstinctChapter.*
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PauseScene
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sin

/** Local coordinates relative to the atlas cell, after mirroring. No extra overlay window. */
internal object PauseGesturePainter {
    private val ink: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val leaf: Path = Path().apply {
        moveTo(-.09f, .035f)
        cubicTo(-.09f, -.06f, .015f, -.06f, .09f, -.045f)
        cubicTo(.07f, .045f, .01f, .072f, -.09f, .035f)
        close()
    }

    private val heart: Path = Path().apply {
        moveTo(0f, .083f)
        cubicTo(-.185f, -.035f, -.055f, -.13f, 0f, -.055f)
        cubicTo(.055f, -.13f, .185f, -.035f, 0f, .083f)
        close()
    }

    fun draw(canvas: Canvas, action: PauseGesture, size: Float, webAngle: Float = 0f): Unit {
        val t: Float = action.progress
        val alpha: Float = GroundGait.progress(t, .14f) * GroundGait.progress(1f - t, .19f)
        canvas.save()
        canvas.scale(size, size)
        val accent: PauseAccent? = action.accent?.takeIf { action.responding }
        val scene: PauseScene? = action.scene
        if (action.ritual != null) {
            PauseRitualPainter.draw(canvas, action.ritual, t, alpha)
        } else if (scene != null && !action.responding) {
            when (scene.pet) {
                PetType.YUKI -> juggle(canvas, scene, t, alpha)
                PetType.MENTA -> follow(canvas, scene, t, alpha)
                PetType.TELA -> weave(canvas, scene, t, alpha)
                else -> Unit
            }
        } else when (accent?.kind) {
            PauseAccent.Kind.SETTLE, PauseAccent.Kind.PLAY -> Unit
            PauseAccent.Kind.NESTLE -> {
                // Silk belongs to the web, but the floating heart stays upright.
                canvas.rotate(-webAngle)
                if (accent.special == null) affection(canvas, action, t, alpha, accent.strength)
            }
            else -> {
                // A curious pet studies its object before it falls, or follows a single strand.
                val phase: Float = if (accent == null) t else .31f + .11f * sin(t * PI.toFloat() * 2f)
                when (action.pet) {
                    PetType.YUKI -> snow(canvas, action, phase, alpha)
                    PetType.MENTA -> mint(canvas, action, phase, alpha)
                    PetType.TELA -> silk(canvas, action, phase, alpha)
                    else -> Unit
                }
            }
        }
        canvas.restore()
    }

    private fun affection(canvas: Canvas, action: PauseGesture, t: Float, alpha: Float, strength: Float) {
        val beats: Float = if (action.baby) 2f else 1f
        val pulse: Float = sin(t * PI.toFloat() * beats)
        val scale: Float = .8f + .25f * strength * pulse * pulse
        if (action.pet == PetType.TELA) {
            canvas.translate(.43f, -.20f - .23f * t)
            if (action.baby) canvas.scale(1.38f, 1.38f)
        } else canvas.translate(.36f, -.10f - .26f * t)
        canvas.scale(scale, scale)
        ink.style = Paint.Style.FILL
        color(0xfffff0ed.toInt(), alpha)
        canvas.drawPath(heart, ink)
        canvas.scale(.79f, .79f)
        color(0xffe44572.toInt(), alpha)
        canvas.drawPath(heart, ink)
    }

    private fun color(rgb: Int, alpha: Float): Unit {
        ink.color = rgb
        ink.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
    }

    private fun snow(canvas: Canvas, action: PauseGesture, t: Float, alpha: Float): Unit {
        val fall: Float = GroundGait.progress(t, if (action.baby) .60f else .43f)
        val toss: Float = if (action.gentle) 0f else GroundGait.progress(t - .63f, .30f)
        val y: Float = -.43f + fall * (if (action.gentle) .46f else .31f) - toss * .30f
        val x: Float = if (action.responding && action.baby) .42f else .36f
        canvas.translate(x + .053f * sin(t * 10f), y)
        canvas.rotate(90f * fall + 100f * toss)
        val radius: Float = if (action.gentle) .052f else .075f
        flake(canvas, radius, alpha)
    }

    private fun flake(canvas: Canvas, radius: Float, alpha: Float) {
        ink.style = Paint.Style.FILL
        color(0xff3bbcea.toInt(), .26f * alpha)
        canvas.drawCircle(0f, 0f, radius * 1.2f, ink)
        color(0xffe6fcff.toInt(), alpha)
        ink.strokeWidth = .012f
        repeat(6) {
            canvas.drawLine(0f, 0f, radius, 0f, ink)
            canvas.drawLine(radius * .52f, 0f, radius * .76f, radius * .26f, ink)
            canvas.rotate(60f)
        }
    }

    private fun mint(canvas: Canvas, action: PauseGesture, t: Float, alpha: Float): Unit {
        val wave: Float = sin(t * PI.toFloat() * if (action.baby && !action.gentle) 4f else 2f)
        val reach: Float = if (action.gentle) .028f else if (action.baby) .082f else .052f
        // Menta often stops against the edge of the display. Allow for the tilt of the coil.
        canvas.translate((if (action.baby) .37f else .34f) + reach * wave, -.41f + .54f * t)
        if (!action.baby) canvas.scale(.84f, .84f)
        canvas.rotate(36f * wave + 80f * t)
        drawLeaf(canvas, alpha)
    }

    private fun drawLeaf(canvas: Canvas, alpha: Float) {
        ink.style = Paint.Style.FILL
        color(0xff22795d.toInt(), alpha)
        canvas.drawPath(leaf, ink)
        canvas.scale(.84f, .80f)
        color(0xff8dee9b.toInt(), alpha)
        canvas.drawPath(leaf, ink)
        ink.strokeWidth = .012f
        color(0xff327b52.toInt(), alpha)
        canvas.drawLine(-.115f, .05f, .058f, -.028f, ink)
        canvas.drawLine(-.03f, .012f, -.019f, -.022f, ink)
    }

    private fun silk(canvas: Canvas, action: PauseGesture, t: Float, alpha: Float): Unit {
        // Lay each strand from the foreleg, then let a bead of dew run down it.
        val count: Int = if (action.gentle) 1 else if (action.baby) 2 else 3
        val anchor: Float = if (action.baby) .32f else .30f
        val pull: Float = if (action.baby) .045f * sin(t * 15f) else 0f
        ink.style = Paint.Style.FILL
        ink.strokeWidth = .016f
        repeat(count) { i ->
            val length: Float = GroundGait.progress(t - i * .14f, .30f)
            if (length <= 0f) return@repeat
            val x: Float = anchor + (.23f - .105f * i + pull) * length
            val y: Float = .30f - (.40f + .11f * i) * length
            color(0xffecd4ff.toInt(), alpha * .92f)
            canvas.drawLine(anchor, .30f, x, y, ink)
            if (i > 0) canvas.drawLine(x, y, anchor + .23f - .105f * (i - 1) + pull, .30f - (.29f + .11f * i), ink)
            val slide: Float = GroundGait.progress(t - .60f, .34f)
            color(0xff9a62c7.toInt(), alpha)
            val dx: Float = x + (anchor - x) * slide
            val dy: Float = y + (.30f - y) * slide
            canvas.drawCircle(dx, dy, .039f, ink)
            color(0xfffff5ff.toInt(), alpha)
            canvas.drawCircle(dx, dy, .027f, ink)
        }
    }

    private fun juggle(canvas: Canvas, scene: PauseScene, t: Float, alpha: Float) {
        val y = scene.snowHeight(t)
        val spread = GroundGait.progress(t - .35f, .30f)
        val side = if (scene.baby) .407f else .36f
        val drift = .035f * sin(t * if (scene.baby) 15f else 9f)
        repeat(scene.flakes) { i ->
            val appear = when (i) {
                0 -> 1f
                1 -> GroundGait.progress(t - .31f, .18f)
                else -> GroundGait.progress(t - .56f, .16f)
            }
            val x = when (i) {
                0 -> side + drift
                1 -> -side - drift
                else -> side + .04f
            }
            val height = if (i == 2) -.03f + .035f * sin(t * 11f) else y + i * (1f - spread) * .10f
            canvas.save()
            canvas.translate(x, height)
            canvas.rotate((if (i == 1) -1 else 1) * (t * 160f + 50f * spread))
            flake(canvas, if (scene.chapter == DISCOVERY) .044f else .069f, alpha * appear)
            canvas.restore()
        }
    }

    private fun follow(canvas: Canvas, scene: PauseScene, t: Float, alpha: Float) {
        val wave = scene.wave(t)
        val catch = if (scene.chapter == CONFIDENCE) GroundGait.progress(t - .36f, .27f) else 0f
        val side = if (scene.baby) .365f + .063f * wave else .338f + .044f * wave
        val x = side * (1f - catch) + if (scene.baby) .025f * catch else 0f
        val y = scene.leafY(t)
        if (scene.chapter == SHARED_PRACTICE) {
            canvas.save()
            canvas.translate(-.34f + .035f * wave, y - .06f)
            canvas.rotate(-30f * wave - 60f * t)
            canvas.scale(.62f, .62f)
            drawLeaf(canvas, alpha * GroundGait.progress(t - .18f, .25f))
            canvas.restore()
        }
        canvas.translate(x, y)
        canvas.rotate((30f * wave + 72f * t) * (1f - catch) + 10f * catch)
        val size = when (scene.chapter) {
            DISCOVERY -> .63f
            CONFIDENCE -> .79f + .24f * catch
            else -> .80f
        }
        canvas.scale(size, size)
        drawLeaf(canvas, alpha)
    }

    // Each spoke is attached to the foreleg. Only connect spokes that have already grown.
    private fun weave(canvas: Canvas, scene: PauseScene, t: Float, alpha: Float) {
        canvas.translate(.31f, .28f)
        val count = scene.strands
        val wobble = if (scene.baby) .045f * sin(t * 16f) else 0f
        val rows = when (scene.chapter) {
            CONFIDENCE -> 3
            SHARED_PRACTICE -> 2
            else -> 0
        }
        ink.style = Paint.Style.FILL
        ink.strokeWidth = if (scene.baby) .019f else .014f
        var lastX = 0f
        var lastY = 0f
        repeat(count) { i ->
            val phase = i.toFloat() / (count - 1).coerceAtLeast(1)
            val angle = (if (count == 1) .45f else .07f + 1.06f * phase) + wobble
            val length = GroundGait.progress(t - .35f * phase, .24f)
            val x = .46f * sin(angle)
            val y = -.61f * cos(angle)
            color(0xfff0d7ff.toInt(), alpha)
            canvas.drawLine(0f, 0f, x * length, y * length, ink)
            if (i > 0 && length >= 1f) repeat(rows) { row ->
                val at = 1f - row * .24f
                val extend = GroundGait.progress(t - .57f - .068f * row, .12f)
                if (extend > 0f) canvas.drawLine(lastX * at, lastY * at, (lastX + (x - lastX) * extend) * at,
                    (lastY + (y - lastY) * extend) * at, ink)
            }
            if (length > 0f) {
                val slide = if (scene.chapter == PRACTICE) GroundGait.progress(t - .62f, .33f) else 0f
                val at = length * (1f - slide * .8f)
                color(0xff7b469e.toInt(), alpha)
                canvas.drawCircle(x * at, y * at, .045f, ink)
                color(0xffb3f4ff.toInt(), alpha)
                canvas.drawCircle(x * at, y * at, .033f, ink)
                color(0xffffffff.toInt(), alpha)
                canvas.drawCircle(x * at - .009f, y * at - .01f, .016f, ink)
            }
            lastX = x
            lastY = y
        }
    }
}
