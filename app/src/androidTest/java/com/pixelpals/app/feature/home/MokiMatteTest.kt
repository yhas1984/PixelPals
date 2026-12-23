package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.visuals.PetMotionAtlas
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MokiMatteTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 17f
    }

    @Test fun enclosedBackgroundClearsWithoutChangingEyesAndCrest() {
        val sheet = Bitmap.createBitmap(6 * 220, 4 * 246, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(38, 37, 58))
        try {
            for ((line, folder) in listOf("pets/moki/baby", "pets/moki").withIndex()) {
                for (sample in 1..2) {
                    checkBank(canvas, line, "$folder/moki_sheet_v1.png", sample, false)
                }
                checkBank(canvas, line + 2, "$folder/care_v1.png", 1, true)
            }
            File(context.cacheDir, "group-matte.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
        }
    }

    private fun checkBank(canvas: Canvas, line: Int, path: String, sample: Int, care: Boolean) {
        val before = context.assets.open(path).use {
            requireNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }))
        }
        val after = requireNotNull(PetMotionAtlas.decode(context.assets, path, sample))
        val columns = if (care) 4 else 5
        val cell = before.width / columns
        try {
            val head = Rect(0, 0, if (care) 170 else cell, cell / 2)
            val tail = when (line) {
                0 -> Rect(255, 265, 311, 336)
                1 -> Rect(232, 232, 289, 296)
                2 -> Rect(181, 142, 225, 200)
                else -> Rect(175, 121, 213, 182)
            }
            for (y in head.top until head.bottom) for (x in head.left until head.right) {
                assertEquals(before.getPixel(x, y), after.getPixel(x, y))
            }
            // This bright point sits on the green inner curl, separated from
            // the white backing by its dark contour. Preserve that highlight.
            if (line == 1 && sample == 1) {
                assertEquals(before.getPixel(264, 243), after.getPixel(264, 243))
            }
            var cleared = 0
            var totalCleared = 0
            for (y in tail.top / sample until tail.bottom / sample) for (x in tail.left / sample until tail.right / sample) {
                if (isLight(before, x, y) && Color.alpha(after.getPixel(x, y)) == 0) totalCleared++
                if (isLight(before, x, y) && isLight(before, x + 1, y) &&
                    isLight(before, x, y + 1) && isLight(before, x + 1, y + 1)) {
                    assertEquals("$path / $sample / $x,$y", 0, Color.alpha(after.getPixel(x, y)))
                    cleared++
                }
            }
            assertTrue("$path sample $sample missing solid backing patches", cleared * sample * sample > 120)
            assertTrue("$path sample $sample cleared only $totalCleared pixels", totalCleared * sample * sample > 420)
            if (line == 2) {
                // Frame 5 has a pale shine on the bent knee next to the coil.
                for (y in 201..206) for (x in 68..74) {
                    assertEquals(before.getPixel(256 + x, 256 + y), after.getPixel(256 + x, 256 + y))
                }
            }
            if (sample == 1) {
                val indices = if (care) listOf(0, 0, 4, 5, 16, 19) else listOf(0, 0, 4, 12, 14, 16)
                for ((col, index) in indices.withIndex()) {
                    val x = index % columns * cell
                    val y = index / columns * cell
                    val left = col * 220
                    val top = line * 246
                    canvas.drawBitmap(if (col == 0) before else after, Rect(x, y, x + cell, y + cell),
                        Rect(left, top, left + 220, top + 220), paint)
                    val label = when (col) {
                        0 -> "Antes"
                        1 -> "Después"
                        else -> if (care) "Cuidados" else "Movimiento"
                    }
                    val stage = if (line % 2 == 0) "Bebé" else "Adulto"
                    canvas.drawText("$stage · $label · $index", left + 12f, top + 237f, paint)
                }
            }
        } finally {
            before.recycle()
            after.recycle()
        }
    }

    private fun isLight(bitmap: Bitmap, x: Int, y: Int): Boolean {
        val color: Int = bitmap.getPixel(x, y)
        return Color.red(color) > 226 && Color.blue(color) > 180 &&
            Color.green(color) - Color.red(color) < 10 && Color.alpha(color) > 220
    }
}
