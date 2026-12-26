package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Debug
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Fixed clock and seed. Compare both APKs with the same test and no launcher or wallpaper capture. */
class LookPeakTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val folder = File(context.filesDir, "peak-proof")
    private val output = File(folder, "banks.csv")
    private val reverse = InstrumentationRegistry.getArguments().getString("focus") == "lumi-ginger"

    @Test fun compareDecodedArtwork(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12")
        folder.mkdirs()
        output.writeText("pet,stage,hour,motion_bytes,room_bytes,other_look_bytes,pss_kib,native_kib,graphics_kib\n")
        try {
            val looks = listOf(PetLook.COQUETTE, PetLook.ASTRAL)
            if (reverse) File(folder, "signals.csv").writeText("pet,stage,hour,signals_bytes\n")
            for (look in if (reverse) looks.reversed() else looks) {
                val previous = look.equipped()
                try {
                    check(look.prepare(context.assets))
                    look.saveSelection(context, true)
                    for (age in PetStage.entries) for (hour in listOf(14, 22)) {
                        withContext(Dispatchers.Main) { compare(look.pet, age, hour) }
                    }
                } finally { look.saveSelection(context, previous) }
            }
        } finally { context.clearPreferences() }
    }

    private fun get(holder: Any, name: String): Any? =
        holder.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(holder)

    private fun roomBytes(view: HomeSceneView): Int {
        val art = get(view, "art3d") as Home3dArtwork
        val room = listOfNotNull(art.backdrop, art.signature, art.catTree, get(view, "nightLayer") as? Bitmap)
        val decor = listOf("decor", "starters").flatMap { (get(art, it) as Map<*, *>).values.filterIsInstance<Bitmap>() }
        return (room + decor).distinct().sumOf { it.allocationByteCount }
    }

    private suspend fun compare(pet: PetType, stage: PetStage, hour: Int) {
        val room = HomeSceneView(context).apply {
            reviewSeed = 42
            reviewHour = hour
            if (reverse) onInvitation = {}
            val id = pet.name.lowercase()
            placements = listOf(
                HomeDecorationEntity(id, "linen_bed", 4, 2),
                HomeDecorationEntity(id, "ball", 1, 2),
                HomeDecorationEntity(id, "ceramic_bowl", 3, 2),
                HomeDecorationEntity(id, "fern", 3, 1),
            )
            layout(0, 0, 1000, 760)
        }
        val desktop = context.replayDesktop(pet, stage, 192)
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        try {
            room.loadPet(pet, stage)
            desktop.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = 340
                y = desktop.bounds.floor
            }
            desktop.layout(0, 0, side, side)
            val actor = desktop.awaitInstinctActor()
            val poses: List<Bitmap>
            val extra: List<Bitmap>
            if (pet == PetType.GINGER) {
                val art = checkNotNull(room.coquetteArt)
                check(art === actor.coquetteArt)
                poses = art.motion
                extra = art.face + art.portrait
            } else {
                val art = checkNotNull(room.astralArt)
                check(art === actor.astralArt)
                poses = art.motion
                extra = listOf(art.portrait)
            }
            val motion = poses.distinct().sumOf { it.allocationByteCount }
            val other = extra.sumOf { it.allocationByteCount }
            val roomSize = roomBytes(room)
            if (reverse) {
                fun icons(view: Any) = (get(requireNotNull(get(view, "signalPainter")), "art") as Map<*, *>)
                    .values.filterIsInstance<Bitmap>()
                withTimeout(5000) { while (icons(desktop).size < 5) delay(25) }
                check(icons(room).size == 5)
                val signals = (icons(room) + icons(desktop)).distinct().sumOf { it.allocationByteCount }
                File(folder, "signals.csv").appendText("$pet,$stage,$hour,$signals\n")
            }
            check(poses.none { it.isRecycled })
            withContext(Dispatchers.IO) {
                Runtime.getRuntime().gc()
                System.runFinalization()
                delay(300)
                val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                val native = Debug.getNativeHeapAllocatedSize() / 1024
                output.appendText("$pet,$stage,$hour,$motion,$roomSize,$other,${info.totalPss},$native,${info.getMemoryStat("summary.graphics")}\n")
            }
            val proof = Bitmap.createBitmap(1320, 760, Bitmap.Config.ARGB_8888)
            try {
                proof.eraseColor(0xff242138.toInt())
                val canvas = Canvas(proof)
                canvas.save()
                canvas.clipRect(0, 0, 1000, 760)
                room.draw(canvas)
                canvas.restore()
                canvas.save()
                canvas.translate(1160f - side / 2f, 142f - side / 2f)
                desktop.draw(canvas)
                canvas.restore()
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                val frames = if (pet == PetType.GINGER) listOf(4, 22, 2, 13) else listOf(4, 14, 37, 34)
                frames.forEachIndexed { index, frame ->
                    val x = 1000f + index % 2 * 160
                    val y = 320f + index / 2 * 200
                    canvas.drawBitmap(poses[frame], null, RectF(x, y, x + 160, y + 160), paint)
                }
                withContext(Dispatchers.IO) {
                    File(folder, "$pet-$stage-$hour.png").outputStream().use {
                        check(proof.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
            } finally { proof.recycle() }
        } finally {
            room.releasePet()
            desktop.releaseReplay()
        }
    }
}
