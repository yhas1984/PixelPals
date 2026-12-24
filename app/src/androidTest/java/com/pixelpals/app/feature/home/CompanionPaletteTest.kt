package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CompanionPalette
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionPaletteTest {
    @Test fun stageAndLightPreserveTransparencyAndSeparatePaleHighlights() {
        val sample = Bitmap.createBitmap(256, 2, Bitmap.Config.ARGB_8888)
        val output = Bitmap.createBitmap(256, 2, Bitmap.Config.ARGB_8888)
        try {
            for (i in 0..255) {
                sample.setPixel(i, 0, Color.argb(i, 140, 180, 236))
                sample.setPixel(i, 1, Color.rgb(i, i, i))
            }
            val canvas = Canvas(output)
            val brush = Paint()
            for (pet in PetType.entries) {
                val levels = PetStage.entries.map { stage ->
                    val palette = CompanionPalette.forPet(pet, stage)
                    assertSame(palette, CompanionPalette.forPet(pet, stage))
                    val samples = listOf(palette.daylight, palette.moonlight).map { filter ->
                        output.eraseColor(Color.TRANSPARENT)
                        brush.colorFilter = filter
                        canvas.drawBitmap(sample, 0f, 0f, brush)
                        for (i in 0..255) assertEquals("$pet $stage at $i", i, Color.alpha(output.getPixel(i, 0)))
                        val white = output.getPixel(255, 1)
                        if (pet == PetType.BLOOP || pet == PetType.ANGEL) {
                            assertTrue("$pet $stage highlights", Color.green(white) < 235)
                        }
                        val dark = output.getPixel(0, 1)
                        assertTrue("$pet $stage range", Color.green(white) - Color.green(dark) > 175)
                        dark to white
                    }
                    assertTrue(Color.red(samples.first().second) > Color.red(samples.last().second))
                    Color.red(samples.first().first)
                }
                assertTrue("$pet softer baby ink", levels[PetStage.BABY.ordinal] > levels[PetStage.ADULT.ordinal])
            }
        } finally { sample.recycle(); output.recycle() }
    }
}
