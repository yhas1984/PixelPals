package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.sin

/** Small silhouettes above the placement grid. All geometry and shaders are reused. */
internal class HabitatDetails {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val gold = ContactShadow(0xffffd477.toInt())
    private val mint = ContactShadow(0xff82fff2.toInt())
    private val leaf = Path().apply {
        moveTo(-15f, 4f)
        quadTo(-5f, -12f, 15f, -4f)
        quadTo(4f, 10f, -15f, 4f)
    }
    private val feather = Path().apply {
        moveTo(-18f, 8f)
        quadTo(-14f, -5f, -5f, -5f)
        lineTo(-7f, -2f)
        quadTo(1f, -10f, 20f, -9f)
        quadTo(16f, 1f, 7f, 3f)
        lineTo(9f, 0f)
        quadTo(3f, 8f, -18f, 8f)
    }

    fun draw(c: Canvas, pet: PetType, stage: PetStage, indoor: Boolean, seconds: Float, encounter: HabitatEncounter?, foreground: Boolean = false) {
        val baby = stage == PetStage.BABY
        val time = if (baby) seconds * .78f else seconds
        val count = when (pet) {
            PetType.MOKI, PetType.TARO -> 2
            PetType.YUKI -> 19
            PetType.TELA -> 6
            PetType.LUMI, PetType.DIABLILLO -> 9
            else -> 5
        }
        val selected = encounter?.index ?: -1
        val inFront = if (encounter != null && encounter.approach > .05f &&
            pet != PetType.PATITO && pet != PetType.YUKI) selected else -1
        if (foreground && inFront < 0) return
        val first = if (foreground) inFront else 0
        val last = if (foreground) inFront else count - 1
        for (index in first..last) {
            if (!foreground && index == inFront) continue
            val seed = HabitatEncounter.seed(index)
            val phase = HabitatEncounter.phase(time, index)
            val wave = sin(time * .82f + index * 2.4f)
            val x = 172f + (index * 257f + 84f) % 654f + wave * 28f
            val y = 44f + phase * 293f
            val focus = encounter?.takeIf { it.index == index }
            val fade = sin(phase * 3.141593f).coerceIn(0f, 1f)
            val opacity = (220f * fade + (focus?.approach ?: 0f) * (245f - 220f * fade)).toInt()
            val size = (.84f + index % 3 * .13f) * if (baby) .83f else 1f
            c.save()
            when (pet) {
                PetType.CORGI, PetType.GINGER, PetType.ANGEL -> {
                    if (focus != null) follow(c, pet, focus, x + 36f * wave, y)
                    c.translate(x + 36f * wave, y)
                    c.rotate(50f * wave + 23f)
                    c.scale(size, size)
                    drift(c, pet, opacity)
                }
                PetType.YUKI -> {
                    val snowX = if (indoor) 277f + (index * 97 % 465) + 15f * wave else x
                    val snowY = if (indoor) 69f + phase * 194f else y
                    if (focus != null) follow(c, pet, focus, snowX, snowY)
                    dot(c, snowX, snowY + 1.4f, 6f * size, 0x6081b8, opacity / 2)
                    dot(c, snowX, snowY, 5f * size, 0xffffff, opacity)
                }
                PetType.MOKI, PetType.TARO -> {
                    val flyX = x + 77f * wave
                    val flyY = 165f + 69f * sin(time * .66f + index * 3f)
                    if (focus != null) follow(c, pet, focus, flyX, flyY)
                    c.translate(flyX, flyY)
                    c.rotate(-17f + wave * 14f)
                    c.scale(size, size)
                    if (pet == PetType.MOKI) butterfly(c, time + index) else bee(c, time + index)
                }
                PetType.MENTA -> {
                    if (focus != null) follow(c, pet, focus, x, 355f - y * .86f)
                    c.translate(x, 355f - y * .86f)
                    c.rotate(26f * wave)
                    c.scale(size, size)
                    seed(c, opacity, focus?.attention ?: 0f)
                }
                PetType.PATITO -> {
                    val rippleX = if (indoor) 327f + (index * 137 % 363) else x
                    val rippleY = if (indoor) 311f + seed * 59f else 358f + seed * 39f
                    if (focus != null) follow(c, pet, focus, rippleX, rippleY)
                    ripple(c, rippleX, rippleY, (9f + 41f * phase) * size, opacity)
                }
                PetType.BLOOP -> {
                    if (focus != null) follow(c, pet, focus, x, 386f - y)
                    bubble(c, x, 386f - y, 11f * size, opacity)
                }
                PetType.DIABLILLO -> {
                    val emberX = if (index % 2 == 0) 146f + 162f * seed else 695f + 146f * seed
                    if (focus != null) follow(c, pet, focus, emberX + wave * 14f, 387f - y)
                    gold.draw(c, emberX + wave * 14f, 387f - y, 24f, 26f, opacity / 360f)
                    dot(c, emberX + wave * 14f, 387f - y, 4.3f * size, 0xffc073, opacity)
                }
                PetType.LUMI -> {
                    val cy = 104f + 201f * seed + 26f * sin(time + index)
                    if (focus != null) follow(c, pet, focus, x, cy)
                    val glow = if (index % 2 == 0) mint else gold
                    glow.draw(c, x, cy, 27f, 27f, .52f + .24f * wave)
                    dot(c, x, cy, 4.6f * size, 0xfffee1, (194 + wave * 58).toInt())
                }
                PetType.TELA -> {
                    // Travel along the three upper spokes, below the actual silk and flies.
                    val ray = TelaHomeWeb.BOUNDARY[5 + index % 3]
                    val distance = .29f + phase * .63f
                    val cx = 500f + (ray.x - 500f) * distance
                    val cy = 380f + (ray.y - 380f) * distance
                    if (focus != null) follow(c, pet, focus, cx, cy)
                    gold.draw(c, cx, cy, 21f, 21f, opacity / 355f)
                    dot(c, cx, cy, 5f * size, 0xfffada, opacity)
                }
            }
            c.restore()
        }
    }

