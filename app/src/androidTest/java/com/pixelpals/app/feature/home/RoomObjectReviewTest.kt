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
class RoomObjectReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun playWithPlacedObjects() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val schedule = prefs.restSchedule
        val report = File(context.cacheDir, "objects.csv")
        report.writeText("pet,stage,other,starter,preference,interruptions,plant,lamp,autonomous\n")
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
        val extraId = when (pet) {
            PetType.LUMI, PetType.CORGI, PetType.MENTA, PetType.YUKI -> "yarn"
            PetType.MOKI, PetType.ANGEL, PetType.GINGER, PetType.TARO -> "star_toy"
            else -> "pinwheel"
        }
        val laidOut = CountDownLatch(1)
        lateinit var room: HomeSceneView
        scenario.onActivity { activity ->
            room = HomeSceneView(activity).apply {
                onInvitation = {}
                invitationStatus = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
                    PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                reviewHour = 14
                pause()
                val lampColumn = if (pet == PetType.GINGER) 1 else 0
                val columns = intArrayOf(0, 1, 4, 3, 4, lampColumn, 3)
                placements = listOf("linen_bed", "ball", "ceramic_bowl", "oak_shelf", "fern", "paper_lamp", extraId)
                    .mapIndexed { i, id ->
                        HomeDecorationEntity(pet.name.lowercase(), id, columns[i], if (i < 3 || i == 6) 2 else 0)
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
                val starter = layout.first { it.decorationId == "ball" }
                val extra = layout.first { it.decorationId == extraId }
                room.onObject = { check(room.playWithToy(it.id)) { "$key declined ${it.id}" } }
                fun tick() {
                    ticks++
                    room.advanceScene(40)
                }
                fun waitFor(label: String, limit: Int = 550, condition: () -> Boolean) {
                    var count = 0
                    while (!condition() && count++ < limit) tick()
                    check(condition()) { "$key $label activity=${room.activity} requested=${room.requestedToy} progress=${room.objectPlay?.pose?.progress}" }
                }
                fun completePlay() = waitFor("settle") { room.requestedToy == null }
                frames["start"] = draw(room)
                tap(room, starter)
                check(room.requestedToy == starter) { "$key missed starter" }
                repeat(6) { tick() }
                frames["near"] = draw(room)
                waitFor("contact") {
                    when (pet) {
                        PetType.CORGI -> (room.ballPlay?.seconds ?: 0f) >= .31f
                        PetType.GINGER -> room.yarnPlayPhase == GingerYarnPlay.Phase.LAND_HIT
                        PetType.LUMI -> room.activity == CompanionActivity.PLAY
                        else -> (room.objectPlay?.pose?.progress ?: 0f) >= .56f
                    }
                }
                if (pet == PetType.LUMI) repeat(12) { tick() }
                frames["react"] = draw(room)
                if (pet == PetType.LUMI) check(room.star != null)
                repeat(9) { tick() }
                frames["away"] = draw(room)
                completePlay()
                frames["end"] = draw(room)
                room.requestMotionReview(CompanionIntent.OBSERVE)
                check(room.playWithToy(extraId))
                repeat(5) { tick() }
                check(room.playWithToy(extraId))
                waitFor("second toy") { (room.objectPlay?.pose?.progress ?: 0f) >= .59f }
                val contact = requireNotNull(room.objectPlay)
                if (pet == PetType.TELA) check(contact.pose.y <= contact.ground - 172f)
                else {
                    check(kotlin.math.abs(contact.pose.y - contact.ground) < 3f) { "$key wrong row" }
                    check(contact.pose.x < contact.center && contact.pose.x > contact.center - 220f) { "$key wrong side ${contact.pose.x}" }
                }
                frames["other"] = draw(room)
                completePlay()
                room.requestMotionReview(CompanionIntent.OBSERVE)
                check(room.playWithToy(extraId))
                completePlay()
                check(CompanionPreferences(context).learnedRoomToy(pet) == extraId)
                check(room.home === home && room.placements == layout)
                room.requestMotionReview(CompanionIntent.OBSERVE)
                check(room.playWithToy(extraId))
                room.placements = layout - extra
                check(room.requestedToy == null && room.objectPlay == null)
                room.placements = layout
                room.previewReducedMotion = true
                check(!room.playWithToy(extraId))
                room.previewReducedMotion = false
                check(room.playWithToy(extraId))
                room.isEditing = true
                check(room.objectPlay == null)
                room.isEditing = false
                room.requestMotionReview(CompanionIntent.OBSERVE)
                room.reviewSeed = null
                check(room.pointToDecoration("fern")) { "$key fern request" }
                waitFor("fern") { room.inspected?.decorationId == "fern" || room.routine?.current == RoutineStep.INSPECT }
                repeat(11) { tick() }
                frames["plant"] = draw(room)
                room.isEditing = true
                room.isEditing = false
                room.requestMotionReview(CompanionIntent.OBSERVE)
                check(room.pointToDecoration("paper_lamp")) { "$key lamp request" }
                waitFor("lamp") { room.inspected?.decorationId == "paper_lamp" || room.routine?.current == RoutineStep.INSPECT }
                repeat(10) { tick() }
                frames["lamp"] = draw(room)
                waitFor("autonomous play", 4500) { room.requestedToy != null }
                check(room.requestedToy == extra) { "$key ignored preference ${room.requestedToy}" }
                room.beginCarePresentation()
                check(room.requestedToy == null && room.objectPlay == null)
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "object-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            report.appendText("$pet,$stage,$extraId,OK,OK,OK,OK,OK,OK\n")
        } finally {
            frames.values.forEach(Bitmap::recycle)
            scenario.onActivity { room.releasePet() }
        }
    }

    private fun tap(room: HomeSceneView, item: HomeDecorationEntity) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0, 0, action, room.width * HomeGrid.centerX(item.column) / 1000f,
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
