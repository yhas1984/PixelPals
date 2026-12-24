package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.view.ViewGroup.LayoutParams
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.doOnLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Captures the actual mounted Home view with fixed local hours and a reproducible visible time step. */
class HomeAmbienceReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun compareLightingAndMotion() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val report = File(context.cacheDir, "ambience.csv")
        report.writeText("pet,stage,daylight,movement,reduced,edit,nightTheme\n")
        val pets = args.getString("reviewPets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        try {
            prefs.reducedMotion = false
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                for (pet in pets) for (stage in PetStage.entries) capture(scenario, pet, stage, report)
            }
        } finally {
            prefs.reducedMotion = reduced
        }
    }

    private fun capture(scenario: ActivityScenario<CompanionSettingsActivity>, pet: PetType, stage: PetStage, report: File) {
        val laidOut = CountDownLatch(1)
        lateinit var room: HomeSceneView
        scenario.onActivity { activity ->
            room = HomeSceneView(activity).apply {
                reviewSeed = 376
                reviewHour = 14
                pause()
                val lampColumn = if (pet == PetType.GINGER) 1 else 0
                val columns = intArrayOf(0, 1, 3, 3, 4, lampColumn)
                placements = listOf("linen_bed", "ball", "ceramic_bowl", "oak_shelf", "fern", "paper_lamp")
                    .mapIndexed { i, id ->
                        HomeDecorationEntity(pet.name.lowercase(), id, columns[i], if (i < 3) 2 else 0)
                    }
            }
            room.doOnLayout { laidOut.countDown() }
            activity.setContentView(room, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        val frames = linkedMapOf<String, Bitmap>()
        val key = "$pet-$stage"
        try {
            runBlocking { withContext(Dispatchers.Main) { room.loadPet(pet, stage) } }
            check(laidOut.await(5, TimeUnit.SECONDS)) { "$key missing first layout" }
            scenario.onActivity {
                check(room.isShown && room.width > 0 && room.isPetLoaded) {
                    "$key shown=${room.isShown} width=${room.width} loaded=${room.isPetLoaded}"
                }
                room.resume()
                for (hour in listOf(7, 14, 19, 22)) {
                    room.reviewHour = hour
                    frames[hour.toString()] = draw(room)
                }
                check(!frames.getValue("7").sameAs(frames.getValue("14"))) { "$key dawn" }
                check(!frames.getValue("19").sameAs(frames.getValue("14"))) { "$key sunset" }
                check(!frames.getValue("19").sameAs(frames.getValue("22"))) { "$key night" }
                room.previewReducedMotion = true
                val still = sky(room)
                room.previewReducedMotion = false
                val start = sky(room)
                repeat(16) { room.advanceScene(100) }
                val next = sky(room)
                check(!start.sameAs(next)) { "$key missing ambience" }
                frames["later"] = draw(room)
                room.previewReducedMotion = true
                check(still.sameAs(sky(room))) { "$key reduced motion moved" }
                frames["still"] = draw(room)
                room.isEditing = true
                val editing = sky(room)
                room.previewReducedMotion = false
                check(editing.sameAs(sky(room))) { "$key editor moved" }
                room.isEditing = false
                room.environment = HomeEnvironment.GARDEN
                room.reviewHour = 14
                frames["garden"] = draw(room)
                room.environment = HomeEnvironment.NIGHT
                frames["moon"] = draw(room)
                room.reviewHour = 22
                check(frames.getValue("moon").sameAs(draw(room))) { "$key fixed night changed with clock" }
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "ambient-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            report.appendText("$pet,$stage,OK,OK,OK,OK,OK\n")
        } finally {
            frames.values.forEach(Bitmap::recycle)
            scenario.onActivity { room.releasePet() }
        }
    }

    private fun sky(room: HomeSceneView): Bitmap = draw(room, if (room.pet == PetType.PATITO) 380 else 240)

    private fun draw(room: HomeSceneView, height: Int = 760): Bitmap {
        val bitmap = Bitmap.createBitmap(800, height * 4 / 5, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(800f / room.width, 608f / room.height)
        room.draw(canvas)
        return bitmap
    }
}