    // Transform just one existing motif. At either endpoint its ordinary trajectory is untouched.
    private fun follow(c: Canvas, pet: PetType, cue: HabitatEncounter, ox: Float, oy: Float) {
        val blend = cue.approach
        val beat = cue.beat
        val reach = cue.side * cue.size
        val arc = sin(cue.progress * 6.283185f)
        var x = cue.x + reach * .48f
        var y = cue.y - cue.size * .62f
        when (pet) {
            PetType.CORGI -> { x = cue.x + reach * .43f; y = cue.y - cue.size * (.16f + .11f * beat) }
            PetType.GINGER -> { x += reach * (.23f * beat - .15f); y += cue.size * (.29f - .28f * beat) }
            PetType.LUMI -> { x = cue.x - reach * (.42f + .12f * arc); y -= cue.size * .24f * beat }
            PetType.MOKI -> { x += reach * .12f * arc; y -= cue.size * (.04f + .13f * beat) }
            PetType.TARO -> { x += reach * .16f * arc; y += cue.size * (.17f - .08f * beat) }
            PetType.MENTA -> { x += reach * .14f * arc; y -= cue.size * .27f * beat }
            PetType.ANGEL -> { x -= reach * .17f; y += cue.size * .12f * arc }
            PetType.DIABLILLO -> y -= cue.size * .28f * beat
            PetType.BLOOP -> { x -= reach * .14f; y += cue.size * (.13f - .28f * beat) }
            // Water and snow stay in their own plane.
            PetType.PATITO, PetType.YUKI -> { x = ox; y = oy }
            PetType.TELA -> {
                // Both points are on radial silk. Route through the hub, never across open air.
                val atHub = cue.x == 500f && cue.y == 380f
                val inward = (blend * 1.6f).coerceAtMost(1f)
                val outward = ((blend - .625f) / .375f).coerceAtLeast(0f)
                if (atHub) {
                    val ray = TelaHomeWeb.BOUNDARY[5 + cue.index % 3]
                    x = ox + (500f + (ray.x - 500f) * .32f - ox) * blend
                    y = oy + (380f + (ray.y - 380f) * .32f - oy) * blend
                } else {
                    x = ox + (500f - ox) * inward + (cue.x - 500f) * outward * .78f
                    y = oy + (380f - oy) * inward + (cue.y - 380f) * outward * .78f
                }
            }
        }
        val weight = if (pet == PetType.TELA) 1f else blend
        c.translate((x.coerceIn(44f, 956f) - ox) * weight, (y.coerceIn(42f, 704f) - oy) * weight)
        val halo = if (pet == PetType.YUKI || pet == PetType.PATITO || pet == PetType.BLOOP) mint else gold
        halo.draw(c, ox, oy, 42f, 36f, blend * (.28f + .32f * beat))
        val scale = 1f + blend * .27f + beat * when (pet) {
            PetType.YUKI, PetType.TELA -> 1.1f
            PetType.ANGEL, PetType.MENTA, PetType.DIABLILLO -> .66f
            else -> .31f
        }
        c.scale(scale, scale, ox, oy)
    }

