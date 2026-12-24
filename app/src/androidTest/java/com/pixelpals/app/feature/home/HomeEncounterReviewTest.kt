package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.view.MotionEvent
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
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Captures the actual mounted Home view with fixed local hours and a reproducible visible time step. */
class HomeEncounterReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun compareEncounters() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val schedule = prefs.restSchedule
        val report = File(context.cacheDir, "encounters.csv")
        report.writeText("pet,stage,approach,response,settle,reduced,touch,autonomousTicks\n")
        val pets = args.getString("reviewPets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        try {
            prefs.reducedMotion = false
            prefs.restSchedule = schedule.copy(enabled = false, followDoNotDisturb = false)
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                for (pet in pets) for (stage in PetStage.entries) capture(scenario, pet, stage, report)
            }
        } finally {
            prefs.reducedMotion = reduced
            prefs.restSchedule = schedule
        }
    }

    private fun capture(scenario: ActivityScenario<CompanionSettingsActivity>, pet: PetType, stage: PetStage, report: File) {
        val laidOut = CountDownLatch(1)
        lateinit var room: HomeSceneView
        scenario.onActivity { activity ->
            room = HomeSceneView(activity).apply {
                reviewSeed = 376
                onInvitation = {}
                invitationStatus = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
                    PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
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
        var ticks = 0
        val key = "$pet-$stage"
        try {
            runBlocking { withContext(Dispatchers.Main) { room.loadPet(pet, stage) } }
            check(laidOut.await(5, TimeUnit.SECONDS)) { "$key missing first layout" }
            scenario.onActivity {
                check(room.isShown && room.width > 0 && room.isPetLoaded) {
                    "$key shown=${room.isShown} width=${room.width} loaded=${room.isPetLoaded}"
                }
                // Invitations expire on elapsed time. Advance this clock with the simulated frames.
                room.elapsedRealtime = { 100_000L + ticks * 100L }
                if (room.initiative != null) {
                    room.initiative = CompanionInitiative(pet, InvitationMemory(), room.elapsedRealtime, { 14 })
                    room.signals = CompanionSignals(pet, stage, SignalHistory(), room.elapsedRealtime)
                }
                room.resume()
                room.temperatureReader = { 25f }
                room.previewReducedMotion = true
                room.requestMotionReview(CompanionIntent.OBSERVE)
                room.encounter.elapse(15f)
                room.advanceScene(16)
                check(!room.encounter.active) { "$key reduced motion" }
                room.previewReducedMotion = false
                room.requestMotionReview(CompanionIntent.OBSERVE)
                frames["start"] = draw(room)
                room.advanceScene(16)
                val cue = room.encounter
                check(cue.active) { "$key focus=${room.hasWindowFocus()} activity=${room.activity}" }
                for ((name, threshold) in listOf("near" to .32f, "react" to .55f, "away" to .78f, "end" to 1f)) {
                    var steps = 0
                    while (cue.active && cue.progress < threshold && steps++ < 90) room.advanceScene(40)
                    check(cue.progress >= threshold) { "$key stopped at ${cue.progress} during $name" }
                    frames[name] = draw(room)
                    if (name == "react") check(cue.clip != null || cue.frame != null)
                }
                check(!cue.active && !cue.ready)
                check(!frames.getValue("react").sameAs(frames.getValue("start")))
                cue.elapse(60f)
                room.requestMotionReview(CompanionIntent.OBSERVE)
                room.advanceScene(16)
                check(cue.active) { "$key next encounter" }
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL)) {
                    val touch = MotionEvent.obtain(0, 0, action, 10f, 10f, 0)
                    try { room.onTouchEvent(touch) } finally { touch.recycle() }
                    check(!cue.active && !cue.ready) { "$key touch" }
                }
                for (theme in listOf(HomeEnvironment.GARDEN, HomeEnvironment.NIGHT)) {
                    room.environment = theme
                    cue.elapse(60f)
                    room.requestMotionReview(CompanionIntent.OBSERVE)
                    room.advanceScene(16)
                    check(cue.active) { "$key $theme" }
                    repeat(50) { if (cue.progress < .55f) room.advanceScene(40) }
                    check(cue.active && cue.progress >= .55f)
                    frames[theme.name.lowercase()] = draw(room)
                }
                room.energy = 35
                room.advanceScene(16)
                check(!cue.active) { "$key low energy" }
                room.energy = 75
                room.environment = HomeEnvironment.COZY
                // Keep the seeded selector but let the normal visible clock and route choose the next pause.
                room.reviewSeed = null
                while (!cue.active && ticks < 2400) {
                    room.advanceScene(100)
                    ticks++
                }
                check(cue.active) { "$key missing spontaneous encounter, last activity=${room.activity}, clip=${room.expressionClip}, invite=${room.initiative?.active}, reaction=${room.reactions?.active}" }
                room.isEditing = true
                check(!cue.active) { "$key edit" }
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "encounter-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            report.appendText("$pet,$stage,OK,OK,OK,OK,OK,$ticks\n")
        } finally {
            frames.values.forEach(Bitmap::recycle)
            scenario.onActivity { room.releasePet() }
        }
    }

    private fun draw(room: HomeSceneView, height: Int = 760): Bitmap {
        val bitmap = Bitmap.createBitmap(800, height * 4 / 5, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(800f / room.width, 608f / room.height)
        room.draw(canvas)
        return bitmap
    }
}
