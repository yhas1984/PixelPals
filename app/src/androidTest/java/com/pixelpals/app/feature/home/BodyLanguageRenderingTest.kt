package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.PetBehaviorFactory
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BodyLanguageRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)

    @Test fun lumiGreetingKeepsPawsAndOrbButClearsTheMatte() {
        for (sample in 1..2) {
            val atlas = requireNotNull(PetMotionAtlas.decode(context.assets, "pets/lumi/lumi_motion_v2.png", sample))
            fun alpha(x: Int, y: Int) = Color.alpha(atlas.getPixel((768 + x) / sample, (1152 + y) / sample))
            assertEquals("gap at sample $sample", 0, alpha(184, 338))
            assertTrue("paw at sample $sample", alpha(126, 343) > 200)
            assertTrue("orb at sample $sample", alpha(272, 188) > 200)
            atlas.recycle()
        }
    }

    private fun desktop(pet: PetType, stage: PetStage): BaseBehavior {
        val bridge = TestPetBridge(context, pet, 240, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, 300, 300)
        bridge.getWindowParams().y = bridge.groundY
        return PetBehaviorFactory.create(pet, bridge, SeededPetRandom(81)) as BaseBehavior
    }

    @Test fun desktopKeepsGingersBodyAndCorgisPawsStillDuringGestures(): Unit = runBlocking {
        val first = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val next = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val sheet = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff242333.toInt())
        try {
            withContext(Dispatchers.Main) {
                var row = 0
                for (pet in listOf(PetType.GINGER, PetType.CORGI)) for (stage in PetStage.entries) {
                    val actor = desktop(pet, stage)
                    try {
                        withTimeout(12_000) {
                            while (actor.bodyLanguage == null || actor is GingerBehavior && !actor.hasBondArtwork) delay(20)
                        }
                        if (actor is CorgiBehavior) actor.resumeAfterCare(false, false)
                        else actor.onBondMoment(BondMoment.PLAY)
                        actor.updateIdle(0f)
                        first.eraseColor(Color.TRANSPARENT)
                        actor.onDraw(Canvas(first), 150f, 150f)
                        canvas.drawBitmap(first, 0f, row * 300f, null)
                        val floor = (299 downTo 0).first { y ->
                            (0..299).any { x -> Color.alpha(first.getPixel(x, y)) > 128 }
                        }
                        for (step in 1..3) {
                            repeat(4) { actor.updateIdle(.05f) }
                            next.eraseColor(Color.TRANSPARENT)
                            actor.onDraw(Canvas(next), 150f, 150f)
                            canvas.drawBitmap(next, step * 300f, row * 300f, null)
                            val label = "$pet $stage step $step"
                            assertFalse("$label froze", next.sameAs(first))
                            // Ginger faces left here. Her tail is on the right, opposite the room preview.
                            val fixedX = if (pet == PetType.GINGER) 0..149 else 0..299
                            val fixedY = if (pet == PetType.GINGER) 0..299 else (floor - 24)..299
                            for (y in fixedY) for (x in fixedX) {
                                assertEquals(label, first.getPixel(x, y), next.getPixel(x, y))
                            }
                        }
                        row++
                    } finally { actor.destroy() }
                }
            }
            File(context.cacheDir, "desktop-gestures.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            first.recycle()
            next.recycle()
            sheet.recycle()
        }
    }

    @Test fun plantedGesturesMoveOnBothSurfacesAtBothStages(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureBodies") == "true"
        val output = File(context.cacheDir, "body-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(900, 680, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 21f }
        val target = RectF(6f, 6f, 294f, 294f)
        for ((j, stage) in listOf(PetStage.ADULT, PetStage.BABY).withIndex()) {
            val homes = pets.map { HomeLocomotion.load(context, it, stage) }
            val actors = withContext(Dispatchers.Main) { pets.map { desktop(it, stage) } }
            val motion = CompanionMotion()
            val first = arrayOfNulls<Bitmap>(6)
            try {
                withContext(Dispatchers.Main) {
                    withTimeout(12_000) {
                        while (actors.any { it.bodyLanguage == null || it is GingerBehavior && !it.hasBondArtwork }) delay(20)
                    }
                    (actors.first() as CorgiBehavior).resumeAfterCare(false, false)
                    actors.first().onBondMoment(BondMoment.PET)
                    actors.last().onBondMoment(BondMoment.PET)
                }
                for (tick in 0 until if (capture) 72 else 15) {
                    val time = tick / 20f
                    val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                    sheet.eraseColor(0xff242333.toInt())
                    canvas.drawText("Inicio   ·   $age", 24f, 32f, label)
                    canvas.drawText("Escritorio   ·   $age", 24f, 372f, label)
                    withContext(Dispatchers.Main) {
                        if (tick > 0) motion.advance(.05f, 500f, 500f, 1f, 0)
                        if (tick == 27) actors[1].onBondMoment(BondMoment.PET)
                        if (tick == 49) actors[1].onBondMoment(BondMoment.PLAY)
                        if (tick == 32) actors[0].onBondMoment(BondMoment.PLAY)
                        for (i in 0..5) {
                            val column = i % 3
                            tile.eraseColor(Color.TRANSPARENT)
                            if (i < 3) {
                                val (clip, start) = when {
                                    i == 0 && tick < 22 -> "LOOK" to 0f
                                    i == 0 && tick >= 40 -> "INVITE" to 2f
                                    i == 1 && tick < 19 -> "curious" to 0f
                                    i == 1 && tick < 52 -> "tail" to .95f
                                    i == 1 -> "ear" to 2.6f
                                    else -> null to 0f
                                }
                                homes[i].draw(surface, paint, target, motion, false, clip, time - start,
                                    effectSeconds = time, bond = 70)
                            } else {
                                val actor = actors[column]
                                actor.updateIdle(.05f)
                                actor.onDraw(surface, 150f, 150f)
                            }
                            // During this interval the underlying atlas cells stay the same.
                            // Changing the selected clip alone must not satisfy the motion test.
                            if (tick == 10) first[i] = tile.copy(Bitmap.Config.ARGB_8888, false)
                            if (tick == 14) assertFalse("$stage tile $i did not move", tile.sameAs(requireNotNull(first[i])))
                            canvas.drawBitmap(tile, column * 300f, if (i < 3) 40f else 380f, null)
                        }
                    }
                    if (capture) {
                        File(output, (j * 72 + tick).toString().padStart(3, '0') + ".jpg").outputStream().use {
                            check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                        }
                        if (tick == 13) File(context.cacheDir, if (j == 0) "body-preview.png" else "body-baby.png")
                            .outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) { actors.forEach { it.destroy() } }
                first.forEach { it?.recycle() }
            }
        }
        tile.recycle()
        sheet.recycle()
    }
}
