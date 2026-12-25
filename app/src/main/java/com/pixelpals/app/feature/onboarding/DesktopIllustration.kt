package com.pixelpals.app.feature.onboarding

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

/** A fictional launcher behind the existing baby animation. No permission or real screen data. */
class DesktopIllustration(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val screen = Path().apply {
        addRoundRect(62f, 9f, 238f, 291f, 24f, 24f, Path.Direction.CW)
    }
    private val wallpaper = LinearGradient(
        0f, 0f, 0f, 280f, intArrayOf(0xff83caca.toInt(), 0xffffe5b3.toInt(), 0xffc9e6c6.toInt()),
        floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP,
    )
    private val icons = intArrayOf(0xff438867.toInt(), 0xff547cc0.toInt(), 0xffdc7861.toInt(), 0xff695b91.toInt())

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(width / 300f, height / 300f)
        paint.color = 0x20305044
        canvas.drawOval(34f, 281f, 266f, 300f, paint)
        paint.color = 0xff324d48.toInt()
        canvas.drawRoundRect(55f, 2f, 245f, 298f, 31f, 31f, paint)
        canvas.drawRoundRect(52f, 68f, 58f, 102f, 2f, 2f, paint)
        canvas.drawRoundRect(242f, 89f, 248f, 116f, 2f, 2f, paint)
        canvas.save()
        canvas.clipPath(screen)
        paint.shader = wallpaper
        canvas.drawPath(screen, paint)
        paint.shader = null
        paint.color = 0xfffff0bf.toInt()
        canvas.drawCircle(207f, 106f, 24f, paint)
        paint.color = 0x98ffffff.toInt()
        canvas.drawRoundRect(69f, 94f, 115f, 103f, 5f, 5f, paint)
        canvas.drawCircle(96f, 92f, 10f, paint)
        canvas.drawCircle(83f, 96f, 7f, paint)
        paint.color = 0xff90bca3.toInt()
        canvas.drawOval(-64f, 137f, 213f, 348f, paint)
        paint.color = 0xff619783.toInt()
        canvas.drawOval(111f, 148f, 381f, 329f, paint)
        paint.color = 0xffb5d7a2.toInt()
        canvas.drawOval(-40f, 196f, 347f, 350f, paint)
        paint.color = 0xff324d48.toInt()
        canvas.drawRoundRect(132f, 15f, 168f, 21f, 3f, 3f, paint)
        paint.textSize = 32f
        canvas.drawText("09:41", 150f, 65f, paint)
        paint.color = 0x9fffffff.toInt()
        canvas.drawRoundRect(70f, 246f, 230f, 280f, 14f, 14f, paint)
        for (index in icons.indices) drawIcon(canvas, index)
        paint.color = 0xff324d48.toInt()
        canvas.drawRoundRect(128f, 284f, 172f, 287f, 1.5f, 1.5f, paint)
        canvas.restore()
        canvas.restore()
    }

    private fun drawIcon(canvas: Canvas, index: Int) {
        canvas.save()
        canvas.translate(93f + 38f * index, 263f)
        paint.color = icons[index]
        canvas.drawRoundRect(-12f, -12f, 12f, 12f, 7f, 7f, paint)
        paint.color = Color.WHITE
        when (index) {
            0 -> {
                canvas.drawRoundRect(-7f, -6f, 7f, 4f, 4f, 4f, paint)
                canvas.drawArc(-5f, 0f, 3f, 7f, 90f, 90f, true, paint)
            }
            1 -> {
                canvas.drawCircle(0f, 0f, 7f, paint)
                paint.color = icons[index]
                canvas.rotate(35f)
                canvas.drawOval(-2f, -6f, 2f, 6f, paint)
            }
            2 -> {
                canvas.drawRoundRect(-7f, -5f, 7f, 5f, 2f, 2f, paint)
                canvas.drawRect(-3f, -7f, 3f, -4f, paint)
                paint.color = icons[index]
                canvas.drawCircle(0f, 0f, 3.5f, paint)
            }
            3 -> {
                canvas.drawCircle(-3.5f, 3f, 3f, paint)
                canvas.drawCircle(4.5f, 1.5f, 3f, paint)
                canvas.drawRect(-2.5f, -6f, -.5f, 3f, paint)
                canvas.drawRect(5.5f, -6f, 7.5f, 1.5f, paint)
                canvas.drawRect(-2.5f, -6f, 7.5f, -3f, paint)
            }
        }
        canvas.restore()
    }
}
