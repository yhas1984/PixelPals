package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.feature.care.CareStageView
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Measures attached views without decoding extra artwork for assertions. */
internal class ExplorerMemoryProbe(private val directory: File, private val run: String) {
    private val report = File(directory, "$run.csv").apply {
        val columns = if (run == "desktop") "look,motion_kib,dress_face_portrait_kib" else "host,motion_kib,rest_kib"
        writeText("stage,pass,$columns,care_kib,pss_kib,native_kib,graphics_kib\n")
    }

    private fun readHome(room: HomeSceneView, panel: CareStageView?): List<Int> {
        val locomotion = field(room, "locomotion") as HomeLocomotion
        val rest = requireNotNull(field(locomotion, "restArtwork"))
        val movement = sheets(field(locomotion, "sprites") as HomeSpriteFrames)
        val sleeping = sheets(field(rest, "sprites") as HomeSpriteFrames)
        val hidden = panel?.pack?.bitmap
        return listOf(movement.sumOf { it.allocationByteCount }, sleeping.sumOf { it.allocationByteCount },
            hidden?.takeUnless { it in sleeping }?.allocationByteCount ?: 0)
    }

    private suspend fun readDesktop(view: PetView): List<Int> {
        val actor = view.awaitInstinctActor()
        fun read(name: String): Any? =
            BaseBehavior::class.java.getDeclaredField(name).apply { isAccessible = true }.get(actor)
        val motion = read("spriteSheetBitmap") as Bitmap
        if (actor is com.pixelpals.app.feature.overlay.behavior.TaroRuntimeBehavior) {
            val art = actor.gardenerArt ?: return listOf(motion.allocationByteCount, 0, 0)
            val cells: Set<Bitmap> = art.motion.toSet()
            // M30 and M31 share unchanged pixels with M2 and M3.
            check(cells.size == 38 && motion === art.motion.first())
            check(art.portrait !in cells && cells.none { it.isRecycled })
            return listOf(cells.sumOf { it.allocationByteCount }, art.portrait.allocationByteCount, 0)
        }
        if (actor is com.pixelpals.app.feature.overlay.behavior.MokiBehavior) {
            val art = actor.ninjaArt ?: return listOf(motion.allocationByteCount, 0, 0)
            val cells: Set<Bitmap> = art.motion.toSet()
            check(cells.size == 20 && motion === art.motion.first())
            check(art.portrait !in cells && cells.none { it.isRecycled })
            return listOf(cells.sumOf { it.allocationByteCount }, art.portrait.allocationByteCount, 0)
        }
        if (actor is com.pixelpals.app.feature.overlay.behavior.LumiBehavior) {
            val art = actor.astralArt ?: return listOf(motion.allocationByteCount, 0, 0)
            val cells = art.motion.toSet()
            check(cells.size == 40 && motion === art.motion.first())
            check(art.portrait !in cells)
            return listOf(cells.sumOf { it.allocationByteCount }, art.portrait.allocationByteCount, 0)
        }
        if (actor is com.pixelpals.app.feature.overlay.behavior.GingerBehavior) {
            val dress = actor.coquetteArt ?: return listOf(motion.allocationByteCount, 0, 0)
            val cells = dress.motion.toSet()
            check(motion in cells)
            val bytes = cells.sumOf { it.allocationByteCount }
            val extras = (dress.face + dress.portrait).toSet().sumOf { it.allocationByteCount }
            check(bytes + extras == if (view.petStage == com.pixelpals.app.core.stage.PetStage.BABY) 5690368 else 6381568)
            return listOf(bytes, extras, 0)
        }
        val look = requireNotNull(read("lookCells"))
        if (look is List<*>) {
            val cells = look.filterIsInstance<Bitmap>().toSet()
            check(cells.size == 23 && motion in cells)
            return listOf(cells.sumOf { it.allocationByteCount }, 0, 0)
        }
        // Support both the full bundle from the previous build and a motion-only reference.
        val care = look.javaClass.declaredFields.firstOrNull { it.name == "care" }
            ?.apply { isAccessible = true }?.get(look) as? Bitmap
        return listOf(motion.allocationByteCount, 0, care?.allocationByteCount ?: 0)
    }

    suspend fun record(view: View, key: String, panel: CareStageView? = null) {
        delay(1500)
        withContext(Dispatchers.IO) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            Runtime.getRuntime().gc()
        }
        delay(600)
        check(view.isAttachedToWindow && view.isShown && view.isHardwareAccelerated)
        val sizes = when (view) {
            is HomeSceneView -> readHome(view, panel)
            is PetView -> readDesktop(view)
            else -> error("Unsupported host")
        }
        if (run == "after") {
            val expected = listOf(23 * 256 * 1024, if (view is PetView) 0 else 1024 * 1024, 0)
            check(sizes == expected) { "$key retained=$sizes expected=$expected" }
            check(panel?.pack == null) { "$key hidden care" }
        }
        withContext(Dispatchers.IO) {
            val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
            val native = Debug.getNativeHeapAllocatedSize() / 1024
            val graphics = info.getMemoryStat("summary.graphics")
            val sizesKiB = sizes.joinToString(",") { (it / 1024).toString() }
            report.appendText("$key,$sizesKiB,${info.totalPss},$native,$graphics\n")
            saveTextures(File(directory, "$run-${key.replace(',', '-')}.txt"))
        }
    }

    companion object {
        private fun field(owner: Any, name: String): Any? =
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)

        private fun sheets(art: HomeSpriteFrames): Set<Bitmap> =
            (field(art, "frames") as List<*>).map { field(requireNotNull(it), "bitmap") as Bitmap }.toSet()

        fun fittingTextures(room: com.pixelpals.app.feature.store.LookFittingRoom, dressed: Boolean): Set<Bitmap> {
            val comparison = field(room, "comparison") as Map<*, *>
            return sheets(comparison[dressed] as HomeSpriteFrames)
        }

        fun saveTextures(file: File) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val cmd = "dumpsys gfxinfo " + instrumentation.targetContext.packageName
            val fd = instrumentation.uiAutomation.executeShellCommand(cmd)
            val summary = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                lines.filter { it.contains("GPU memory") || it.contains("Image") || it.contains("Texture") ||
                    it.contains("Bitmap") || it.contains("Scratch") || it.contains("GPU Caches") }.joinToString("\n")
            }
            file.writeText(summary)
        }
    }
}
