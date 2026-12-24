package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneOrigin
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import java.time.LocalDate
import java.time.ZoneId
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
class FurnitureMemoryRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun rememberAcrossGrowth() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val schedule = prefs.restSchedule
        val report = File(context.cacheDir, "memory.csv")
        report.writeText("pet,stage,days,feeling,childhood,autonomous,interruption,shelf,bed,preference\n")
        val pets = args.getString("reviewPets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        try {
            prefs.reducedMotion = false
            prefs.restSchedule = schedule.copy(enabled = false, followDoNotDisturb = false)
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                for (pet in pets) {
                    val store = context.getSharedPreferences("pixelpals_companion", 0)
                    val editor = store.edit()
                    store.all.keys.filter { it.startsWith("room_memory_${pet.name}_") }.forEach { editor.remove(it) }
                    editor.remove("signature_days_${pet.name}").remove("signature_last_${pet.name}").apply()
                    capture(scenario, pet, PetStage.BABY, report)
                    capture(scenario, pet, PetStage.ADULT, report)
                }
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
                    HomeDecorationEntity(pet.name.lowercase(), "ball", 1, 2),
                    HomeDecorationEntity(pet.name.lowercase(), "ceramic_bowl", 4, 2),
                    HomeDecorationEntity(pet.name.lowercase(), "fern", 4, 0),
                )
            }
            room.doOnLayout { laidOut.countDown() }
            activity.setContentView(room, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        val frames = linkedMapOf<String, Bitmap>()
        var ticks = 0
        val prefs = CompanionPreferences(context)
        val store = context.getSharedPreferences("pixelpals_companion", 0)
        val tones = CompanionEmotion.entries
        val initial = tones[pet.ordinal % tones.size]
        val target = if (stage == PetStage.BABY) initial else tones[(pet.ordinal + 1) % tones.size]
        val baseDay = LocalDate.now().minusDays(if (stage == PetStage.BABY) 9L else 5L)
        var start = baseDay.atTime(14, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val key = "$pet-$stage"
        try {
            runBlocking { withContext(Dispatchers.Main) { room.loadPet(pet, stage) } }
            check(laidOut.await(5, TimeUnit.SECONDS)) { "$key missing first layout" }
            // Layout may finish before the launcher hands focus back. Never advance an unfocused room.
            val deadline = android.os.SystemClock.elapsedRealtime() + 10_000L
            var focused = false
            while (!focused && android.os.SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { focused = room.hasWindowFocus() && room.isShown }
                if (!focused) android.os.SystemClock.sleep(50L)
            }
            check(focused) { "$key missing window focus" }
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
                room.temperatureReader = { 25f }
                room.resume()
                room.home = CompanionHomeEntity(pet.name.lowercase())
                room.setMemoryHistory(pet, emptyList())
                room.signatureClock = { start + ticks * 40L }
                room.energy = 86
                room.invitationStatus = checkNotNull(room.invitationStatus).copy(energy = 86)
                val before = if (stage == PetStage.BABY) 0 else 3
                fun recall() = CompanionPreferences(context).furnitureMemory(pet, FurnitureMemory.SIGNATURE, room.signatureClock())
                fun tick() {
                    ticks++
                    room.advanceScene(40)
                }
                fun active() = room.signatureVisit != null || room.treeVisit != null
                fun visit(frame: String?, spontaneous: Boolean = false) {
                    val memory = recall()
                    val from = ticks
                    if (spontaneous) {
                        while (!active() && ticks - from < 8500) tick()
                        check((room.signatureVisit?.rhythm ?: room.treeVisit?.rhythm) != null) { "$key automatic" }
                    } else check(room.useSignature()) { "$key request $frame" }
                    check((room.signatureVisit?.memory ?: room.treeVisit?.memory) == memory) { "$key recall" }
                    val startTick = ticks
                    while (active() && ticks - startTick < 1250) {
                        tick()
                        val tree = room.treeVisit
                        val peak = (room.signatureVisit?.progress ?: 0f) >= .55f ||
                            tree?.phase == GingerTreeVisit.Phase.PERCH && tree.elapsed >= 1.15f
                        if (peak && frame != null && frame !in frames) frames[frame] = draw(room)
                    }
                    check(!active() && (frame == null || frame in frames)) { "$key missing $frame" }
                    if (spontaneous) check(recall() == memory)
                }
                val shelf = room.placements.single { it.decorationId == "oak_shelf" }
                val bed = room.placements.single { it.decorationId == "linen_bed" }
                fun furniture(item: HomeDecorationEntity, frame: String? = null) {
                    check(room.visitFurniture(item)) { "$key ${item.decorationId}" }
                    val from = ticks
                    while (room.furniture != null && ticks - from < 1250) {
                        tick()
                        val trip = room.furniture ?: break
                        val peak = trip.phase == FurnitureVisit.Phase.NAP && trip.seconds > 1.1f ||
                            trip.phase == FurnitureVisit.Phase.PEEK && trip.pose.progress > .51f
                        if (peak && frame != null && frame !in frames) {
                            check(trip.memory.known)
                            frames[frame] = draw(room)
                        }
                    }
                    check(room.furniture == null)
                }
                check(recall().days == before) { "$key prior state ${recall()}" }
                if (before == 3) check(recall().childhood == initial)
                check(room.useSignature())
                room.beginCarePresentation()
                check(!active() && recall().days == before)
                repeat(3) { day ->
                    start = baseDay.plusDays(day.toLong()).atTime(14, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val event = EmotionalState(pet, target, CareSceneOrigin.ROOM, .9f, room.signatureClock(), java.util.UUID.randomUUID().toString())
                    val editor = store.edit()
                    check(prefs.emotions(pet).record(event, editor))
                    editor.apply()
                    visit(when(day) { 0 -> "first"; 1 -> "again"; else -> null })
                    check(recall().days == before + day + 1) { "$key day=$day ${recall()}" }
                    check(prefs.emotions(pet).snapshot(room.signatureClock()) == event)
                    furniture(shelf)
                }
                val memory = recall()
                check(memory.favorite && memory.childhood == initial && memory.feeling == target) { "$key $memory" }
                visit("favorite")
                check(recall() == memory)
                start += 3_600_000L
                visit("auto", spontaneous = true)
                furniture(shelf, "shelf")
                furniture(bed)
                furniture(bed, "bed")
                val now = room.signatureClock()
                check(recall() == memory)
                check(prefs.furnitureMemory(pet, "oak_shelf", now).days == before + 3)
                check(prefs.furnitureMemory(pet, "linen_bed", now).days == stage.ordinal + 1)
                check(prefs.familiarFurniture(pet) == bed.decorationId)
                check(prefs.preferredFurniture(pet, listOf(bed.decorationId, shelf.decorationId), now) == shelf.decorationId)
                check(prefs.preferredFurniture(pet, listOf(bed.decorationId), now) == bed.decorationId)
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "memory-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            check(frames.size == 6)
            report.appendText("$pet,$stage,${3 + 3 * stage.ordinal},$target,$initial,OK,OK,OK,OK,OK\n")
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
