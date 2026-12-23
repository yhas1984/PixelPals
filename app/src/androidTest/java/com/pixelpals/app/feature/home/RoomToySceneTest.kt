package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomToySceneTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)

    @After fun cleanup() = context.clearPreferences()

    private fun HomeSceneView.tap(x: Float, y: Float) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, 100, action, x, y, 0)
            try { onTouchEvent(event) } finally { event.recycle() }
        }
    }

    @Test fun starterToyPlaysInPlaceOfFavoriteAtBothStages(): Unit = runBlocking {
        CompanionPreferences(context).reducedMotion = false
        val sheet = Bitmap.createBitmap(1500, 760, Bitmap.Config.ARGB_8888)
        val mainCanvas = Canvas(sheet)
        val contact = Bitmap.createBitmap(sheet.width, sheet.height, Bitmap.Config.ARGB_8888)
        val contactCanvas = Canvas(contact)
        try {
            withContext(Dispatchers.Main) {
                for ((column, pet) in pets.withIndex()) for ((row, stage) in PetStage.entries.withIndex()) {
                    val scene = HomeSceneView(context).apply { reviewSeed = 17; layout(0, 0, 1000, 760) }
                    val id = pet.name.lowercase()
                    try {
                        scene.loadPet(pet, stage)
                        val home = CompanionHomeEntity(id, favoriteObject = "star_toy")
                        scene.home = home
                        scene.placements = listOf(HomeDecorationEntity(id, "ball", 1, 2),
                            HomeDecorationEntity(id, "star_toy", 4, 2))
                        var fallbacks = 0
                        scene.onPet = { fallbacks++ }
                        scene.onObject = { if (!scene.playWithToy(it.id)) fallbacks++ }
                        repeat(3) { scene.tap(312f, 609f) }
                        assertEquals("$pet $stage", CompanionActivity.APPROACH_TOY, scene.activity)
                        var guard = 300
                        while (scene.activity != CompanionActivity.PLAY && guard-- > 0) scene.advanceScene(50)
                        assertEquals("$pet $stage", CompanionActivity.PLAY, scene.activity)
                        fun draw(canvas: Canvas = mainCanvas) {
                            canvas.save()
                            canvas.translate(column * 500f, row * 380f)
                            canvas.scale(.5f, .5f)
                            scene.draw(canvas)
                            canvas.restore()
                        }
                        var captured = false
                        repeat(16) {
                            scene.advanceScene(50)
                            if (!captured && (scene.ballPlay?.seconds?.let { it >= .30f } == true ||
                                    scene.yarnPlayPhase == GingerYarnPlay.Phase.LAND_HIT)) {
                                draw(contactCanvas)
                                captured = true
                            }
                        }
                        when (pet) {
                            PetType.CORGI -> {
                                assertTrue("No ball contact for $stage", captured)
                                val play = requireNotNull(scene.ballPlay)
                                assertEquals(312.5f, play.slotX)
                                scene.tap(play.ballX, play.ballY)
                                repeat(3) { scene.advanceScene(50) }
                                assertSame(play, scene.ballPlay)
                                assertTrue(play.ballY < play.slotY - 40f)
                            }
                            PetType.GINGER -> {
                                if (!captured) {
                                    var remaining = 20
                                    while (scene.yarnPlayPhase != GingerYarnPlay.Phase.LAND_HIT && remaining-- > 0) scene.advanceScene(25)
                                    assertEquals(GingerYarnPlay.Phase.LAND_HIT, scene.yarnPlayPhase)
                                    draw(contactCanvas)
                                }
                                assertEquals("ball", scene.playingYarnId)
                                assertNotNull(scene.yarnPlayPhase)
                            }
                            PetType.LUMI -> {
                                draw(contactCanvas)
                                draw()
                                val spark = requireNotNull(scene.star)
                                assertTrue(spark.x < 600f)
                                scene.tap(spark.x, spark.y)
                                assertNull(scene.star)
                                repeat(9) { scene.advanceScene(100) }
                                draw()
                                assertNotNull("A second star must be catchable", scene.star)
                            }
                            else -> error("Unexpected pet")
                        }
                        draw()
                        if (pet == PetType.LUMI) {
                            assertTrue(scene.performAccessibilityAction(R.id.companionRoomPlay, null))
                            assertNull(scene.star)
                        }
                        assertEquals(0, fallbacks)
                        assertSame(home, scene.home)
                        scene.stopToyPlay()
                        assertNull(scene.star)
                        assertNull(scene.ballPlay)
                        assertNull(scene.yarnPlayPhase)
                        assertEquals(CompanionActivity.OBSERVE, scene.activity)
                    } finally { scene.releasePet() }
                }
            }
            File(context.cacheDir, "room-contact.png").outputStream().use {
                check(contact.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "room-toys.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { sheet.recycle(); contact.recycle() }
    }

    @Test fun interruptionsReleaseTheTargetAndKeepOtherCareActionsAvailable(): Unit = runBlocking {
        CompanionPreferences(context).reducedMotion = false
        withContext(Dispatchers.Main) {
            for (pet in pets) {
                val scene = HomeSceneView(context).apply { reviewSeed = 3 }
                try {
                    scene.loadPet(pet, PetStage.ADULT)
                    val id = pet.name.lowercase()
                    val toy = if (pet == PetType.LUMI) "star_toy" else "ball"
                    val slot = HomeDecorationEntity(id, toy, 2, 1)
                    scene.placements = listOf(slot, HomeDecorationEntity(id, "linen_bed", 1, 2))
                    val play = R.id.companionRoomPlay
                    assertTrue(scene.createAccessibilityNodeInfo().actionList.any { it.id == play })
                    assertFalse(scene.playWithToy("linen_bed"))
                    assertFalse(scene.playWithToy("missing"))
                    assertTrue(scene.performAccessibilityAction(play, null))
                    scene.isEditing = true
                    assertFalse(scene.playWithToy(toy))
                    assertEquals(CompanionActivity.OBSERVE, scene.activity)
                    scene.isEditing = false
                    assertTrue(scene.playWithToy(toy))
                    scene.isTravelling = true
                    assertFalse(scene.playWithToy(toy))
                    scene.isTravelling = false
                    assertTrue(scene.playWithToy(toy))
                    scene.energy = 25
                    scene.advanceScene(50)
                    assertFalse(scene.playWithToy(toy))
                    assertEquals(CompanionActivity.OBSERVE, scene.activity)
                    scene.energy = 80
                    scene.isUnwell = true
                    assertFalse(scene.playWithToy(toy))
                    scene.isUnwell = false
                    assertTrue(scene.playWithToy(toy))
                    scene.placements = emptyList()
                    assertEquals(CompanionActivity.OBSERVE, scene.activity)
                    scene.placements = listOf(slot)
                    scene.previewReducedMotion = true
                    assertFalse(scene.playWithToy(toy))
                    assertFalse(scene.performAccessibilityAction(play, null))
                    assertFalse(scene.createAccessibilityNodeInfo().actionList.any { it.id == play })
                } finally { scene.releasePet() }
            }
        }
    }
}
