package com.pixelpals.app.feature.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.feature.overlay.behavior.PetFramePacingPolicy
import kotlin.math.abs

/** Run only after measuring the real window. Never send input to the launcher. */
internal class DesktopMotionProbe(private val view: PetView) {
    private val width: Int = view.width
    private val height: Int = view.height
    private val inset: Int = (width - view.petSpriteSize) / 2
    private val limit: Int = PetFramePacingPolicy.localMoveLimit(inset, view.petSpriteSize)
    private val position = PetView::class.java.getDeclaredMethod(
        "applyWindowPosition", Boolean::class.javaPrimitiveType
    ).apply { isAccessible = true }
    private val label: String = "${view.petType} ${view.petStage}"

    /** Exercise the same horizontal margin as an autonomous step. When a gesture
     * starts, the real window must catch up before anchoring the finger. */
    fun verifyPilotStep(): Boolean {
        val real = view.layoutParams as WindowManager.LayoutParams
        val originX = real.x + inset
        val originY = real.y + inset
        val shift = if (originX > view.screenWidth / 2) -limit else limit
        val x = originX + shift
        view.windowX = x
        view.windowY = originY
        position.invoke(view, true)
        val logical = requireNotNull(view.getWindowParams())
        check(logical.x == x && logical.y == originY) { "$label lost pilot step" }
        val local = real.x + inset == originX
        if (local) {
            check(view.petType != com.pixelpals.app.core.domain.PetType.MOKI &&
                view.petType != com.pixelpals.app.core.domain.PetType.TELA)
            verifyGrab(x, originY, shift)
        } else {
            check(real.x + inset == x) { "$label lost window position" }
        }
        return local
    }

    fun verify(extendedStride: Boolean = false): Unit {
        check(limit > 0 && view.state == PetState.IDLE) { label }
        val real = view.layoutParams as WindowManager.LayoutParams
        val originX = real.x + inset
        val originY = real.y + inset
        fun place(dx: Int, dy: Int) {
            view.windowX = originX + dx
            view.windowY = originY + dy
            position.invoke(view, true)
            check(real.x + inset == originX && real.y + inset == originY) { "$label unexpected relayout" }
            val logical = requireNotNull(view.getWindowParams())
            check(logical.x == originX + dx && logical.y == originY + dy) { "$label lost logical position" }
            val step = requireNotNull(view.stepPosition())
            check(step !== logical && step !== real && step.x == logical.x && step.y == logical.y)
            step.x++
            check(view.stepPosition() === step && step.x == logical.x && logical.x == originX + dx)
        }
        view.showBubble("💛")
        place(0, 0)
        val center = pixels()
        check(center.any { it ushr 24 != 0 }) { "$label empty" }
        for (dx in listOf(-limit, limit)) for (dy in listOf(-limit, limit)) {
            place(dx, dy)
            verifyTranslation(center, pixels(), dx, dy)
        }
        val stride = if (extendedStride) {
            view.hideBubble()
            place(0, 0)
            val plain = pixels()
            val span = PetFramePacingPolicy.corgiStrideLimit(inset, view.petSpriteSize)
            check(span > limit)
            for (dx in listOf(-span, span)) {
                place(dx, 0)
                verifyTranslation(plain, pixels(), dx, 0)
            }
            span
        } else limit
        val shift = if (originX > view.screenWidth / 2) -stride else stride
        place(shift, 0)
        verifyGrab(originX + shift, originY, shift)
    }

    private fun pixels(offsetX: Int = 0, offsetY: Int = 0): IntArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            canvas.translate(offsetX.toFloat(), offsetY.toFloat())
            view.draw(canvas)
            IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun verifyTranslation(center: IntArray, translated: IntArray, dx: Int, dy: Int) {
        // Undo the local translation before rasterization to isolate geometric errors.
        check(pixels(-dx, -dy).contentEquals(center)) { "$label translation mismatch" }
        var changed = 0
        var total = 0L
        var peak = 0
        var visible = 0
        for (i in center.indices) {
            if (center[i] ushr 24 != 0) visible++
            val x = i % width + dx
            val y = i / width + dy
            if (x !in 0 until width || y !in 0 until height) {
                check(center[i] ushr 24 == 0) { "$label clipped at $x $y" }
            } else {
                val a = center[i]
                val b = translated[y * width + x]
                if (a == b) continue
                changed++
                // Compare premultiplied components, including alpha, on the 0..255 scale.
                for (shift in 0..24 step 8) {
                    fun component(p: Int) = if (shift == 24) p ushr 24
                        else ((p ushr shift) and 255) * (p ushr 24) / 255
                    val delta = abs(component(a) - component(b))
                    total += delta
                    peak = maxOf(peak, delta)
                }
            }
        }
        val mean = total.toDouble() / (visible * 4)
        view.context.filesDir.resolve("looks-geometry.csv").appendText(
            "${view.petType},${view.petStage},$dx,$dy,$visible,$changed,$mean,$peak\n"
        )
        check(mean < 0.1) { "$label excessive sampling difference $mean" }
    }

    private fun verifyGrab(x: Int, y: Int, shift: Int) {
        val start = SystemClock.uptimeMillis()
        fun dispatch(action: Int, distance: Int) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                width / 2f + shift + distance, height / 2f, 0)
            try {
                check(view.dispatchTouchEvent(event)) { "$label rejected input $action" }
            } finally {
                event.recycle()
            }
        }
        dispatch(MotionEvent.ACTION_DOWN, 0)
        try {
            val params = view.layoutParams as WindowManager.LayoutParams
            check(params.x + inset == x && params.y + inset == y) { "$label jumped on contact" }
            dispatch(MotionEvent.ACTION_MOVE, shift * 12)
            check(view.state == PetState.DRAGGING) { "$label failed to drag" }
            check(view.windowX == params.x + inset && view.windowY == params.y + inset) { "$label drag lag" }
        } finally {
            dispatch(MotionEvent.ACTION_CANCEL, 0)
        }
        check(view.state != PetState.DRAGGING) { "$label stuck after cancellation" }
    }
}
