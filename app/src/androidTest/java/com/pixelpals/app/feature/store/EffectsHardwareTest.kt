package com.pixelpals.app.feature.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.HardwareBufferRenderer
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.feature.home.ExtraMotionPainter
import java.io.File
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Test

/** The normal gallery draws to Bitmap, so it cannot exercise the hardware-only Home petal cache. */
@SdkSuppress(minSdkVersion = 34)
class EffectsHardwareTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sizes = listOf(96f, 144f, 180f, 181f, 270f, 271f)
    private val width = 400
    private val height = 192
    private val columns = 5

    private fun drawSheet(canvas: Canvas) {
        val bloom = requireNotNull(CosmeticCatalog.findById(context, "touch_bloom"))
        val comet = requireNotNull(CosmeticCatalog.findById(context, "trail_comet"))
        val painter = ExtraMotionPainter().apply {
            configure(CosmeticEquipment(touch = bloom, trail = comet))
        }
        val touch = requireNotNull(painter.motion.touch)
        val times = longArrayOf(90, 300, 566)
        val x = width / 2f
        val y = height / 2f
        for ((row, size) in sizes.withIndex()) for (column in 0 until columns) {
            val checkpoint = canvas.save()
            canvas.translate(column * width.toFloat(), row * height.toFloat())
            canvas.clipRect(0, 0, width, height)
            painter.motion.reset()
            if (column < times.size) {
                check(painter.motion.trigger(touch.trigger, column == 1, 1000L))
                painter.front(canvas, x, y, size, 1000L + times[column], false, viewport = width.toFloat())
            } else {
                val direction = if (column == 3) -1 else 1
                val base = y + size * .22f
                for (i in 3 downTo 1) {
                    painter.motion.sample(x + direction * i * .1f * size, base, size, 1000L - 37L * i)
                }
                painter.behind(canvas, PetType.CORGI, x, base, size, 1000L, false,
                    viewportWidth = width.toFloat(), viewportHeight = height.toFloat())
            }
            canvas.restoreToCount(checkpoint)
        }
    }

    private fun hardwareSheet(w: Int, h: Int): Bitmap {
        val usage = HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE
        HardwareBuffer.create(w, h, HardwareBuffer.RGBA_8888, 1, usage).use { buffer ->
            HardwareBufferRenderer(buffer).use { renderer ->
                val node = RenderNode("effects").apply { setPosition(0, 0, w, h) }
                val recording = node.beginRecording()
                try {
                    check(recording.isHardwareAccelerated)
                    drawSheet(recording)
                } finally {
                    node.endRecording()
                }
                renderer.setContentRoot(node)
                val result = CompletableFuture<HardwareBufferRenderer.RenderResult>()
                renderer.obtainRenderRequest().draw({ it.run() }) { result.complete(it) }
                val frame = result.get(5, TimeUnit.SECONDS)
                frame.fence.use {
                    check(frame.status == HardwareBufferRenderer.RenderResult.SUCCESS)
                    if (it.isValid) check(it.await(Duration.ofSeconds(3)))
                }
                val bitmap = requireNotNull(Bitmap.wrapHardwareBuffer(buffer, null))
                try {
                    return requireNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false))
                } finally {
                    bitmap.recycle()
                    node.discardDisplayList()
                }
            }
        }
    }

    @Test fun smallPetalsAndCometsMatchTheirSoftwareFootprints() {
        val w = columns * width
        val h = sizes.size * height
        val reference = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        drawSheet(Canvas(reference))
        val gpu = hardwareSheet(w, h)
        val a = IntArray(width * height)
        val b = IntArray(width * height)
        val report = StringBuilder("size\tcolumn\talphaIoU\n")
        var minimum = 1.0
        for ((row, size) in sizes.withIndex()) for (column in 0 until columns) {
            reference.getPixels(a, 0, width, column * width, row * height, width, height)
            gpu.getPixels(b, 0, width, column * width, row * height, width, height)
            var intersection = 0L
            var union = 0L
            for (i in a.indices) {
                val first = Color.alpha(a[i])
                val second = Color.alpha(b[i])
                intersection += minOf(first, second)
                union += maxOf(first, second)
            }
            check(union > 0) { "Empty effect at $size, $column" }
            val ratio = intersection.toDouble() / union
            minimum = minOf(minimum, ratio)
            report.appendLine("$size\t$column\t$ratio")
        }
        if (InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName &&
            context.packageName.endsWith(".backupqaproducts")) {
            File(context.filesDir, "effects-hardware.tsv").writeText(report.toString())
            File(context.filesDir, "effects-hardware.png").outputStream().use {
                check(gpu.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        gpu.recycle()
        reference.recycle()
        check(minimum >= .75) { "Weighted alpha overlap fell to $minimum" }
    }
}