    private fun color(rgb: Int, alpha: Int) {
        ink.color = rgb or (alpha shl 24)
    }

    private fun dot(c: Canvas, x: Float, y: Float, radius: Float, rgb: Int, alpha: Int) {
        color(rgb, alpha)
        c.drawCircle(x, y, radius, ink)
    }

    private fun drift(c: Canvas, pet: PetType, alpha: Int) {
        val angel = pet == PetType.ANGEL
        val ginger = pet == PetType.GINGER
        color(if (angel) 0xfff9dc else if (ginger) 0xff94a4 else 0xc3de68, alpha)
        if (ginger) c.drawOval(-10f, -6f, 10f, 6f, ink) else c.drawPath(if (angel) feather else leaf, ink)
        color(if (angel) 0xd79c4f else if (ginger) 0xffdfd0 else 0x749444, alpha)
        ink.strokeWidth = 1.8f
        if (ginger) c.drawLine(-6f, 0f, 0f, 0f, ink)
        else c.drawLine(if (angel) -22f else -15f, if (angel) 10f else 5f, 9f, -3f, ink)
    }

    private fun bee(c: Canvas, time: Float) {
        color(0xffbf39, 242)
        c.drawOval(-13f, -7f, 10f, 8f, ink)
        color(0x633f31, 243)
        ink.strokeWidth = 3.2f
        c.drawLine(-6f, -5f, -6f, 6f, ink)
        c.drawLine(1f, -6f, 1f, 6f, ink)
        dot(c, 9f, 0f, 5.5f, 0x633f31, 242)
        color(0xfffee7, 213)
        val wing = 12f + 6f * abs(sin(time * 8f))
        c.drawOval(-11f, -wing, 0f, -3f, ink)
        c.drawOval(-2f, -wing, 8f, -3f, ink)
    }

    private fun butterfly(c: Canvas, time: Float) {
        val opening = .42f + .58f * abs(sin(time * 5.2f))
        c.save()
        c.scale(opening, 1f)
        color(0x33cfc9, 233)
        c.drawOval(-17f, -14f, 0f, 4f, ink)
        c.drawOval(0f, -14f, 17f, 4f, ink)
        color(0x88f6ee, 233)
        c.drawOval(-12f, 0f, 0f, 11f, ink)
        c.drawOval(0f, 0f, 12f, 11f, ink)
        c.restore()
        color(0x514041, 234)
        ink.strokeWidth = 3.6f
        c.drawLine(0f, -7f, 0f, 8f, ink)
    }

    private fun seed(c: Canvas, alpha: Int, attention: Float) {
        if (attention > 0f) {
            color(0x647639, (attention * 176).toInt())
            ink.strokeWidth = 3.8f
            for (i in -2..2) c.drawLine(0f, 0f, i * 5f, -11f + abs(i) * 3f, ink)
            c.drawLine(0f, 0f, 2f, 15f, ink)
        }
        color(0xfffee5, alpha)
        ink.strokeWidth = 2f
        for (i in -2..2) c.drawLine(0f, 0f, i * 5f, -11f + abs(i) * 3f, ink)
        c.drawLine(0f, 0f, 2f, 15f, ink)
        dot(c, 2f, 15f, 3f, 0xffc86c, alpha)
    }

    private fun ripple(c: Canvas, x: Float, y: Float, radius: Float, alpha: Int) {
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 4f
        color(0x198f9b, alpha * 2 / 3)
        c.drawArc(x - radius, y - 4f, x + radius, y + 8f, 12f, 142f, false, ink)
        ink.strokeWidth = 3.2f
        color(0xe4ffff, alpha)
        c.drawArc(x - radius, y - 6f, x + radius, y + 6f, 12f, 142f, false, ink)
        c.drawArc(x - radius, y - 6f, x + radius, y + 6f, 203f, 89f, false, ink)
        ink.style = Paint.Style.FILL
    }

    private fun bubble(c: Canvas, x: Float, y: Float, radius: Float, alpha: Int) {
        dot(c, x, y, radius, 0x90d8ff, alpha / 4)
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 2f
        dot(c, x, y, radius, 0xc1ebff, alpha * 2 / 3)
        ink.style = Paint.Style.FILL
        dot(c, x - radius * .35f, y - radius * .45f, radius * .22f, 0xffffff, alpha)
    }
}
