package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.feature.care.CarePosePack
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.care.SpeciesCareRenderer

/** Sample the home and desktop care cameras without discarding pixels outside their viewports. */
internal class ThirdGroupCareProbe(
    private val viewWidth: Int,
    private val viewHeight: Int,
    private val size: Int? = null,
    private val baseline: Float? = null,
    private val issues: MutableList<String>,
) {
    private val width: Int = viewWidth + 2 * PAD
    private val height: Int = viewHeight + 2 * PAD
    private val expanded: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val pixels: IntArray = IntArray(width * height)
    // Let the renderer measure the real viewport, including the dream cloud clamps.
    // The backing bitmap extends past all four edges so clipped pixels stay observable.
    private val surface: Canvas = object : Canvas(expanded) {
        override fun getWidth(): Int = viewWidth
        override fun getHeight(): Int = viewHeight
    }.apply { translate(PAD.toFloat(), PAD.toFloat()) }
    private val renderer: SpeciesCareRenderer = SpeciesCareRenderer()

    fun measure(pack: CarePosePack, output: StringBuilder, preview: Canvas, art: PetCare3dPreview.Art) {
        try {
            for (props in listOf(art, null)) {
                renderer.bloop3d = props
                for (action in CareSceneAction.entries) for (reduced in listOf(false, true)) {
                    measureAction(pack, action, reduced, output, preview)
                }
            }
        } finally { expanded.recycle() }
    }

    private fun measureAction(pack: CarePosePack, action: CareSceneAction, reduced: Boolean,
                              output: StringBuilder, preview: Canvas) {
        val props: String = if (renderer.bloop3d != null) "default" else "fallback"
        val pet = pack.spec.atlas.petId
        val host = if (size == null) "home" else "desktop"
        val steps = (0..1000 step 50).toMutableList()
        if (pet == "diablillo" && action == CareSceneAction.PLAY && !reduced && props == "fallback") {
            steps.addAll(listOf(315, 575, 825)) // Midpoint of each 7% burst window.
        }
        for (step in steps) {
            val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
            val time: Long = scene.timing.durationMs * step / 1000
            scene.advance(time)
            expanded.eraseColor(Color.TRANSPARENT)
            renderer.draw(surface, pack, scene, reduced, false, desktopSize = size, desktopBaselineOffsetY = baseline)
            val sample = "$pet,${pack.stage},$action,$reduced,$props,$time,$host,$viewWidth,$viewHeight"
            val overflow = outside()
            if (overflow.edges != 0) issues.add("$sample outside by ${overflow.distance}px")
            output.appendLine("$sample,${overflow.outside},${overflow.solid},${overflow.distance},${overflow.edges}")
            if (size == null) continue
            if (pet == "diablillo" && renderer.bloop3d == null && action == CareSceneAction.PLAY && !reduced && step == 300)
                capture(preview, pack.stage.ordinal, 1)
            if (renderer.bloop3d == null) continue
            if (pet == "diablillo" && action == CareSceneAction.PLAY && !reduced && step == 300)
                capture(preview, pack.stage.ordinal, 0)
            if (pet == "angel" && action == CareSceneAction.REST && !reduced && step == 350)
                capture(preview, pack.stage.ordinal, 3)
            if (pet == "bloop" && action == CareSceneAction.REST && !reduced && step == 650)
                capture(preview, pack.stage.ordinal, 2)
        }
    }

    private data class Overflow(val outside: Int, val solid: Int, val distance: Int, val edges: Int)

    private fun outside(): Overflow {
        expanded.getPixels(pixels, 0, width, 0, 0, width, height)
        var edges = 0
        var outside = 0
        var solid = 0
        var overflow = 0
        for (i in pixels.indices) {
            val alpha: Int = pixels[i] ushr 24
            if (alpha <= 16) continue
            val x: Int = i % width
            val y: Int = i / width
            val distance: Int = maxOf(PAD - x, PAD - y, x - PAD - viewWidth + 1, y - PAD - viewHeight + 1)
            if (distance <= 0) continue
            if (x < PAD) edges = edges or 1
            if (y < PAD) edges = edges or 2
            if (x >= PAD + viewWidth) edges = edges or 4
            if (y >= PAD + viewHeight) edges = edges or 8
            outside++
            if (alpha >= 128) solid++
            overflow = maxOf(overflow, distance)
        }
        check(overflow < PAD)
        return Overflow(outside, solid, overflow, edges)
    }

    private fun capture(preview: Canvas, row: Int, column: Int) {
        val x: Float = column * preview.width / 4f
        val y: Float = preview.height * row / 2f
        preview.drawBitmap(expanded, x, y, null)
        val border: Paint = Paint().apply { color = Color.CYAN; style = Paint.Style.STROKE; strokeWidth = 1f }
        preview.drawRect(x + PAD, y + PAD, x + PAD + viewWidth, y + PAD + viewHeight, border)
    }

    private companion object {
        const val PAD: Int = 64
    }
}
