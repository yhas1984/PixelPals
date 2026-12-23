package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionContinuitySoakTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)

    /** Run twice with -e ritualProcess write then read. Default suite exercises a fresh reader. */
    @Test fun answeredRitualSurvivesReopening() {
        val mode = InstrumentationRegistry.getArguments().getString("ritualProcess") ?: "both"
        require(mode in setOf("write", "read", "both"))
        val name = "test-companion-soak"
        val store = context.baseContext.getSharedPreferences(name, Context.MODE_PRIVATE)
        val day = LocalDate.of(2026, 9, 15)
        try {
            if (mode != "read") assertTrue(store.edit().clear().putInt("writer", Process.myPid()).commit())
            if (mode == "read") {
                assertTrue(store.contains("writer"))
                assertNotEquals(Process.myPid(), store.getInt("writer", -1))
            }
            for ((pet, hour, action) in listOf(Triple(PetType.CORGI, 17, CareSceneAction.PLAY),
                Triple(PetType.GINGER, 13, CareSceneAction.PET), Triple(PetType.LUMI, 22, CareSceneAction.REST),
                Triple(PetType.MOKI, 11, CareSceneAction.PLAY), Triple(PetType.TARO, 9, CareSceneAction.PLAY),
                Triple(PetType.PATITO, 16, CareSceneAction.PLAY), Triple(PetType.BLOOP, 12, CareSceneAction.PLAY),
                Triple(PetType.ANGEL, 10, CareSceneAction.PLAY), Triple(PetType.DIABLILLO, 18, CareSceneAction.PLAY),
                Triple(PetType.YUKI, 8, CareSceneAction.PLAY), Triple(PetType.MENTA, 14, CareSceneAction.PLAY),
                Triple(PetType.TELA, 16, CareSceneAction.PLAY))) {
                val now = day.atTime(hour, 10).toInstant(ZoneOffset.UTC).toEpochMilli()
                fun habits() = SharedHabits(store, pet) { ZoneOffset.UTC }
                if (mode != "read") {
                    val writer = habits()
                    for (ago in 3 downTo 1) {
                        val edit = store.edit()
                        writer.record(action, now - ago * 86_400_000L, edit)
                        assertTrue(edit.commit())
                    }
                    assertTrue(writer.present(requireNotNull(writer.current(now)), now) { true })
                    val edit = store.edit()
                    writer.record(action, now + 5000, edit)
                    assertTrue(edit.commit())
                }
                if (mode != "write") {
                    val reader = habits()
                    val learned = requireNotNull(reader.current(now))
                    assertEquals(4, learned.days)
                    assertEquals(now + 5000, reader.lastResponse())
                    assertFalse(reader.present(learned, now + 6000) { true })
                    val tomorrow = now + 86_400_000L
                    assertTrue(reader.present(requireNotNull(reader.current(tomorrow)), tomorrow) { true })
                }
            }
        } finally {
            if (mode != "write") context.baseContext.deleteSharedPreferences(name)
        }
    }

    /** Alternate the two rendering paths. Use a separate tile so desktop clipping is real. */
    @Test fun alternatingRestDoesNotBlockWaking(): Unit = verifyRestCycles(pets, "companion-rest.png")

    @Test fun secondGroupWakesAfterRepeatedRest(): Unit = verifyRestCycles(
        listOf(PetType.MOKI, PetType.TARO, PetType.PATITO), "second-rest.png")

    @Test fun flyingCompanionsWakeAfterRepeatedRest(): Unit = verifyRestCycles(
        listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO), "flyer-rest.png")

    @Test fun fourthGroupWakesAfterRepeatedRest(): Unit = verifyRestCycles(
        listOf(PetType.YUKI, PetType.MENTA, PetType.TELA), "fourth-rest.png")

    private fun verifyRestCycles(group: List<PetType>, outputName: String): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1280, 960, Bitmap.Config.ARGB_8888)
        val tile = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val output = Canvas(sheet)
        val canvas = Canvas(tile)
        try {
            val prefs = CompanionPreferences(context)
            for ((stageIndex, stage) in PetStage.entries.withIndex()) {
                for ((petIndex, pet) in group.withIndex()) {
                    val home = withContext(Dispatchers.Main) { HomeSceneView(context) }
                    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
                    val desktop = ScheduledPetSleep(context, pet, scope, stage)
                    try {
                        withContext(Dispatchers.Main) {
                            home.enterRestPreview()
                            home.loadPet(pet, stage)
                            val art = HomeLocomotion.load(context, pet, stage)
                            ScheduledPetSleep::class.java.getDeclaredField("art").apply {
                                isAccessible = true
                                set(desktop, art)
                            }
                            withTimeout(5000) {
                                while (!desktop.update(.05f, true, restRequested = true)) delay(20)
                            }
                            val motion = HomeSceneView::class.java.getDeclaredField("motion").run {
                                isAccessible = true
                                get(home) as CompanionMotion
                            }
                            repeat(10) { cycle ->
                                val reduced = cycle % 4 >= 2
                                val left = cycle % 2 == 1
                                prefs.reducedMotion = reduced
                                val size = if (left) 160 else 126
                                home.layout(0, 0, size, size)
                                home.resume()
                                // End the previous schedule before simulating a new approach.
                                motion.advanceScheduledRest(false, 0f)
                                repeat(60) { motion.advanceScheduledWake(.05f) }
                                motion.finishExcursion(left)
                                repeat(120) { home.advanceScene(50) }
                                assertTrue("$pet $stage cycle $cycle ${motion.activity}", home.isRestingPreview)
                                fun draw(column: Int, render: () -> Unit) {
                                    tile.eraseColor(if (left) 0xff28253b.toInt() else 0xfff8f2e6.toInt())
                                    render()
                                    output.drawBitmap(tile, column * 160f, (stageIndex * 3 + petIndex) * 160f, null)
                                }
                                draw(cycle % 4 * 2) {
                                    canvas.save()
                                    canvas.translate((160 - size) / 2f, (160 - size) / 2f)
                                    home.draw(canvas)
                                    canvas.restore()
                                    // A REST state alone cannot catch an off-screen preview.
                                    val background = tile.getPixel(0, 0)
                                    val edge = (tile.width - size) / 2
                                    assertTrue("$pet $stage cycle $cycle clipped dream",
                                        (edge until edge + size).all { tile.getPixel(it, edge) == background })
                                    var body = 0
                                    for (y in 80 until 150) for (x in 40 until 120) {
                                        if (tile.getPixel(x, y) != background) body++
                                    }
                                    assertTrue("$pet $stage cycle $cycle missing body", body > 120)
                                }
                                home.pause()
                                repeat(120) { desktop.update(.05f, true, restRequested = true) }
                                assertTrue(desktop.active)
                                draw(cycle % 4 * 2 + 1) {
                                    desktop.draw(canvas, size * .72f, 50f, left, null)
                                }
                                desktop.wakeForInteraction()
                                assertFalse(desktop.active)
                                assertFalse(desktop.wantsRest())
                            }
                        }
                    } finally {
                        withContext(Dispatchers.Main) { home.releaseRestPreview() }
                        scope.cancel()
                    }
                }
            }
            File(context.cacheDir, outputName).outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
            tile.recycle()
            context.clearPreferences()
        }
    }
}
