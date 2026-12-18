package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.care.PetDreamPainter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Verifies the phase-4 raster assets and their 2D fallback mapping. */
@RunWith(AndroidJUnit4::class)
class Phase4ArtworkTest {
    @Test fun memoriesDreamsAndPortraitsResolve() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("memories/forest.webp", Other3dArtwork.memoryPath("expedition", "forest"))
        assertEquals("memories/night.webp", Other3dArtwork.memoryPath("expedition", "night"))
        assertEquals("memories/meadow.webp", Other3dArtwork.memoryPath("expedition", "meadow"))
        assertEquals("memories/care.webp", Other3dArtwork.memoryPath("care", "FEED"))
        assertEquals("memories/bond.webp", Other3dArtwork.memoryPath("bond", ""))
        assertEquals("memories/bond.webp", Other3dArtwork.memoryPath("adopt", ""))
        assertNull("Object memories keep the vector object illustration", Other3dArtwork.memoryPath("object", "ball"))

        val files = listOf("forest", "night", "meadow", "care", "bond").map { "memories/" + it + ".webp" }
        val all = files + (0..2).map { Other3dArtwork.dreamPath(it) }
        for (path in all) assertNotNull("Missing or undecodable asset: " + path, Other3dArtwork.loadNow(context, path))

        for (pet in PetType.entries) {
            val portrait = Other3dArtwork.portrait(context, pet)
            if (pet == PetType.NUBE_MICHI || pet == PetType.JELLY || pet == PetType.PIRU) {
                assertNull("Missing 2D fallback for " + pet.name, portrait)
            } else {
                assertNotNull("Missing 3D portrait for " + pet.name, portrait)
            }
        }
    }

    @Test fun dreamCloudPainterUsesPreloaded3dSprites() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (index in 0..2) {
            assertNotNull(Other3dArtwork.loadNow(context, Other3dArtwork.dreamPath(index)))
        }
        val painter = PetDreamPainter(use3d = true)
        fun render(seconds: Float, reduced: Boolean): Bitmap =
            Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888).also { bitmap ->
                painter.draw(Canvas(bitmap), 500f, 650f, 300f, seconds, reduced)
            }
        val frames = listOf(render(3f, false), render(11f, false), render(19f, false))
        try {
            for (frame in frames) {
                val pixels = IntArray(frame.width * frame.height)
                frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
                assertTrue("Dream cloud is not visible", pixels.count { it ushr 24 > 128 } > 1000)
            }
            assertFalse("Moon and heart must be different sprites", frames[0].sameAs(frames[1]))
            assertFalse("Heart and ball must be different sprites", frames[1].sameAs(frames[2]))
            assertFalse("Moon and ball must be different sprites", frames[0].sameAs(frames[2]))
            val reducedStart = render(2f, true)
            val reducedEnd = render(20f, true)
            try {
                assertTrue("Reduced motion must freeze the 3D cloud", reducedStart.sameAs(reducedEnd))
            } finally { reducedStart.recycle(); reducedEnd.recycle() }
            val sheet = Bitmap.createBitmap(3000, 760, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(sheet)
                canvas.drawColor(0xFFF7F3EC.toInt())
                frames.forEachIndexed { index, frame -> canvas.drawBitmap(frame, index * 1000f, 0f, null) }
                File(context.getExternalFilesDir(null), "phase4-dreams-review.png").outputStream().use { stream ->
                    sheet.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
            } finally { sheet.recycle() }
        } finally { frames.forEach { it.recycle() } }
    }
}
