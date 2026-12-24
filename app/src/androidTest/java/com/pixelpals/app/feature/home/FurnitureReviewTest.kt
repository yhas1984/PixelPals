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
import com.pixelpals.app.database.CompanionHomeEntity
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
class FurnitureReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun compareFurnitureVisits() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val schedule = prefs.restSchedule
        val report = File(context.cacheDir, "furniture.csv")
        report.writeText("pet,stage,shortTap,nap,peek,interruptions,autonomous\n")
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
                onInvitation = {}
                invitationStatus = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
                    PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                reviewHour = 14
                pause()
                placements = listOf(
                    HomeDecorationEntity(pet.name.lowercase(), "linen_bed", 0, 2),
                    HomeDecorationEntity(pet.name.lowercase(), "oak_shelf", 3, 0),
                    HomeDecorationEntity(pet.name.lowercase(), "ceramic_bowl", 4, 2),
                    HomeDecorationEntity(pet.name.lowercase(), "fern", 4, 0),
                )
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
                room.elapsedRealtime = { 100_000L + ticks * 40L }
                if (room.initiative != null) {
                    room.initiative = CompanionInitiative(pet, InvitationMemory(), room.elapsedRealtime, { 14 })
                    room.signals = CompanionSignals(pet, stage, SignalHistory(), room.elapsedRealtime)
                }
                room.reviewSeed = 376
                room.temperatureReader = { 25f }
                room.resume()
                room.home = CompanionHomeEntity(pet.name.lowercase())
                room.setMemoryHistory(pet, emptyList())
                val home = room.home
                val layout = room.placements
                val bed = layout.single { it.decorationId == "linen_bed" }
                val shelf = layout.single { it.decorationId == "oak_shelf" }
                var taps = 0
                room.onObject = { taps++ }
                fun tick() {
                    ticks++
                    room.advanceScene(40)
                }
                fun waitFor(label: String, limit: Int = 550, condition: () -> Boolean) {
                    var count = 0
                    while (!condition() && count++ < limit) tick()
                    check(condition()) { "$key $label activity=${room.activity} phase=${room.furniture?.phase}" }
                }
                tap(room, bed, false)
                tap(room, shelf, false)
                check(taps == 2 && room.furniture == null) { "$key short taps $taps" }
                frames["start"] = draw(room)
                tap(room, bed, true)
                check(room.furniture?.item == bed) { "$key bed" }
                waitFor("settling") { room.furniture?.phase == FurnitureVisit.Phase.SETTLE }
                frames["arrive"] = draw(room)
                waitFor("rest") { room.furniture?.phase == FurnitureVisit.Phase.NAP }
                repeat(58) { tick() }
                check(room.activity == CompanionActivity.REST)
                frames["nap"] = draw(room)
                waitFor("wake") { room.furniture?.phase == FurnitureVisit.Phase.WAKE }
                repeat(8) { tick() }
                frames["wake"] = draw(room)
                waitFor("leave") { room.furniture == null }
                check(room.activity == CompanionActivity.OBSERVE)
                tap(room, shelf, true)
                check(room.furniture?.item == shelf) { "$key shelf" }
                waitFor("shelter") { room.furniture?.phase == FurnitureVisit.Phase.PEEK }
                frames["hide"] = draw(room)
                waitFor("peek") { (room.furniture?.pose?.progress ?: 0f) > .53f }
                frames["peek"] = draw(room)
                waitFor("finish") { room.furniture == null }
                frames["end"] = draw(room)
                check(taps == 2 && room.home === home && room.placements == layout)
                check(CompanionPreferences(context).familiarFurniture(pet) == shelf.decorationId)
                check(room.visitFurniture(bed))
                room.placements = layout - bed
                check(room.furniture == null)
                room.placements = layout
                room.previewReducedMotion = true
                check(!room.visitFurniture(bed))
                room.previewReducedMotion = false
                check(room.visitFurniture(shelf))
                room.isEditing = true
                check(room.furniture == null)
                room.isEditing = false
                room.reviewSeed = null
                waitFor("autonomous visit", 5500) { room.furniture != null }
                check(room.furniture?.item == shelf && room.furniture?.invited == false) { "$key favorite" }
                room.beginCarePresentation()
                check(room.furniture == null)
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "furniture-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            report.appendText("$pet,$stage,OK,OK,OK,OK,OK\n")
        } finally {
            frames.values.forEach(Bitmap::recycle)
            scenario.onActivity { room.releasePet() }
        }
    }

    private fun tap(room: HomeSceneView, item: HomeDecorationEntity, hold: Boolean) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0, if (hold && action == MotionEvent.ACTION_UP) 2500L else 0L, action, room.width * HomeGrid.centerX(item.column) / 1000f,
                room.height * HomeGrid.centerY(item.row) / 760f, 0)
            try { room.onTouchEvent(touch) } finally { touch.recycle() }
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
