package com.pixelpals.app.feature.home

import android.content.ContextWrapper
import android.content.SharedPreferences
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
class AutonomousSignatureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun threeDaysInTheSameSlotTeachOnlyThisPet(): Unit {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("history_test_$name", mode)
        }
        isolated.getSharedPreferences("pixelpals_companion", 0).edit().clear().apply()
        val prefs = CompanionPreferences(isolated)
        val day = LocalDate.now()
        val pet = PetType.CORGI
        fun time(days: Long, hour: Int = 10) = day.plusDays(days).atTime(hour, 10)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun familiar(days: Long, hour: Int = 10, type: PetType = pet): Boolean =
            prefs.signatureContext(type, LearnedPersonality.initial, time(days, hour))?.familiar == true
        repeat(5) { prefs.rememberSignature(pet, time(0)) }
        prefs.rememberSignature(pet, time(1))
        check(!familiar(2))
        prefs.rememberSignature(pet, time(2))
        check(familiar(3) && !familiar(3, 14) && !familiar(3, type = PetType.TELA))
        check(!familiar(18))
    }

    @Test fun compareSpontaneousVisits() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val schedule = prefs.restSchedule
        val report = File(context.cacheDir, "spontaneous.csv")
        report.writeText("pet,stage,dayStartMs,nightStartMs,dayRhythm,nightRhythm,cooldown,manualLearning\n")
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
        val starts = mutableListOf<Int>()
        val baseDay = LocalDate.now().plusDays(stage.ordinal.toLong())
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
                val history = prefs.signatureHistory(pet)
                val original = checkNotNull(room.invitationStatus)
                fun tick() {
                    ticks++
                    room.advanceScene(40)
                }
                fun active() = room.signatureVisit != null || room.treeVisit != null
                fun auto() = room.signatureVisit?.rhythm ?: room.treeVisit?.rhythm
                fun failure() = "$key ticks=$ticks activity=${room.activity} " +
                    "toy=${room.requestedToy} furniture=${room.furniture?.phase} scene=${room.hasWindowFocus()} " +
                    "routine=${room.routine?.current} invitation=${room.initiative?.active} encounter=${room.encounter.active}"
                fun save(name: String) {
                    if (name !in frames) frames[name] = draw(room)
                }
                fun exercise(night: Boolean) {
                    val prefix = if (night) "night" else "day"
                    val hour = if (night) 21 else 14
                    val expected = if (night) SignatureRhythm.GENTLE else SignatureRhythm.LIVELY
                    room.reviewHour = hour
                    start = baseDay.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    room.energy = if (night) 69 else 95
                    room.invitationStatus = original.copy(energy = room.energy,
                        mood = if (night) PetMood.HAPPY else PetMood.EXCITED)
                    val from = ticks
                    while (!active() && ticks - from < 8500) tick()
                    check(auto() == expected) { "Expected $expected, got ${auto()} ${failure()}" }
                    starts += (ticks - from) * 40
                    save("$prefix-start")
                    val contact = ticks
                    while (active() && ticks - contact < 1250) {
                        tick()
                        val signature = room.signatureVisit
                        val tree = room.treeVisit
                        if (signature != null && signature.phase == SignatureVisit.Phase.ACTION) {
                            if (signature.progress >= .31f) save("$prefix-touch")
                            if (signature.progress >= .56f) save("$prefix-peak")
                        }
                        if (tree?.phase == GingerTreeVisit.Phase.LAND_MID && tree.elapsed >= .44f) save("$prefix-touch")
                        if (tree?.phase == GingerTreeVisit.Phase.PERCH && tree.elapsed >= 1.22f) save("$prefix-peak")
                    }
                    check(!active() && "$prefix-peak" in frames) { failure() }
                    save("$prefix-end")
                    check(prefs.signatureHistory(pet) == history)
                    check(prefs.signatureContext(pet, room.personality, room.signatureClock()) == null)
                }
                room.invitationStatus = original.copy(mood = PetMood.HUNGRY, dominantSuggestion = CareAction.FEED)
                repeat(1000) { tick(); check(!active()) }
                exercise(false)
                exercise(true)
                check(room.useSignature()) { "Manual request after return ${failure()}" }
                room.beginCarePresentation()
                check(!active() && prefs.signatureHistory(pet) == history)
                check(room.useSignature())
                var steps = 0
                while (active() && steps++ < 1250) tick()
                check(!active() && prefs.signatureHistory(pet).any { it.day == baseDay.toEpochDay() })
                if (pet == PetType.GINGER || pet == PetType.YUKI || pet == PetType.TELA) {
                    // Let the next outing start on its own, then give a player request priority.
                    start += 3_600_000L
                    room.energy = 95
                    room.invitationStatus = original.copy(energy = 95)
                    val afterManual = prefs.signatureHistory(pet)
                    val from = ticks
                    while (!active() && ticks - from < 8500) tick()
                    check(auto() != null) { failure() }
                    if (stage == PetStage.BABY) {
                        check(room.visitFurniture(room.placements.single { it.decorationId == "oak_shelf" }))
                        check(room.furniture?.invited == true)
                    } else {
                        room.invitationStatus = original.copy(mood = PetMood.HUNGRY, dominantSuggestion = CareAction.FEED)
                        tick()
                    }
                    check(!active() && prefs.signatureHistory(pet) == afterManual)
                }
                room.pause()
            }
            for ((phase, bitmap) in frames) {
                File(context.cacheDir, "auto-$key-$phase.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            check(frames.size == 8)
            report.appendText("$pet,$stage,${starts[0]},${starts[1]},LIVELY,GENTLE,OK,OK\n")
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
