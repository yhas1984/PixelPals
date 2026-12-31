package com.pixelpals.app.feature.overlay.behavior

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.BalanceToyPainter
import com.pixelpals.app.feature.home.DailyRoutine
import com.pixelpals.app.feature.home.Decoration
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.DiscoveryPainter
import com.pixelpals.app.feature.home.Home3dArtwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A short visit inside the existing overlay. Never adds a window or reads the launcher. */
internal class DesktopDiscovery(
    private val context: Context,
    private val pet: PetType,
    private val scope: CoroutineScope,
) {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box: RectF = RectF()
    private var balance: BalanceToyPainter? = null
    private var art: Bitmap? = null
    private var loading: Job? = null
    var item: Decoration? = null
        private set
    val loaded: Boolean get() = art != null || balance != null
    val hasTarget: Boolean get() = !box.isEmpty

    // Species with their own instinct controller only borrow an idle moment. Their movement
    // and stories keep their original clock and never start a second autonomous routine.
    private var wait = 5f
    private var elapsed = 0f
    val visiting: Boolean get() = elapsed > 0f

    fun interrupt() {
        if (visiting) wait = 18f
        elapsed = 0f
        box.setEmpty()
    }

    fun advance(delta: Float, allowed: Boolean): Boolean {
        if (!loaded || !allowed) {
            if (visiting) interrupt()
            return false
        }
        val dt = delta.coerceIn(0f, .1f)
        wait -= dt
        if (wait > 0f) return false
        elapsed += dt
        if (elapsed >= 2.64f) {
            interrupt()
            wait = 55f
        }
        return visiting
    }

    fun select(id: String?, daily: DailyRoutine?): Unit {
        val next: Decoration? = id?.let(DecorationCatalog::desktop)
        if (next == item) return
        loading?.cancel()
        interrupt()
        wait = 5f
        art = null
        item = next
        daily?.hasSurroundings = next != null
        balance = if (next?.balanceToy != null) BalanceToyPainter() else null
        if (next != null && balance == null) loading = scope.launch {
            val bitmap: Bitmap? = Home3dArtwork.loadPreview(context, pet, next.id)
            if (item == next) art = bitmap
        }
    }

    fun contains(x: Float, y: Float): Boolean = box.contains(x, y)

    fun targetBounds(): RectF = RectF(box)

    fun draw(canvas: Canvas, daily: DailyRoutine?, size: Float, left: Boolean, baseline: Float): Unit {
        box.setEmpty()
        if (daily?.showingDiscovery != true && !visiting) return
        val seconds = daily?.inspectionTime ?: elapsed
        val time: Float = seconds * .5f
        val amount: Float = DiscoveryPainter.envelope(time)
        if (amount <= 0f) return
        val width: Float = size * .34f
        val side: Float = if (left) -1f else 1f
        val reach = if (daily == null) .54f else .435f
        val x: Float = canvas.width / 2f + side * minOf(size * reach, canvas.width / 2f - width / 2f - 2f)
        val floor: Float = minOf(canvas.height / 2f + baseline, canvas.height - 3f)
        val bitmap: Bitmap? = art
        val selected: Decoration? = item
        val toy = selected?.balanceToy
        if (toy != null) {
            box.set(x - width * .5f, floor - width, x + width * .5f, floor)
            balance?.visit(canvas, box, toy, seconds, side, amount)
            if (amount < .5f) box.setEmpty()
        } else if (bitmap != null && selected != null) {
            val scale: Float = width / maxOf(bitmap.width, bitmap.height)
            val radius: Float = bitmap.width * scale * .5f
            box.set(x - radius, floor - bitmap.height * scale, x + radius, floor)
            canvas.save()
            val glowRadius: Float = minOf(x, canvas.width - x, canvas.height - box.centerY(), box.width())
            DiscoveryPainter.animateObject(canvas, selected.kind, box, time, glowRadius)
            paint.alpha = (255f * amount).toInt()
            canvas.drawBitmap(bitmap, null, box, paint)
            canvas.restore()
            if (amount < .5f) box.setEmpty()
        }
        DiscoveryPainter.draw(canvas, pet, x, floor - width, width, -side, time)
    }
}
