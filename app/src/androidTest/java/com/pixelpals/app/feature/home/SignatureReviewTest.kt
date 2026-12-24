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

class SignatureReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun visitAndReturn() {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        val reduced = prefs.reducedMotion
        val report = File(context.cacheDir, "signature.csv")
        report.writeText("pet,stage,tap,return,interruptions,rightSide,frames\n")
        val pets = args.getString("reviewPets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        try {
            prefs.reducedMotion = false
            for (pet in pets.filterNot { it == PetType.GINGER }) for (stage in PetStage.entries) {
                val frames = capture(pet, stage)
                report.appendText("$pet,$stage,OK,OK,OK,OK,$frames\n")
            }
        } finally {
            prefs.reducedMotion = reduced
        }
    }

    private fun capture(pet: PetType, stage: PetStage): Int = runBlocking {
        val key = "$pet-$stage"
        val frames = linkedMapOf<String, Bitmap>()
        withContext(Dispatchers.Main) {
            val room = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 376
                reviewHour = 14
                temperatureReader = { 25f }
                placements = listOf("linen_bed", "ball", "ceramic_bowl", "oak_shelf", "fern").mapIndexed { i, id ->
                    HomeDecorationEntity(pet.name.lowercase(), id, i, if (i < 3) 2 else 0)
                }
            }
            fun frame(name: String) {
                if (name in frames) return
                val bitmap = Bitmap.createBitmap(800, 608, Bitmap.Config.ARGB_8888)
                room.draw(Canvas(bitmap).apply { scale(.8f, .8f) })
                frames[name] = bitmap
            }
            try {
                room.loadPet(pet, stage)
                frame("start")
                tap(room)
                val visit = checkNotNull(room.signatureVisit) { "$key tap" }
                check(!room.useSignature() && room.signatureVisit === visit)
                var ticks = 0
                while (room.signatureVisit != null && ticks++ < 950) {
                    room.advanceScene(40)
                    when (visit.phase) {
                        SignatureVisit.Phase.BOARD -> if (visit.contact >= .48f) frame("board")
                        SignatureVisit.Phase.ACTION -> when {
                            visit.progress >= .78f -> frame("settle")
                            visit.progress >= .56f -> frame("peak")
                            visit.progress >= .32f -> frame("touch")
                        }
                        SignatureVisit.Phase.DISMOUNT -> if (visit.contact <= .49f) frame("leave")
                        else -> Unit
                    }
                }
                check(visit.phase == SignatureVisit.Phase.DONE && room.signatureVisit == null) { "$key ${visit.phase}" }
                frame("end")
                check(room.useSignature())
                room.beginCarePresentation()
                check(room.signatureVisit == null)
                room.previewReducedMotion = true
                check(!room.useSignature())
                room.previewReducedMotion = false
                check(room.useSignature())
                room.isEditing = true
                check(room.signatureVisit == null)
                room.isEditing = false
                room.energy = 20
                check(!room.useSignature())
                room.energy = 75
                room.reviewHour = 21
                room.placements = listOf(HomeDecorationEntity(pet.name.lowercase(), "oak_shelf", 0, 0))
                check(room.signatureSpot.direction < 0)
                tap(room)
                val right = checkNotNull(room.signatureVisit) { "$key right" }
                ticks = 0
                while (right.progress < .56f && ticks++ < 600) room.advanceScene(40)
                check(right.phase == SignatureVisit.Phase.ACTION)
                frame("night")
                room.placements = emptyList()
                check(room.signatureVisit == null)
                check(frames.size == 8) { "$key ${frames.keys}" }
            } finally { room.releasePet() }
        }
        for ((phase, bitmap) in frames) {
            File(context.cacheDir, "unique-$key-$phase.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
        frames.size
    }

    private fun tap(room: HomeSceneView) {
        val spot = room.signatureSpot
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0, 40, action, spot.x, spot.floor - spot.width * .45f, 0)
            try { room.onTouchEvent(touch) } finally { touch.recycle() }
        }
    }
}
