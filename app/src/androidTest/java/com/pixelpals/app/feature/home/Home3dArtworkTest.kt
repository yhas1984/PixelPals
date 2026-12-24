package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.HomeDecorationEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the raster home/object pass: assets must resolve and render for every pet. */
class Home3dArtworkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun repeatedNightSkiesRemainOpaqueAfterDrawingTranslucentDetails() {
        val painter = HomeScenePainter()
        val frame = Bitmap.createBitmap(500, 380, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame).apply { scale(.5f, .5f) }
        try {
            for (pet in PetType.entries) {
                for (hour in listOf(14, 22)) {
                    frame.eraseColor(Color.TRANSPARENT)
                    painter.drawBackground(canvas, HomeEnvironment.NIGHT, hour, pet)
                    assertEquals("$pet at $hour", 255, Color.alpha(frame.getPixel(250, 18)))
                }
            }
        } finally { frame.recycle() }
    }

    @Test fun nightCompositionMatchesLiveTintAndClearsAtDawnOrWhenChangingRooms(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val view = HomeSceneView(context)
            val expected = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            val output = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            val layer = HomeSceneView::class.java.getDeclaredField("nightLayer").apply { isAccessible = true }
            val art = HomeSceneView::class.java.getDeclaredField("art3d").apply { isAccessible = true }
            val draw = HomeSceneView::class.java.getDeclaredMethod("drawBackground", Canvas::class.java)
                .apply { isAccessible = true }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            try {
                for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
                    view.reviewHour = 20
                    view.loadPet(pet)
                    val assets = art.get(view) as Home3dArtwork
                    val source = Canvas(expected)
                    fun checkPixels(night: Boolean) {
                        source.drawBitmap(requireNotNull(assets.backdrop), null, RectF(0f, 0f, 1000f, 760f), paint)
                        assets.catTree?.let {
                            source.drawBitmap(it, null, RectF(GingerCatTree.IMAGE_LEFT, GingerCatTree.IMAGE_TOP,
                                GingerCatTree.IMAGE_RIGHT, GingerCatTree.IMAGE_BOTTOM), paint)
                        }
                        if (night) {
                            val dayCorner = expected.getPixel(10, 10)
                            val dayCentre = expected.getPixel(500, 436)
                            assets.drawRoom(source, paint, true)
                            assertTrue(expected.getPixel(10, 10) != dayCorner)
                            assertTrue(expected.getPixel(500, 436) != dayCentre)
                        }
                        draw.invoke(view, Canvas(output))
                        assertTrue("$pet hour ${view.reviewHour}", expected.sameAs(output))
                    }
                    val first = requireNotNull(layer.get(view))
                    checkPixels(true)
                    view.reviewHour = 6
                    assertTrue(first === layer.get(view))
                    checkPixels(true)
                    view.reviewHour = 7
                    assertEquals(null, layer.get(view))
                    checkPixels(false)
                    view.reviewHour = 19
                    checkPixels(false)
                    view.reviewHour = 20
                    checkPixels(true)
                    view.environment = HomeEnvironment.GARDEN
                    assertEquals(null, layer.get(view))
                    view.environment = HomeEnvironment.COZY
                    withTimeout(3_000) { while (layer.get(view) == null) delay(10) }
                    checkPixels(true)
                    view.releasePet()
                    assertEquals(null, layer.get(view))
                }
            } finally {
                view.releasePet()
                expected.recycle()
                output.recycle()
            }
        }
    }

    @Test fun everyPetResolvesAll3dAssets() {
        runBlocking {
            assertEquals(24, DecorationCatalog.all.size)
            for (pet in PetType.entries) {
                val art = Home3dArtwork.load(context, pet)
                assertEquals("decor " + pet, 24, art.decorSpriteCount)
                assertNotNull("backdrop " + pet, art.backdrop)
                assertNotNull("signature " + pet, art.signature)
                assertEquals("starters " + pet, 3, art.starterSpriteCount)
                for (item in DecorationCatalog.all) assertNotNull(pet.name + "/" + item.id, art.decorationBitmap(item.id))
            }
        }
    }

    @Test fun gingerCatTreeGapIsTransparent() {
        val art = runBlocking { Home3dArtwork.load(context, PetType.GINGER) }
        val tree = requireNotNull(art.catTree)
        // Gap between the middle platform and the cat house must show the room behind it.
        for (fx in listOf(.40f, .46f, .52f, .58f)) for (fy in listOf(.50f, .525f, .55f)) {
            val x: Int = (tree.width * fx).toInt()
            val y: Int = (tree.height * fy).toInt()
            assertEquals("opaque gap pixel at $x,$y", 0, Color.alpha(tree.getPixel(x, y)))
        }
        assertTrue("the tree furniture must stay opaque", Color.alpha(tree.getPixel((tree.width * .5f).toInt(), (tree.height * .10f).toInt())) > 200)
    }

    @Test fun renderAll3dHomes() {
        val sheet = Bitmap.createBitmap(1200, 1400, Bitmap.Config.ARGB_8888)
        val sheetCanvas = Canvas(sheet)
        sheetCanvas.drawColor(Color.rgb(246, 242, 235))
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(40, 60, 77); textSize = 20f }
        try {
            for ((index, pet) in PetType.entries.withIndex()) {
                val view = HomeSceneView(context).apply {
                    reviewSeed = 42
                    reviewHour = 14
                    environment = HomeEnvironment.COZY
                    treasure = "🪙"
                    placements = listOf(
                        HomeDecorationEntity(pet.name.lowercase(), "linen_bed", 0, 2),
                        HomeDecorationEntity(pet.name.lowercase(), "ball", 1, 2),
                        HomeDecorationEntity(pet.name.lowercase(), "ceramic_bowl", 2, 2),
                        HomeDecorationEntity(pet.name.lowercase(), "oak_shelf", 3, 0),
                        HomeDecorationEntity(pet.name.lowercase(), "glass_case", 4, 0),
                        HomeDecorationEntity(pet.name.lowercase(), "fern", 4, 2),
                    )
                }
                try {
                    runBlocking { view.loadPet(pet) }
                    view.measure(
                        android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY),
                        android.view.View.MeasureSpec.makeMeasureSpec(760, android.view.View.MeasureSpec.EXACTLY),
                    )
                    view.layout(0, 0, 1000, 760)
                    val scene = Bitmap.createBitmap(400, 304, Bitmap.Config.ARGB_8888)
                    try {
                        val canvas = Canvas(scene)
                        canvas.scale(400f / 1000f, 304f / 760f)
                        view.draw(canvas)
                        val x = index % 3 * 400f
                        val y = index / 3 * 334f
                        sheetCanvas.drawBitmap(scene, x, y, null)
                        sheetCanvas.drawText(pet.name, x + 12f, y + 326f, label)
                    } finally { scene.recycle() }
                } finally { view.releasePet() }
            }
            File(context.filesDir, "home3d-render-all.png").outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally { sheet.recycle() }
    }
}
