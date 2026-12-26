package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class CorgiBoneRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val record = context.packageName == "com.pixelpals.app.backupqabone2"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("corgi", id, i % 2 * 4, i / 2) }

    @Test fun bothOutfitsCanOfferAndRecoverEvenInTheLastCorner() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (count in listOf(1, 2, 6)) {
                val isolated = IsolatedHomeContext(context)
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = if (count == 1) 21 else 14
                    placements = edges.take(count)
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                try {
                    scene.loadPet(PetType.CORGI, stage)
                    for (look in listOf(false, true)) {
                        check(scene.switchExplorer(look) { true })
                        check((scene.explorerPortrait != null) == look)
                        exercise(scene, image, "$stage-$count-$look")
                    }
                } finally {
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    private fun exercise(scene: HomeSceneView, image: Bitmap, key: String) {
        val canvas = Canvas(image)
        scene.draw(canvas)
        val spot = scene.signatureSpot
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0L, 50L, action, spot.x, spot.floor - .27f * spot.width, 0)
            try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
        }
        val visit = checkNotNull(scene.signatureVisit) { "Bone tap lost $key" }
        val bone = checkNotNull(visit.bone)
        val milestones = listOf(.08f, .14f, .36f, .51f, .54f, .91f, .94f)
        var care = 0
        scene.onPet = { care++ }
        var sample = 0
        for (tick in 0..900) {
            if (scene.signatureVisit == null) break
            scene.advanceScene(40)
            if (sample >= milestones.size || visit.progress < milestones[sample]) continue
            scene.draw(canvas)
            when (sample) {
                0, 6 -> check(bone.frame == CorgiBonePlay.NOSE && !bone.held)
                1, 5 -> {
                    check(bone.frame == CorgiBonePlay.NOSE)
                    check(kotlin.math.abs(bone.mouthX - spot.x) < 8f) { "$key ${bone.mouthX}" }
                    check(kotlin.math.abs(bone.mouthY - CorgiBonePlay.slotY(spot)) < 9f) { "$key ${bone.mouthY}" }
                }
                2 -> check(bone.held && bone.frame in 10..13)
                3 -> {
                    check(bone.offering && bone.frame == 22)
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val tap = MotionEvent.obtain(100L, 160L, action, bone.mouthX, bone.mouthY, 0)
                        try { scene.dispatchTouchEvent(tap) } finally { tap.recycle() }
                    }
                    check(bone.answered && scene.signatureVisit === visit && care == 0)
                }
                4 -> check(bone.tug > .8f && bone.held)
            }
            if (record) File(context.cacheDir, "bone-$key-$sample.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            sample++
        }
        check(sample == milestones.size && visit.phase == SignatureVisit.Phase.DONE) { key }
        check(visit.objectX == spot.x && visit.offsetX == 0f)
    }
}
