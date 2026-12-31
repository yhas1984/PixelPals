package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class LumiTreeRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val record = collection || context.packageName == "com.pixelpals.app.backupqalumiarbol"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("lumi", id, i % 2 * 4, i / 2) }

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
                    if (collection) TrialAppearance.show(PetLook.DAWN, false, 60_000L)
                    scene.loadPet(PetType.LUMI, stage)
                    for (look in listOf(false, true)) {
                        check(scene.switchAstral(look) { true })
                        check((scene.astralArt != null) == look)
                        if (collection && look) check(scene.astralArt?.look == PetLook.DAWN)
                        exercise(scene, image, count, "$stage-$count-$look")
                    }
                } finally {
                    if (collection) TrialAppearance.show(null, false, 0L)
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    private fun exercise(scene: HomeSceneView, image: Bitmap, count: Int, key: String) {
        val canvas = Canvas(image)
        scene.draw(canvas)
        val spot = scene.signatureSpot
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0L, 50L, action, spot.x, spot.floor - .27f * spot.width, 0)
            try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
        }
        val visit = checkNotNull(scene.signatureVisit) { "Tree tap lost $key" }
        val tree = checkNotNull(visit.tree)
        val milestones = listOf(.19f, .28f, .37f, .47f, .59f, .64f, .70f, .97f)
        var care = 0
        scene.onPet = { care++ }
        var sample = 0
        for (tick in 0..900) {
            if (scene.signatureVisit == null) break
            scene.advanceScene(40)
            if (sample >= milestones.size || visit.progress < milestones[sample]) continue
            scene.draw(canvas)
            when (sample) {
                0 -> check(tree.light == 0f && !tree.catchStar())
                1 -> {
                    check(tree.touching && tree.reach == 1f && tree.light > 0f)
                    check(kotlin.math.hypot(tree.orbX - tree.tipX, tree.orbY - tree.tipY) < 1f) {
                        "$key orb ${tree.orbX},${tree.orbY} tip ${tree.tipX},${tree.tipY}"
                    }
                }
                3 -> check(!tree.offering && tree.starSize > .9f)
                4 -> {
                    check(tree.offering)
                    fun send(action: Int, ms: Long, dx: Float = 0f) {
                        val tap = MotionEvent.obtain(100L, 100L + ms, action, tree.starX + dx, tree.starY, 0)
                        try { scene.dispatchTouchEvent(tap) } finally { tap.recycle() }
                    }
                    send(MotionEvent.ACTION_DOWN, 0)
                    send(MotionEvent.ACTION_MOVE, 25, 30f)
                    send(MotionEvent.ACTION_UP, 60)
                    send(MotionEvent.ACTION_DOWN, 0)
                    send(MotionEvent.ACTION_UP, 1500)
                    check(tree.offering && scene.signatureVisit === visit && care == 0)
                    when (count) {
                        1 -> {
                            send(MotionEvent.ACTION_DOWN, 0)
                            send(MotionEvent.ACTION_UP, 60)
                        }
                        6 -> check(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                    }
                    check(tree.answered == (count != 2) && scene.signatureVisit === visit && care == 0)
                }
                5 -> if (tree.answered) {
                    check(tree.frame == 26 && tree.lift > 0f && !tree.catchStar())
                    check(kotlin.math.hypot(tree.starX - tree.pawX, tree.starY - tree.pawY) < 2f)
                }
                7 -> check(!tree.offering && tree.starSize == 0f && tree.light == 0f)
            }
            if (record && (!collection || key.endsWith("-true"))) File(context.cacheDir, "lumi-$key-$sample.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            sample++
        }
        check(sample == milestones.size && visit.phase == SignatureVisit.Phase.DONE) { key }
        check(visit.objectX == spot.x && visit.offsetX == 0f)
    }
}
