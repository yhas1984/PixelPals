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
import org.junit.Assume.assumeTrue
import org.junit.Test

class GingerClimbReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun compareSupports() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        for (stage in PetStage.entries) capture(stage)
    }
    private fun capture(stage: PetStage) = runBlocking {
        val frames = linkedMapOf<String, Bitmap>()
        withContext(Dispatchers.Main) {
            val view = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 17
                reviewHour = 14
                placements = listOf("linen_bed", "ball", "ceramic_bowl", "oak_shelf").mapIndexed { i, id ->
                    HomeDecorationEntity("ginger", id, i, if (i == 3) 0 else 2)
                }
            }
            try {
                view.loadPet(PetType.GINGER, stage)
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val touch = MotionEvent.obtain(0, 40, action, 134f, 290f, 0)
                    try { view.onTouchEvent(touch) } finally { touch.recycle() }
                }
                val visit = checkNotNull(view.treeVisit)
                view.exploreTree()
                check(view.treeVisit === visit)
                repeat(620) {
                    val name = when {
                        visit.phase == GingerTreeVisit.Phase.LAND_MID && visit.elapsed >= .44f -> "POMPOM"
                        visit.phase == GingerTreeVisit.Phase.PERCH && visit.elapsed >= 1.22f -> "GROOM"
                        else -> visit.phase.name
                    }
                    val at = when (visit.phase) {
                        GingerTreeVisit.Phase.DESCEND -> .57f
                        GingerTreeVisit.Phase.ASCEND_LOW -> .41f
                        else -> if (visit.isAirborne) .29f else .18f
                    }
                    if (visit.elapsed >= at && name !in frames) {
                        val image = Bitmap.createBitmap(800, 608, Bitmap.Config.ARGB_8888)
                        view.draw(Canvas(image).apply { scale(.8f, .8f) })
                        frames[name] = image
                    }
                    if (visit.phase != GingerTreeVisit.Phase.DONE) view.advanceScene(32)
                }
                check(view.treeVisit == null && visit.phase == GingerTreeVisit.Phase.DONE)
                check(frames.size == 17)
                view.exploreTree()
                check(view.treeVisit != null)
                view.isEditing = true
                check(view.treeVisit == null)
                view.isEditing = false
                view.energy = 20
                view.exploreTree()
                check(view.treeVisit == null)
            } finally { view.releasePet() }
        }
        for ((key, image) in frames) {
            File(context.cacheDir, "tree-$stage-$key.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            image.recycle()
        }
    }
}
