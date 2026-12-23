package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class GingerTreeRenderingTest {
    @Test fun renderExistingPosesOnTheCatTreeRoute() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val art = HomeLocomotion.load(context, PetType.GINGER)
        val sceneArt = Home3dArtwork.load(context, PetType.GINGER)
        assertNotNull("Ginger COZY backdrop", sceneArt.backdrop)
        assertNotNull("Ginger 3D cat tree", sceneArt.catTree)
        val visit = GingerTreeVisit(500f, 650f)
        val motion = CompanionMotion()
        val sheet = Bitmap.createBitmap(1600, 1336, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(250, 247, 239))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; color = Color.rgb(51, 60, 53) }
        val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        val seen = mutableSetOf<GingerTreeVisit.Phase>()
        var index = 0
        repeat(5000) {
            visit.advance(1f / 60f)
            if (visit.elapsed > .15f && seen.add(visit.phase) && index < 16) {
                canvas.save()
                canvas.translate(index % 4 * 400f, index / 4 * 334f)
                canvas.save(); canvas.clipRect(0f, 0f, 400f, 304f); canvas.scale(.4f, .4f)
                canvas.drawBitmap(sceneArt.backdrop!!, null, RectF(0f, 0f, 1000f, 760f), bitmapPaint)
                canvas.drawBitmap(
                    sceneArt.catTree!!,
                    null,
                    RectF(
                        GingerCatTree.IMAGE_LEFT,
                        GingerCatTree.IMAGE_TOP,
                        GingerCatTree.IMAGE_RIGHT,
                        GingerCatTree.IMAGE_BOTTOM,
                    ),
                    bitmapPaint,
                )
                val target = RectF(visit.x - 145f, visit.y - 290f, visit.x + 145f, visit.y)
                canvas.save()
                if (visit.facingLeft) canvas.scale(-1f, 1f, visit.x, visit.y)
                art.draw(canvas, paint, target, motion, false, visit.clip, visit.clipSeconds)
                canvas.restore(); canvas.restore()
                canvas.drawText(visit.phase.name, 12f, 326f, paint)
                canvas.restore()
                index++
            }
        }
        assertEquals(15, index)
        assertEquals(GingerTreeVisit.Phase.entries.toSet() - GingerTreeVisit.Phase.DONE, seen)
        assertEquals(GingerTreeVisit.Phase.DONE, visit.phase)
        File(context.getExternalFilesDir(null), "ginger-tree.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet.recycle()
    }
}
