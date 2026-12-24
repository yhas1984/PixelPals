package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pixelpals.app.core.domain.PetType

/** Unit ellipse with a soft edge. Shared geometry keeps furniture and paws on the same floor. */
internal class ContactShadow(tint: Int? = null) {
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f,
            if (tint == null) intArrayOf(0x80422227.toInt(), 0x4938222b, 0x0038222b)
            else intArrayOf(tint, (tint and 0x00ffffff) or 0x79000000, tint and 0x00ffffff),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP)
    }

    fun draw(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, opacity: Float) {
        if (rx <= 0f || ry <= 0f || opacity <= 0f) return
        shade.alpha = (255 * opacity).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(rx, ry)
        canvas.drawCircle(0f, 0f, 1f, shade)
        canvas.restore()
    }
}

/**
 * Soft local colour on the scenery behind the actor. Cool reflected sky separates
 * white wings from the cream floor, while embers pick out the imp's dark silhouette.
 * Position follows the body, even when flying, perching or hanging from a thread.
 */
internal class RoomLight private constructor(rgb: Int, private val day: Float, private val night: Float) {
    private val light = ContactShadow(rgb or 0xff000000.toInt())

    fun draw(canvas: Canvas, x: Float, bottom: Float, size: Float, isNight: Boolean) {
        light.draw(canvas, x, bottom - size * .40f, size * .68f, size * .57f, if (isNight) night else day)
    }

    companion object {
        fun forPet(pet: PetType): RoomLight = when (pet) {
            PetType.CORGI -> RoomLight(0xffdf96, .22f, .29f)
            PetType.GINGER -> RoomLight(0x875474, .36f, .23f)
            PetType.LUMI -> RoomLight(0x4bdbe2, .22f, .44f)
            PetType.MOKI -> RoomLight(0x329e94, .16f, .19f)
            PetType.TARO -> RoomLight(0xfde49e, .18f, .27f)
            PetType.PATITO -> RoomLight(0x408aa3, .46f, .34f)
            PetType.BLOOP -> RoomLight(0x7055ca, .52f, .41f)
            PetType.ANGEL -> RoomLight(0x6561a3, .61f, .40f)
            PetType.DIABLILLO -> RoomLight(0xff973e, .46f, .50f)
            PetType.YUKI -> RoomLight(0x527fc2, .32f, .28f)
            PetType.MENTA -> RoomLight(0x427e59, .25f, .23f)
            PetType.TELA -> RoomLight(0x7f4abe, .42f, .38f)
        }
    }
}
