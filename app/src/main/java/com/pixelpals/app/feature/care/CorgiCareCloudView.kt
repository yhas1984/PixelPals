package com.pixelpals.app.feature.care

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.CompanionPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.sin

/** All care controls exist in the view tree; unavailable ones are dimmed.
 * Labels are spoken, never drawn. */
internal class CorgiCareCloudView(
    context: Context,
    pet: PetType,
    actions: List<CareSceneAction>,
    unavailableActions: Set<CareSceneAction> = emptySet(),
    private val onAction: (CareSceneAction) -> Unit,
    private val onDismiss: () -> Unit,
) : FrameLayout(context) {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline: Path = Path()
    private val surface: Int = ContextCompat.getColor(context, R.color.surface_base)
    private val stroke: Int = ContextCompat.getColor(context, R.color.stroke_soft)
    private var tailX: Float = dp(76).toFloat()
    private var tailAtTop: Boolean = false
    private var visibleActions: List<CareSceneAction> = emptyList()
    private var unavailableActions: Set<CareSceneAction> = emptySet()
    private var suggestion: CareSceneAction? = null
    private val reduceMotion: Boolean = CompanionPreferences(context).reducedMotion
    private val controls: Map<CareSceneAction, CloudActionView> = CareSceneAction.entries.associateWith { action ->
        CloudActionView(context, action, pet, reduceMotion).apply { setOnClickListener { onAction(action) } }
    }
    private val animation: Runnable = object : Runnable {
        override fun run(): Unit {
            if (!isAttachedToWindow || reduceMotion || !ValueAnimator.areAnimatorsEnabled()) return
            for (index: Int in 0 until childCount) getChildAt(index).invalidate()
            postDelayed(this, 50L)
        }
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
        updateActions(actions, unavailableActions)
    }

    fun suggest(action: CareSceneAction?) {
        suggestion = action
        controls.forEach { (key, control) -> control.setUnavailable(key in unavailableActions, key == action) }
    }

    fun updateActions(actions: List<CareSceneAction>, unavailable: Set<CareSceneAction> = emptySet()): Unit {
        if (visibleActions == actions && unavailableActions == unavailable) return
        unavailableActions = unavailable
        controls.forEach { (action, control) -> control.setUnavailable(action in unavailable, action == suggestion) }
        controls.filterKeys { it !in actions }.values.forEach { removeView(it) }
        visibleActions = actions.toList()
        actions.forEachIndexed { index, action ->
            val control: View = controls.getValue(action)
            if (control.parent == null) addView(control, index)
            val rowCount: Int = minOf(3, actions.size - index / 3 * 3)
            control.layoutParams = LayoutParams(dp(48), dp(48)).apply {
                leftMargin = dp(4 + (3 - rowCount) * 24 + index % 3 * 48)
                topMargin = dp((if (tailAtTop) 30 else 10) + index / 3 * 48)
            }
        }
        invalidate()
    }

    fun pointTo(x: Float, fromTop: Boolean, viewportWidth: Int = width): Unit {
        val nextX = x.coerceIn(dp(12).toFloat(), (viewportWidth - dp(12)).coerceAtLeast(dp(12)).toFloat())
        if (tailX == nextX && tailAtTop == fromTop) return
        tailX = nextX
        if (tailAtTop != fromTop) {
            tailAtTop = fromTop
            for (index: Int in 0 until childCount) {
                val params: LayoutParams = getChildAt(index).layoutParams as LayoutParams
                params.topMargin = dp((if (fromTop) 30 else 10) + index / 3 * 48)
                getChildAt(index).layoutParams = params
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        val w: Float = width.toFloat()
        val h: Float = dp(114).toFloat()
        canvas.save()
        if (tailAtTop) canvas.translate(0f, dp(20).toFloat())
        outline.reset()
        // Keep the 44 dp suggestion ring inside every lobe, including the two upper corners.
        outline.moveTo(w * .34f, h * .10f)
        outline.cubicTo(w * .18f, -h * .05f, -w * .05f, h * .13f, w * .04f, h * .50f)
        outline.cubicTo(-w * .05f, h * .84f, w * .13f, h * 1.07f, w * .34f, h * .92f)
        outline.cubicTo(w * .43f, h * 1.01f, w * .57f, h * 1.01f, w * .66f, h * .92f)
        outline.cubicTo(w * .87f, h * 1.07f, w * 1.05f, h * .84f, w * .96f, h * .50f)
        outline.cubicTo(w * 1.05f, h * .13f, w * .82f, -h * .05f, w * .66f, h * .10f)
        outline.cubicTo(w * .57f, -h * .02f, w * .43f, -h * .02f, w * .34f, h * .10f)
        outline.close()
        paint.color = surface
        paint.style = Paint.Style.FILL
        canvas.drawPath(outline, paint)
        paint.color = stroke
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = context.resources.displayMetrics.density
        canvas.drawPath(outline, paint)
        val dotY: Float = if (tailAtTop) -dp(5).toFloat() else h + dp(5)
        drawDot(canvas, tailX, dotY, dp(4).toFloat())
        drawDot(canvas, tailX + dp(3), if (tailAtTop) -dp(15).toFloat() else h + dp(15), dp(2).toFloat())
        canvas.restore()
    }

    private fun drawDot(canvas: Canvas, x: Float, y: Float, radius: Float): Unit {
        paint.color = surface
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x, y, radius, paint)
        paint.color = stroke
        paint.style = Paint.Style.STROKE
        canvas.drawCircle(x, y, radius, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) { onDismiss(); return true }
        if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onAttachedToWindow(): Unit { super.onAttachedToWindow(); post(animation) }
    override fun onDetachedFromWindow(): Unit { removeCallbacks(animation); super.onDetachedFromWindow() }
    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
}

private class CloudActionView(
    context: Context,
    private val action: CareSceneAction,
    private val pet: PetType,
    private val reduceMotion: Boolean,
) : View(context) {
    private val painter: CarePropPainter = CarePropPainter()
    private val iconPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var icon: Bitmap? = null
    private var loadJob: Job? = null
    init {
        contentDescription = context.getString(when (action) {
            CareSceneAction.FEED -> R.string.action_feed
            CareSceneAction.PLAY -> R.string.action_play
            CareSceneAction.PET -> R.string.care_scene_pet
            CareSceneAction.CLEAN -> R.string.action_clean
            CareSceneAction.REST -> R.string.action_rest
            CareSceneAction.MEDICINE -> R.string.action_medicine
        })
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        background = RippleDrawable(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.surface_tinted)),
            null, GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) })
    }

    override fun onAttachedToWindow(): Unit {
        super.onAttachedToWindow()
        if (icon != null || !PetCare3dPreview.enabled(pet)) return
        loadJob = CoroutineScope(Dispatchers.Main.immediate).launch {
            icon = PetCare3dPreview.loadControlIcon(context, pet, action)
            invalidate()
        }
    }

    override fun onDetachedFromWindow(): Unit {
        loadJob?.cancel()
        loadJob = null
        super.onDetachedFromWindow()
    }

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.brand_primary)
        strokeWidth = resources.displayMetrics.density * 2f
    }

    fun setUnavailable(unavailable: Boolean, suggested: Boolean): Unit {
        alpha = if (unavailable) 0.60f else 1f
        contentDescription = context.getString(
            if (unavailable && action == CareSceneAction.MEDICINE)
                R.string.care_scene_medicine_unavailable
            else when (action) {
                CareSceneAction.FEED -> R.string.action_feed
                CareSceneAction.PLAY -> R.string.action_play
                CareSceneAction.PET -> R.string.care_scene_pet
                CareSceneAction.CLEAN -> R.string.action_clean
                CareSceneAction.REST -> R.string.action_rest
                CareSceneAction.MEDICINE -> R.string.action_medicine
            })
        isActivated = suggested && !unavailable
        if (isActivated) contentDescription = context.getString(R.string.invite_suggestion, contentDescription)
        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence = "android.widget.Button"

    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        val phase: Float = if (!reduceMotion && ValueAnimator.areAnimatorsEnabled())
            sin(SystemClock.uptimeMillis() / 340f + action.ordinal * 1.5f) else 0f
        // Leave air between the suggestion ring and the hand's cuff, bubbles and
        // bouncing toys. Keep the 48 dp hit target and the ordinary icon unchanged.
        val size: Float = minOf(width, height) * if (isActivated) .68f else .76f
        val travel = if (isActivated) phase * .45f else phase
        canvas.save()
        val x: Float = width / 2f
        val y: Float = height / 2f
        if (isActivated) canvas.drawCircle(x, y, minOf(x, y) - ring.strokeWidth, ring)
        when (action) {
            CareSceneAction.FEED -> canvas.rotate(phase * 5f, x, y)
            CareSceneAction.PLAY -> canvas.translate(0f, travel * size * .08f)
            CareSceneAction.PET -> canvas.rotate(phase * 12f, x, if (isActivated) y else y + size * .35f)
            CareSceneAction.CLEAN -> canvas.translate(travel * size * .07f, 0f)
            CareSceneAction.REST -> canvas.scale(1f, 1f + travel * .06f, x, y)
            CareSceneAction.MEDICINE -> canvas.rotate(phase * 7f, x, y)
        }
        val bitmap: Bitmap? = icon
        if (bitmap != null) {
            PetCare3dPreview.drawFitted(canvas, bitmap, RectF(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f), iconPaint, bottomAligned = false)
        } else {
            painter.draw(canvas, action, x, y, size, pet = pet)
        }
        canvas.restore()
    }
}
