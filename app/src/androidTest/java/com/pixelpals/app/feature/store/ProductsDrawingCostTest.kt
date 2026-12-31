package com.pixelpals.app.feature.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RenderNode
import android.os.Debug
import android.view.WindowManager
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.PetView
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.ExtraMotionPainter
import com.pixelpals.app.feature.home.SceneCosmeticPainter
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.home.releaseReplay
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Records UI commands only. Neither screen presentation nor GPU or whole-process costs are inferred. */
@SdkSuppress(minSdkVersion = 29)
class ProductsDrawingCostTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun item(id: String) = requireNotNull(CosmeticCatalog.findById(context, id))

    @Test fun stationaryCommandsBySlot(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("profileEffects") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
        val dir = File(context.filesDir, "profile").apply { mkdirs() }
        val csv = File(dir, "draw.csv")
        csv.writeText("look,age,round,position,mode,frames,thread_ns\n")
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val touch = item("touch_ripple")
        val trail = item("trail_comet")
        val prism = item("aura_prism")
        val conditions = listOf(
            "off" to CosmeticEquipment(),
            "touch" to CosmeticEquipment(touch = touch),
            "trail" to CosmeticEquipment(trail = trail),
            "prism" to CosmeticEquipment(animated = prism),
            "lanterns" to CosmeticEquipment(animated = item("aura_lanterns")),
            "max" to CosmeticEquipment(animated = prism, touch = touch, trail = trail),
        )
        withContext(Dispatchers.Main) { samples(File(dir, "pixels.csv")) }
        for (look in listOf(PetLook.EXPLORER, PetLook.COQUETTE, PetLook.ASTRAL)) {
            val pet = look.pet
            SelectedPetStore(context).save(pet)
            try {
                for (age in PetStage.entries) {
                    check(PetGrowthStore(context).debugSetStage(pet, age))
                    check(look.prepare(context.assets, age))
                    look.saveSelection(context, true)
                    check(look.equipped())
                    val size = PetArtworkScale.overlayWindowSize(pet, 288, age)
                    val records = StringBuilder()
                    withContext(Dispatchers.Main) {
                        val view = PetView(context, 1080, 2412, 288, pet, age).apply {
                            layoutParams = WindowManager.LayoutParams().apply {
                                width = size; height = size; x = 340; y = 1100
                            }
                            layout(0, 0, size, size)
                        }
                        val node = RenderNode("fixed-pose").apply { setPosition(0, 0, size, size) }
                        try {
                            view.draw(Canvas())
                            view.awaitInstinctActor()
                            view.hideBubble()
                            val frame = view.currentFrame
                            fun field(id: String) = PetView::class.java.getDeclaredField(id).apply { isAccessible = true }
                            val painter = field("accents").get(view) as ExtraMotionPainter
                            val aura = field("equippedCosmetic")
                            val clock = field("cosmeticClock")
                            fun record(n: Int) {
                                repeat(n) { i ->
                                    clock.setFloat(view, i * (1f / 12))
                                    val canvas = node.beginRecording()
                                    try { view.draw(canvas) } finally { node.endRecording() }
                                }
                            }
                            // Every condition occurs at every position. Warm up all paths before sampling.
                            for (round in -1 until conditions.size) {
                                for (pos in conditions.indices) {
                                    val index = (round + pos + conditions.size) % conditions.size
                                    val (name, selection) = conditions[index]
                                    painter.configure(selection)
                                    aura.set(view, selection.animated)
                                    record(if (round < 0) 96 else 12)
                                    if (round < 0) continue
                                    val frames = 120
                                    val start = Debug.threadCpuTimeNanos()
                                    record(frames)
                                    val cpu = Debug.threadCpuTimeNanos() - start
                                    check(cpu > 0 && view.currentFrame == frame && painter.motion.count == 0)
                                    records.appendLine("$look,$age,$round,$pos,$name,$frames,$cpu")
                                }
                            }
                        } finally {
                            node.discardDisplayList()
                            view.releaseReplay()
                        }
                    }
                    csv.appendText(records.toString())
                }
            } finally { look.saveSelection(context, false) }
        }
    }

    /** Deterministic software pixels at the same angles, with and without a reaction bubble. */
    private fun samples(file: File) {
        val painter = SceneCosmeticPainter(context)
        val rows = StringBuilder("id,size,bubble,step,crc32\n")
        for (size in listOf(160, 404)) {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val bytes = ByteBuffer.allocate(bitmap.byteCount)
            val width = size.toFloat()
            for (id in listOf("aura_lanterns", "aura_prism", "aura_hearts", "aura_leaves")) {
                val effect = item(id).effect
                for (bubble in listOf(false, true)) repeat(24) { step ->
                    bitmap.eraseColor(0)
                    painter.drawAt(canvas, effect, width * .5f, width * .46f, 226f, 216f,
                        width, width, step * .37f, if (bubble) .56f else 1f,
                        width * .75f, width * .13f, if (bubble) width * .12f else 0f)
                    bytes.clear()
                    bitmap.copyPixelsToBuffer(bytes)
                    bytes.flip()
                    val crc = CRC32().apply { update(bytes) }.value
                    rows.appendLine("$id,$size,$bubble,$step,$crc")
                }
            }
            bitmap.recycle()
        }
        file.writeText(rows.toString())
    }
}
