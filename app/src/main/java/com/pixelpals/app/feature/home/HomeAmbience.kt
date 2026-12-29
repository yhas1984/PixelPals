package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.sin

/** Room-space lighting stays behind the web, furniture, controls and companion. */
internal class HomeAmbience {
    private val details = HabitatDetails()
    private val honey = ContactShadow(0xffffb951.toInt())
    private val pearl = ContactShadow(0xff9adaff.toInt())
    private val aurora = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, 315f,
            intArrayOf(0x883b348e.toInt(), 0x997677ff.toInt(), 0x9940ebd9.toInt(), 0x0065ffe1),
            floatArrayOf(0f, .34f, .64f, 1f), Shader.TileMode.CLAMP)
    }
    private val ribbon = android.graphics.Path()
    private val morning = wash(0x63ffe295, 0x10ffdb89, 0x425878ae)
    private val evening = wash(0x624b3672, 0x28ff7744, 0x84ff973f.toInt())
    private val coolSky = Paint().apply {
        shader = LinearGradient(0f, 60f, 0f, 500f, intArrayOf(0x81253260.toInt(), 0x63223970, 0x00223970),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP)
    }
    private val beams = Paint().apply {
        shader = LinearGradient(-245f, 0f, 245f, 0f,
            intArrayOf(0x00fff4bd, 0x54fff4bd, 0x12fff5d8, 0x00fff2bd, 0x37ffe9ad, 0x00ffe9ad),
            floatArrayOf(0f, .27f, .31f, .48f, .57f, 1f), Shader.TileMode.CLAMP)
    }

    private fun wash(left: Int, mid: Int, right: Int): Paint = Paint().apply {
        shader = LinearGradient(0f, 90f, 960f, 590f, intArrayOf(left, mid, right), null, Shader.TileMode.CLAMP)
    }

    fun draw(canvas: Canvas, pet: PetType, stage: PetStage, environment: HomeEnvironment,
             light: HomeLight, seconds: Float, editing: Boolean, encounter: HabitatEncounter? = null) {
        val indoor = environment == HomeEnvironment.COZY
        val dimRoom = indoor && (pet == PetType.BLOOP || pet == PetType.LUMI || pet == PetType.DIABLILLO)
        if (light.dawn > 0f) tint(canvas, morning, light.dawn, dimRoom)
        if (light.sunset > 0f) tint(canvas, evening, light.sunset, dimRoom)
        if (indoor && !dimRoom) {
            if (light.darkness > 0f) {
                coolSky.alpha = (light.darkness * 255f).toInt()
                canvas.drawRect(0f, 0f, 1000f, 500f, coolSky)
            }
            drawBeams(canvas, light)
        }
        if (!editing && com.pixelpals.app.core.visuals.TrialAppearance.hasAurora) {
            val wave = 28f * sin(seconds * .43f)
            ribbon.rewind()
            ribbon.moveTo(-20f, -100f)
            ribbon.lineTo(1020f, -100f)
            ribbon.lineTo(1020f, 260f)
            ribbon.cubicTo(760f, 60f + wave, 480f, 455f - wave, -20f, 174f + wave)
            ribbon.close()
            canvas.drawPath(ribbon, aurora)
            pearl.draw(canvas, 460f + wave, 144f, 285f, 80f, .33f)
        }
        if (indoor) drawFixtures(canvas, pet, light, seconds)
        if (!editing) details.draw(canvas, pet, stage, indoor, seconds, encounter)
    }

    // Once airborne, the single approaching detail clears the shelves but stays behind the pet.
    fun drawApproach(canvas: Canvas, pet: PetType, stage: PetStage, environment: HomeEnvironment,
                     seconds: Float, encounter: HabitatEncounter) {
        details.draw(canvas, pet, stage, environment == HomeEnvironment.COZY, seconds, encounter, foreground = true)
    }

    private fun tint(canvas: Canvas, paint: Paint, amount: Float, dimRoom: Boolean) {
        paint.alpha = (amount * if (dimRoom) 155 else 255).toInt()
        canvas.drawRect(0f, 0f, 1000f, 760f, paint)
    }

    private fun drawBeams(canvas: Canvas, light: HomeLight) {
        val warmth = light.dawn + light.sunset
        if (warmth <= 0f) return
        val direction = if (light.dawn > 0f) 1f else -1f
        beams.alpha = (210f * warmth).toInt()
        canvas.save()
        canvas.translate(500f - direction * 92f, 0f)
        canvas.skew(direction * .43f, 0f)
        canvas.drawRect(-245f, 0f, 245f, 760f, beams)
        canvas.restore()
        honey.draw(canvas, 500f + direction * 124f, 480f, 442f, 91f, .26f * warmth)
    }

    private fun drawFixtures(c: Canvas, pet: PetType, light: HomeLight, seconds: Float) {
        val pulse = .9f + .1f * sin(seconds * 1.65f)
        val glow = (.12f + light.lamps * .42f) * pulse
        when (pet) {
            PetType.CORGI -> honey.draw(c, 951f, 363f, 130f, 132f, glow)
            PetType.GINGER -> honey.draw(c, 892f, 214f, 142f, 146f, glow)
            PetType.YUKI -> honey.draw(c, 970f, 341f, 154f, 152f, glow)
            PetType.BLOOP -> pearl.draw(c, 566f, 115f, 192f, 190f, .38f * pulse)
            PetType.LUMI -> {
                honey.draw(c, 38f, 138f, 108f, 106f, glow)
                honey.draw(c, 170f, 203f, 90f, 105f, glow)
                pearl.draw(c, 954f, 409f, 93f, 80f, .38f * pulse)
            }
            PetType.DIABLILLO -> {
                honey.draw(c, 219f, 111f, 145f, 151f, .47f * pulse)
                honey.draw(c, 765f, 111f, 145f, 151f, .46f * (1.8f - pulse))
            }
            else -> Unit
        }
    }
}
