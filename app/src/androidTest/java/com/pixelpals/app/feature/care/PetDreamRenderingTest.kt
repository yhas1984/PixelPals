package com.pixelpals.app.feature.care

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionRestPreview
import com.pixelpals.app.feature.home.Other3dArtwork
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PetDreamRenderingTest {
    @Test fun roomAndDesktopUseTheSameDreamSizeForEveryStage(): Unit {
        val painter = PetDreamPainter(use3d = true)
        val room = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888)
        val desktop = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888)
        try {
            for (pet in PetType.entries) for (stage in PetStage.entries) {
                val size: Float = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
                room.eraseColor(Color.TRANSPARENT)
                desktop.eraseColor(Color.TRANSPARENT)
                painter.draw(Canvas(room), 210f, 360f, size, 3f, false)
                painter.drawDesktop(Canvas(desktop), 210f, 360f, size, 3f, false)
                assertTrue("$pet $stage", room.sameAs(desktop))
            }
        } finally {
            room.recycle()
            desktop.recycle()
        }
    }

    @Test fun illustratedDreamsClearAllEdgesAtBothDriftExtremes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val ready = CountDownLatch(3)
        repeat(3) { Other3dArtwork.load(context, Other3dArtwork.dreamPath(it)) { ready.countDown() } }
        assertTrue(ready.await(5, TimeUnit.SECONDS))
        repeat(3) { assertNotNull(Other3dArtwork.dreamCloud(it)) }
        val painter = PetDreamPainter(use3d = true)
        for (side in listOf(64, 160, 240, 360)) {
            val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(side * side)
            try {
                for (i in 1..6) for (x in listOf(0f, side.toFloat())) {
                    val seconds = ((.5 + i) * Math.PI / .9).toFloat()
                    tile.eraseColor(Color.TRANSPARENT)
                    painter.drawDesktop(Canvas(tile), x, x * 2f, side * .8f, seconds, false)
                    tile.getPixels(pixels, 0, side, 0, 0, side, side)
                    assertTrue(pixels.any { it ushr 24 >= 128 })
                    assertTrue("Cloud clipped at $side, $x, $seconds", pixels.indices.none {
                        pixels[it] ushr 24 > 0 && (it % side !in 1 until side - 1 || it / side !in 1 until side - 1)
                    })
                }
            } finally { tile.recycle() }
        }
    }

    @Test fun tightDesktopLeavesSpaceForTheForeheadBelowTheCloud() {
        val tile = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        try {
            PetDreamPainter().drawDesktop(Canvas(tile), 120f, 180f, 192f, 4f, true)
            assertTrue((0 until 100).any { tile.getPixel(200, it) ushr 24 > 128 })
            for (y in 56 until 110) for (x in 60 until 180) {
                assertEquals("Dream overlaps the forehead at $x,$y", 0, tile.getPixel(x, y) ushr 24)
            }
        } finally { tile.recycle() }
    }

    @Test fun desktopDreamsStayInsideSmallWindowsAndRespectReducedMotion(): Unit {
        val painter: PetDreamPainter = PetDreamPainter()
        for (width: Int in listOf(64, 160, 320)) {
            val bitmap: Bitmap = Bitmap.createBitmap(width, width, Bitmap.Config.ARGB_8888)
            try {
                fun render(seconds: Float, reduced: Boolean): IntArray {
                    bitmap.eraseColor(Color.TRANSPARENT)
                    painter.drawDesktop(Canvas(bitmap), 0f, width.toFloat(), width * .8f, seconds, reduced)
                    return IntArray(width * width).also { bitmap.getPixels(it, 0, width, 0, 0, width, width) }
                }
                val initial: IntArray = render(0f, false)
                assertTrue(initial.all { Color.alpha(it) == 0 })
                val visible: IntArray = render(3f, false)
                assertTrue(visible.count { Color.alpha(it) > 128 } > 30)
                for (index: Int in 0 until width) {
                    assertEquals(0, Color.alpha(visible[index]))
                    assertEquals(0, Color.alpha(visible[(width - 1) * width + index]))
                    assertEquals(0, Color.alpha(visible[index * width]))
                    assertEquals(0, Color.alpha(visible[index * width + width - 1]))
                }
                assertArrayEquals(render(0f, true), render(20f, true))
            } finally { bitmap.recycle() }
        }
    }
}
