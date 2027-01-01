package com.pixelpals.app.feature.evolution

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.evolution.EvolutionTimeline
import com.pixelpals.app.feature.home.CompanionPreferences
import java.util.Random
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Text bundle for the cutscene, resolved by the Activity from localized resources. */
internal data class EvolutionCopy(
    val petName: String,
    val stageBabyText: String,
    val stageAdultText: String,
    val grownTitle: String,
    val grownSubtitle: String,
    val unlockedBadge: String,
    val contentDescription: String,
    val grownContentDescription: String,
) {
    companion object {
        fun create(context: Context, petName: String, pet: PetType? = null): EvolutionCopy {
            val babyStage: String = context.getString(
                pet?.let { PetStageVisuals.stageLabel(it, PetStage.BABY) } ?: R.string.evolution_stage_baby,
            )
            val adultStage: String = context.getString(
                pet?.let { PetStageVisuals.stageLabel(it, PetStage.ADULT) } ?: R.string.evolution_stage_adult,
            )
            return EvolutionCopy(
                petName = petName,
                stageBabyText = context.getString(R.string.evolution_stage_pill_format, petName, babyStage),
                stageAdultText = context.getString(R.string.evolution_stage_pill_format, petName, adultStage),
                grownTitle = context.getString(R.string.evolution_grown_title, petName),
                grownSubtitle = context.getString(R.string.evolution_grown_subtitle),
                unlockedBadge = context.getString(R.string.evolution_unlocked_badge),
                contentDescription = context.getString(R.string.evolution_content_description, petName),
                grownContentDescription = context.getString(R.string.evolution_grown_content_description, petName),
            )
        }
    }
}

/**
 * Canvas cutscene that grows a companion from BABY to ADULT.
 *
 * Purely presentational: the Activity/ViewModel owns validation, persistence and results.
 * The timeline is paused while the Activity is paused or the window is hidden so playback
 * never advances in the background, and it can play at most once per View instance.
 */
internal class EvolutionCutsceneView(
    context: Context,
    copy: EvolutionCopy,
) : View(context) {
    var onFinished: (() -> Unit)? = null

    private val preferences: CompanionPreferences = CompanionPreferences(context)
    private val reducedMotion: Boolean =
        !ValueAnimator.areAnimatorsEnabled() || preferences.reducedMotion
    private val durationMs: Long = EvolutionTimeline.durationMs(reducedMotion)

    private var copy: EvolutionCopy = copy

    private val ink: Int = Color.parseColor("#3A1E17")
    private val inkSoft: Int = Color.parseColor("#6F4B37")
    private val gold: Int = Color.parseColor("#F0A64B")
    private val goldLight: Int = Color.parseColor("#FFE4AE")
    private val cream: Int = Color.parseColor("#FFF4DE")
    private val pink: Int = Color.parseColor("#E8A49E")
    private val bgTop: Int = Color.parseColor("#FFF8EE")
    private val bgMid: Int = Color.parseColor("#F8E7D2")
    private val bgBottom: Int = Color.parseColor("#ECD4B8")
    private val sparkPalette: IntArray = intArrayOf(Color.WHITE, goldLight, gold, pink, cream)

    private val sparkPath: Path = Path().apply {
        moveTo(0f, -1f)
        lineTo(0.22f, -0.22f)
        lineTo(1f, 0f)
        lineTo(0.22f, 0.22f)
        lineTo(0f, 1f)
        lineTo(-0.22f, 0.22f)
        lineTo(-1f, 0f)
        lineTo(-0.22f, -0.22f)
        close()
    }

    private val glowShader: RadialGradient = RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(Color.argb(255, 255, 247, 230), Color.argb(145, 255, 217, 164), Color.argb(0, 255, 217, 164)),
        floatArrayOf(0f, 0.42f, 1f),
        Shader.TileMode.CLAMP,
    )

    private val backgroundPaint: Paint = Paint()
    private val vignettePaint: Paint = Paint()
    private val shadowPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = glowShader }
    private val petPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val particlePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val flashPaint: Paint = Paint()
    private val pillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pillStrokePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val labelPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = ink
    }
    private val titlePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        color = ink
    }
    private val subtitlePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = inkSoft
    }
    private val badgeFillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeStrokePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = gold
    }
    private val badgeTextPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = ink
    }

    private val twoPi: Float = (Math.PI * 2.0).toFloat()
    private val random: Random = Random(20261215L)
    private val orbitSparks: List<Spark> = List(26) {
        Spark(
            angle = random.nextFloat() * twoPi,
            radius = 0.33f + random.nextFloat() * 0.22f,
            size = 0.010f + random.nextFloat() * 0.014f,
            turn = 0.75f + random.nextFloat() * 1.25f,
            color = sparkPalette[random.nextInt(sparkPalette.size)],
        )
    }
    private val burstSparks: List<Spark> = List(42) {
        Spark(
            angle = random.nextFloat() * twoPi,
            radius = 0.24f + random.nextFloat() * 0.34f,
            size = 0.008f + random.nextFloat() * 0.014f,
            turn = 0f,
            color = sparkPalette[random.nextInt(sparkPalette.size)],
            drift = -0.05f + random.nextFloat() * 0.22f,
        )
    }
    private val ambientMotes: List<Mote> = List(22) {
        Mote(
            x = 0.08f + random.nextFloat() * 0.84f,
            y = 0.18f + random.nextFloat() * 0.62f,
            radius = 0.0025f + random.nextFloat() * 0.005f,
            phase = random.nextFloat() * twoPi,
            speed = 0.7f + random.nextFloat() * 1.4f,
            color = sparkPalette[random.nextInt(sparkPalette.size)],
        )
    }

    private var babyBitmap: Bitmap? = null
    private var adultBitmap: Bitmap? = null
    private var spriteSize: Float = 0f
    private var groundY: Float = 0f
    private var centerX: Float = 0f
    private var labelCenterY: Float = 0f
    private var labelHeight: Float = 0f
    private var titleBaseline: Float = 0f
    private var subtitleBaseline: Float = 0f
    private val petRect: RectF = RectF()
    private val pillRect: RectF = RectF()
    private val badgeRect: RectF = RectF()

    private var isPlaying: Boolean = false
    private var isCompleted: Boolean = false
    private var isPaused: Boolean = false
    private var pausedByLifecycle: Boolean = false
    private var pausedByWindow: Boolean = false
    private var hasStarted: Boolean = false
    private var elapsedBeforeMs: Long = 0L
    private var frameStartMs: Long = 0L
    private var hasFiredRevealHaptic: Boolean = false

    private val frame: Runnable = object : Runnable {
        override fun run() {
            if (!isPlaying || isPaused || isCompleted) return
            if (!isAttachedToWindow || windowVisibility != VISIBLE) {
                // Never let elapsed time include time spent detached or behind another window.
                pauseInternal()
                return
            }
            val elapsedMs: Long = currentElapsedMs()
            if (!reducedMotion && !hasFiredRevealHaptic && elapsedMs >= EvolutionTimeline.REVEAL_MS) {
                hasFiredRevealHaptic = true
                if (preferences.haptics) {
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
            }
            if (elapsedMs >= durationMs) {
                finishPlayback()
                return
            }
            invalidate()
            postOnAnimation(this)
        }
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        pillStrokePaint.color = ink
        flashPaint.color = Color.parseColor("#FFF8EA")
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = copy.contentDescription
    }

    /** Updates the localized copy (for example once the pet nickname is loaded). */
    fun setCopy(copy: EvolutionCopy) {
        if (this.copy == copy) return
        this.copy = copy
        if (width > 0 && height > 0) {
            updateTextMetrics(width.toFloat(), height.toFloat())
        }
        invalidate()
    }

    fun setSprites(baby: Bitmap, adult: Bitmap) {
        babyBitmap = baby
        adultBitmap = adult
        invalidate()
    }

    /** Starts playback at most once per View instance. */
    fun play() {
        if (hasStarted || isCompleted) return
        hasStarted = true
        elapsedBeforeMs = 0L
        isPlaying = true
        isCompleted = false
        isPaused = false
        pausedByWindow = false
        hasFiredRevealHaptic = false
        invalidate()
        if (isAttachedToWindow && windowVisibility == VISIBLE && !pausedByLifecycle) {
            frameStartMs = SystemClock.uptimeMillis()
            postOnAnimation(frame)
        } else {
            // Wait for attach/visibility/resume; the first frame must not burn elapsed time.
            isPaused = true
        }
    }

    /** Jumps to the final adult frame without invoking [onFinished]. */
    fun showFinalFrame() {
        removeCallbacks(frame)
        hasStarted = true
        isPlaying = false
        isPaused = false
        isCompleted = true
        elapsedBeforeMs = durationMs
        invalidate()
    }

    /** Skips to the final adult frame and fires [onFinished]. Returns false if not playing. */
    fun skip(): Boolean {
        if (!isPlaying || isCompleted) return false
        hasFiredRevealHaptic = true
        finishPlayback()
        return true
    }

    fun pause() {
        pausedByLifecycle = true
        pauseInternal()
    }

    fun resume() {
        pausedByLifecycle = false
        if (windowVisibility == VISIBLE) resumeInternal()
    }

    fun stop() {
        removeCallbacks(frame)
        isPlaying = false
    }

    private fun pauseInternal() {
        if (!isPlaying || isCompleted || isPaused) return
        elapsedBeforeMs = currentElapsedMs()
        removeCallbacks(frame)
        isPaused = true
    }

    private fun resumeInternal() {
        if (!isPlaying || isCompleted || !isPaused || pausedByLifecycle || pausedByWindow) return
        if (!isAttachedToWindow || windowVisibility != VISIBLE) return
        frameStartMs = SystemClock.uptimeMillis()
        isPaused = false
        postOnAnimation(frame)
    }

    private fun currentElapsedMs(): Long {
        if (!isPlaying || isPaused) return elapsedBeforeMs.coerceIn(0L, durationMs)
        return (elapsedBeforeMs + (SystemClock.uptimeMillis() - frameStartMs)).coerceIn(0L, durationMs)
    }

    private fun finishPlayback() {
        if (isCompleted) return
        isPlaying = false
        isPaused = false
        pausedByLifecycle = false
        pausedByWindow = false
        isCompleted = true
        elapsedBeforeMs = durationMs
        removeCallbacks(frame)
        invalidate()
        onFinished?.invoke()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isPlaying || isCompleted) return
        if (isPaused) {
            if (!pausedByLifecycle && !pausedByWindow) resumeInternal()
        } else {
            frameStartMs = SystemClock.uptimeMillis()
            if (windowVisibility == VISIBLE) postOnAnimation(frame)
        }
    }

    override fun onDetachedFromWindow() {
        if (isPlaying && !isCompleted) {
            elapsedBeforeMs = currentElapsedMs()
            removeCallbacks(frame)
            isPaused = true
        }
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            pausedByWindow = false
            if (!pausedByLifecycle) resumeInternal()
        } else {
            pausedByWindow = true
            pauseInternal()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val widthPx: Float = w.toFloat()
        val heightPx: Float = h.toFloat()
        val minDim: Float = min(widthPx, heightPx)
        spriteSize = min(widthPx * 0.88f, heightPx * 0.50f)
        groundY = heightPx * 0.80f
        centerX = widthPx / 2f
        labelCenterY = heightPx * 0.07f
        updateTextMetrics(widthPx, heightPx)
        badgeStrokePaint.strokeWidth = minDim * 0.003f
        pillStrokePaint.strokeWidth = minDim * 0.003f
        ringPaint.strokeWidth = minDim * 0.0045f
        backgroundPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            heightPx,
            intArrayOf(bgTop, bgMid, bgBottom),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        vignettePaint.shader = RadialGradient(
            centerX,
            groundY - spriteSize * 0.38f,
            max(widthPx, heightPx) * 0.78f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(96, 58, 30, 23)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun updateTextMetrics(widthPx: Float, heightPx: Float) {
        val minDim: Float = min(widthPx, heightPx)
        val fontScale: Float = resources.configuration.fontScale.coerceIn(1f, 1.4f)
        val maxTitleWidth: Float = widthPx * 0.86f
        val maxLabelWidth: Float = widthPx * 0.78f
        val maxBadgeWidth: Float = widthPx * 0.68f

        labelPaint.textSize = minDim * 0.034f * fontScale
        val rawLabelWidth: Float = max(
            labelPaint.measureText(copy.stageBabyText),
            labelPaint.measureText(copy.stageAdultText),
        )
        if (rawLabelWidth > maxLabelWidth && rawLabelWidth > 0f) {
            labelPaint.textSize = (labelPaint.textSize * maxLabelWidth / rawLabelWidth)
                .coerceAtLeast(minDim * 0.020f)
        }
        labelHeight = labelPaint.textSize + minDim * 0.028f
        val labelWidth: Float = max(
            labelPaint.measureText(copy.stageBabyText),
            labelPaint.measureText(copy.stageAdultText),
        )
        val pillWidth: Float = min(widthPx * 0.94f, labelWidth + labelHeight * 0.85f)
        pillRect.set(
            centerX - pillWidth / 2f,
            labelCenterY - labelHeight / 2f,
            centerX + pillWidth / 2f,
            labelCenterY + labelHeight / 2f,
        )

        titlePaint.textSize = minDim * 0.064f * fontScale
        fitWidth(titlePaint, copy.grownTitle, maxTitleWidth, minDim * 0.030f)
        titleBaseline = pillRect.bottom + titlePaint.textSize * 1.75f
        subtitlePaint.textSize = minDim * 0.032f * fontScale
        fitWidth(subtitlePaint, copy.grownSubtitle, maxTitleWidth, minDim * 0.020f)
        subtitleBaseline = titleBaseline + subtitlePaint.textSize * 1.55f

        badgeTextPaint.textSize = minDim * 0.029f * fontScale
        fitWidth(badgeTextPaint, copy.unlockedBadge, maxBadgeWidth, minDim * 0.018f)
        val badgeHeight: Float = badgeTextPaint.textSize * 2.1f
        val badgeWidth: Float = badgeTextPaint.measureText(copy.unlockedBadge) + badgeHeight * 1.5f
        val badgeCenterY: Float = subtitleBaseline + badgeHeight * 1.25f
        badgeRect.set(
            centerX - badgeWidth / 2f,
            badgeCenterY - badgeHeight / 2f,
            centerX + badgeWidth / 2f,
            badgeCenterY + badgeHeight / 2f,
        )
    }

    private fun fitWidth(paint: Paint, text: String, maxWidth: Float, minimum: Float) {
        val measured: Float = paint.measureText(text)
        if (measured > maxWidth && measured > 0f) {
            paint.textSize = (paint.textSize * maxWidth / measured).coerceAtLeast(minimum)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val widthPx: Float = width.toFloat()
        val heightPx: Float = height.toFloat()
        val rawElapsedMs: Long = currentElapsedMs()
        val elapsedMs: Long = if (reducedMotion) {
            EvolutionTimeline.reducedElapsed(rawElapsedMs)
        } else {
            EvolutionTimeline.elapsed(rawElapsedMs)
        }
        drawBackground(canvas, widthPx, heightPx, elapsedMs)
        drawMotes(canvas, widthPx, heightPx, elapsedMs)
        drawGlow(canvas, elapsedMs)
        drawRings(canvas, elapsedMs)
        drawPet(canvas, elapsedMs)
        drawTrailSparks(canvas, elapsedMs)
        if (!reducedMotion) {
            drawFlash(canvas, widthPx, heightPx, elapsedMs)
        }
        drawLabels(canvas, elapsedMs)
    }

    private fun drawBackground(canvas: Canvas, widthPx: Float, heightPx: Float, elapsedMs: Long) {
        canvas.drawRect(0f, 0f, widthPx, heightPx, backgroundPaint)
        val charge: Float = if (reducedMotion) 0f else EvolutionTimeline.chargeProgress(elapsedMs)
        vignettePaint.alpha = (150f + 50f * charge).toInt().coerceIn(120, 220)
        canvas.drawRect(0f, 0f, widthPx, heightPx, vignettePaint)
    }

    private fun drawMotes(canvas: Canvas, widthPx: Float, heightPx: Float, elapsedMs: Long) {
        if (reducedMotion) return
        val minDim: Float = min(widthPx, heightPx)
        val seconds: Float = elapsedMs / 1000f
        val boost: Float = when {
            elapsedMs >= EvolutionTimeline.CELEBRATION_START_MS -> 1.35f
            elapsedMs >= EvolutionTimeline.REVEAL_MS -> 1.15f
            else -> 1f
        }
        for (mote in ambientMotes) {
            val twinkle: Float = 0.5f + 0.5f * sin(seconds * mote.speed * twoPi + mote.phase)
            val alpha: Float = ((0.10f + 0.24f * twinkle) * boost).coerceIn(0f, 1f)
            val radiusPx: Float = max(1.5f, minDim * mote.radius * (0.7f + 0.5f * twinkle) * (0.9f + 0.15f * boost))
            particlePaint.color = mote.color
            particlePaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(mote.x * widthPx, mote.y * heightPx, radiusPx, particlePaint)
        }
        particlePaint.alpha = 255
    }

    private fun drawGlow(canvas: Canvas, elapsedMs: Long) {
        if (reducedMotion) {
            val fade: Float = EvolutionTimeline.reducedFadeInAlpha(elapsedMs)
            val blend: Float = EvolutionTimeline.reducedAdultBlend(elapsedMs)
            val alpha: Float = ((0.14f + 0.30f * blend) * fade).coerceIn(0f, 1f)
            drawGlowCircle(
                canvas,
                centerX,
                groundY - spriteSize * 0.45f,
                spriteSize * (0.72f + 0.22f * blend),
                alpha,
            )
            return
        }
        val fadeIn: Float = EvolutionTimeline.fadeInAlpha(elapsedMs)
        val isAdult: Boolean = EvolutionTimeline.isAdult(elapsedMs)
        val charge: Float = EvolutionTimeline.chargeProgress(elapsedMs)
        val glowAlpha: Float
        val radiusFactor: Float
        if (isAdult) {
            val afterMs: Float = (elapsedMs - EvolutionTimeline.REVEAL_MS).coerceAtLeast(0L).toFloat()
            val settle: Float = EvolutionTimeline.settleProgress(elapsedMs)
            val celebrationPulse: Float = pulseAt(
                elapsedMs,
                EvolutionTimeline.CELEBRATION_START_MS,
                CELEBRATION_GLOW_MS,
            )
            glowAlpha = (0.20f + 0.65f * exp(-afterMs / 600f) + 0.28f * celebrationPulse).coerceIn(0f, 1f)
            radiusFactor = 0.94f - 0.06f * settle
        } else {
            val pulse: Float = EvolutionTimeline.chargePulse(elapsedMs)
            glowAlpha = ((0.14f + 0.48f * smooth(charge) + 0.24f * pulse) * fadeIn).coerceIn(0f, 1f)
            radiusFactor = 0.70f + 0.28f * charge
        }
        drawGlowCircle(canvas, centerX, groundY - spriteSize * 0.45f, spriteSize * radiusFactor, glowAlpha)
    }

    private fun drawGlowCircle(canvas: Canvas, x: Float, y: Float, radius: Float, alpha: Float) {
        if (alpha <= 0.001f || radius <= 0f) return
        glowPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        canvas.drawCircle(0f, 0f, 1f, glowPaint)
        canvas.restore()
        glowPaint.alpha = 255
    }

    private fun drawRings(canvas: Canvas, elapsedMs: Long) {
        if (reducedMotion || !EvolutionTimeline.isAdult(elapsedMs)) return
        val afterRevealMs: Float = (elapsedMs - EvolutionTimeline.REVEAL_MS).toFloat()
        drawRingWave(canvas, afterRevealMs, 1f)
        val afterCelebrationMs: Float = (elapsedMs - EvolutionTimeline.CELEBRATION_START_MS).toFloat()
        if (afterCelebrationMs >= 0f) {
            drawRingWave(canvas, afterCelebrationMs, 0.78f)
        }
    }

    private fun drawRingWave(canvas: Canvas, afterMs: Float, intensity: Float) {
        for (index in 0..1) {
            val progress: Float = ((afterMs - index * 140f) / 820f).coerceIn(0f, 1f)
            if (progress <= 0f || progress >= 1f) continue
            val radiusX: Float = spriteSize * (0.26f + 0.72f * smooth(progress))
            val radiusY: Float = radiusX * 0.28f
            ringPaint.color = gold
            ringPaint.alpha = ((1f - progress) * 140f * intensity).toInt().coerceIn(0, 255)
            canvas.drawOval(centerX - radiusX, groundY - radiusY, centerX + radiusX, groundY + radiusY, ringPaint)
        }
    }

    private fun drawPet(canvas: Canvas, elapsedMs: Long) {
        if (reducedMotion) {
            drawPetReduced(canvas, elapsedMs)
            return
        }
        val fadeIn: Float = EvolutionTimeline.fadeInAlpha(elapsedMs)
        if (!EvolutionTimeline.isAdult(elapsedMs)) {
            val baby: Bitmap = babyBitmap ?: return
            val charge: Float = EvolutionTimeline.chargeProgress(elapsedMs)
            val chargePulse: Float = EvolutionTimeline.chargePulse(elapsedMs)
            val intro: Float = 0.94f + 0.06f * fadeIn
            val introHop: Float = pulseAt(elapsedMs, INTRO_HOP_START_MS, INTRO_HOP_DURATION_MS)
            val windUpProgress: Float = (
                (elapsedMs - (EvolutionTimeline.REVEAL_MS - WIND_UP_MS)).toFloat() / WIND_UP_MS.toFloat()
            ).coerceIn(0f, 1f)
            val windUp: Float = smooth(windUpProgress)
            val breath: Float = 1f + 0.010f * sin((elapsedMs / 1400f) * twoPi + 0.5f)
            val scaleX: Float = intro * breath * (1f + 0.028f * chargePulse + 0.032f * windUp - 0.008f * introHop)
            val scaleY: Float = intro * breath * (1f - 0.040f * chargePulse - 0.060f * windUp + 0.022f * introHop)
            val lift: Float = -spriteSize * (0.030f * introHop + 0.016f * chargePulse)
            val rotation: Float = 1.1f * sin((elapsedMs / 1600f) * twoPi + 0.7f)
            drawShadow(canvas, scaleX, fadeIn, (-lift / spriteSize).coerceAtLeast(0f))
            drawPetBitmap(canvas, baby, scaleX, scaleY, lift, fadeIn, rotation)
        } else {
            val adult: Bitmap = adultBitmap ?: return
            val settle: Float = EvolutionTimeline.settleProgress(elapsedMs)
            val afterMs: Float = (elapsedMs - EvolutionTimeline.REVEAL_MS).toFloat()
            val overshoot: Float = 0.09f * exp(-4.8f * settle) * cos(9.4f * settle)
            val breath: Float = 1f + 0.006f * sin((afterMs / 1500f) * twoPi)
            val celebrationHop: Float = pulseAt(
                elapsedMs,
                EvolutionTimeline.CELEBRATION_START_MS + CELEBRATION_HOP_DELAY_MS,
                CELEBRATION_HOP_DURATION_MS,
            )
            val base: Float = ADULT_REST_SCALE * breath
            val scaleX: Float = base + overshoot - 0.010f * celebrationHop
            val scaleY: Float = base + overshoot * 0.75f + 0.020f * celebrationHop
            val lift: Float = -spriteSize * 0.028f * celebrationHop
            val rotation: Float = 0.9f * sin((afterMs / 2000f) * twoPi)
            drawShadow(canvas, scaleX, 1f, (-lift / spriteSize).coerceAtLeast(0f))
            drawPetBitmap(canvas, adult, scaleX, scaleY, lift, 1f, rotation)
        }
    }

    private fun drawPetReduced(canvas: Canvas, elapsedMs: Long) {
        val fadeIn: Float = EvolutionTimeline.reducedFadeInAlpha(elapsedMs)
        val blend: Float = EvolutionTimeline.reducedAdultBlend(elapsedMs)
        drawShadow(canvas, ADULT_REST_SCALE, fadeIn, 0f)
        val baby: Bitmap? = babyBitmap
        if (baby != null) {
            drawPetBitmap(canvas, baby, 1f, 1f, 0f, fadeIn * (1f - blend))
        }
        val adult: Bitmap? = adultBitmap
        if (adult != null) {
            drawPetBitmap(canvas, adult, ADULT_REST_SCALE, ADULT_REST_SCALE, 0f, blend)
        }
    }

    private fun drawShadow(canvas: Canvas, scaleX: Float, alpha: Float, liftNorm: Float) {
        if (alpha <= 0.001f) return
        val shadowWidth: Float = spriteSize * 0.64f * scaleX * (1f - 0.30f * liftNorm)
        val shadowHeight: Float = spriteSize * 0.095f
        val shadowCenterY: Float = groundY + shadowHeight * 0.12f
        shadowPaint.color = ink
        shadowPaint.alpha = (0.16f * alpha * (1f - 0.35f * liftNorm) * 255f).toInt().coerceIn(0, 255)
        canvas.drawOval(
            centerX - shadowWidth / 2f,
            shadowCenterY - shadowHeight / 2f,
            centerX + shadowWidth / 2f,
            shadowCenterY + shadowHeight / 2f,
            shadowPaint,
        )
        shadowPaint.alpha = 255
    }

    private fun drawPetBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        scaleX: Float,
        scaleY: Float,
        lift: Float,
        alpha: Float,
        rotationDeg: Float = 0f,
    ) {
        if (alpha <= 0.001f) return
        val scaledWidth: Float = spriteSize * scaleX
        val scaledHeight: Float = spriteSize * scaleY
        val bottom: Float = groundY + lift
        petRect.set(centerX - scaledWidth / 2f, bottom - scaledHeight, centerX + scaledWidth / 2f, bottom)
        petPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.save()
        if (rotationDeg != 0f) {
            canvas.rotate(rotationDeg, centerX, bottom)
        }
        canvas.drawBitmap(bitmap, null, petRect, petPaint)
        canvas.restore()
        petPaint.alpha = 255
    }

    private fun drawTrailSparks(canvas: Canvas, elapsedMs: Long) {
        if (reducedMotion) return
        val charge: Float = EvolutionTimeline.chargeProgress(elapsedMs)
        if (elapsedMs < EvolutionTimeline.REVEAL_MS && charge > 0f) {
            drawOrbitSparks(canvas, charge, elapsedMs)
        }
        val afterRevealMs: Long = elapsedMs - EvolutionTimeline.REVEAL_MS
        if (afterRevealMs in 0L..REVEAL_BURST_MS) {
            drawBurstSparks(canvas, afterRevealMs.toFloat(), REVEAL_BURST_MS.toFloat(), 1f, 1, 0f)
        }
        val afterCelebrationMs: Long = elapsedMs - EvolutionTimeline.CELEBRATION_START_MS
        if (afterCelebrationMs in 0L..CELEBRATION_BURST_MS) {
            drawBurstSparks(
                canvas,
                afterCelebrationMs.toFloat(),
                CELEBRATION_BURST_MS.toFloat(),
                0.82f,
                2,
                0.55f,
            )
        }
    }

    private fun drawOrbitSparks(canvas: Canvas, charge: Float, elapsedMs: Long) {
        val fadeOut: Float = 1f - smooth(
            ((elapsedMs - (EvolutionTimeline.REVEAL_MS - 160L)).toFloat() / 160f).coerceIn(0f, 1f),
        )
        val eased: Float = smooth(charge)
        val alphaBase: Float = smooth((charge * 1.25f).coerceIn(0f, 1f)) * fadeOut * 0.95f
        if (alphaBase <= 0.001f) return
        val centerY: Float = groundY - spriteSize * 0.43f
        for (spark in orbitSparks) {
            val radius: Float = spriteSize * (spark.radius - 0.16f * eased)
            val angle: Float = spark.angle + eased * (1.4f + spark.turn * 1.8f) * twoPi
            val x: Float = centerX + cos(angle) * radius
            val y: Float = centerY + sin(angle) * radius * 0.82f
            val sizePx: Float = spark.size * spriteSize * (0.65f + 0.55f * eased)
            drawSpark(canvas, x, y, sizePx, alphaBase, spark.color, angle * 57.2958f + elapsedMs * 0.08f)
        }
    }

    private fun drawBurstSparks(
        canvas: Canvas,
        afterMs: Float,
        durationMs: Float,
        intensity: Float,
        step: Int,
        angleOffset: Float,
    ) {
        val progress: Float = (afterMs / durationMs).coerceIn(0f, 1f)
        val remaining: Float = 1f - progress
        val eased: Float = 1f - remaining * remaining * remaining
        val alphaBase: Float = remaining * remaining * 0.95f * intensity
        if (alphaBase <= 0.001f) return
        val centerY: Float = groundY - spriteSize * 0.42f
        burstSparks.forEachIndexed { index, spark ->
            if (index % step != 0) return@forEachIndexed
            val angle: Float = spark.angle + angleOffset
            val radius: Float = spriteSize * spark.radius * eased
            val x: Float = centerX + cos(angle) * radius
            val y: Float = centerY + sin(angle) * radius * 0.86f + spark.drift * spriteSize * progress * progress
            val sizePx: Float = spark.size * spriteSize * (0.55f + 0.65f * remaining)
            drawSpark(canvas, x, y, sizePx, alphaBase, spark.color, angle * 57.2958f + afterMs * 0.11f)
        }
    }

    private fun drawSpark(canvas: Canvas, x: Float, y: Float, radiusPx: Float, alpha: Float, color: Int, rotationDeg: Float) {
        if (alpha <= 0.001f || radiusPx <= 0.1f) return
        particlePaint.color = color
        particlePaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotationDeg)
        canvas.scale(radiusPx, radiusPx)
        canvas.drawPath(sparkPath, particlePaint)
        canvas.restore()
        particlePaint.alpha = 255
    }

    private fun drawFlash(canvas: Canvas, widthPx: Float, heightPx: Float, elapsedMs: Long) {
        val alpha: Float = EvolutionTimeline.flashAlpha(elapsedMs)
        if (alpha <= 0.001f) return
        flashPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, widthPx, heightPx, flashPaint)
        flashPaint.alpha = 255
    }

    private fun drawLabels(canvas: Canvas, elapsedMs: Long) {
        val fadeIn: Float = if (reducedMotion) {
            EvolutionTimeline.reducedFadeInAlpha(elapsedMs)
        } else {
            EvolutionTimeline.fadeInAlpha(elapsedMs)
        }
        if (fadeIn <= 0.001f) return
        drawStagePill(canvas, elapsedMs, fadeIn)
        drawGrownTitle(canvas, elapsedMs)
        drawUnlockedBadge(canvas, elapsedMs)
    }

    private fun drawStagePill(canvas: Canvas, elapsedMs: Long, fadeIn: Float) {
        val blend: Float = if (reducedMotion) {
            EvolutionTimeline.reducedAdultBlend(elapsedMs)
        } else {
            EvolutionTimeline.stageLabelBlend(elapsedMs)
        }
        pillPaint.color = cream
        pillPaint.alpha = (fadeIn * 228f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(pillRect, labelHeight / 2f, labelHeight / 2f, pillPaint)
        pillStrokePaint.alpha = (fadeIn * 255f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(pillRect, labelHeight / 2f, labelHeight / 2f, pillStrokePaint)
        val baseline: Float = labelCenterY - (labelPaint.ascent() + labelPaint.descent()) / 2f
        val babyAlpha: Float = (1f - blend * 2f).coerceIn(0f, 1f)
        val adultAlpha: Float = (blend * 2f - 1f).coerceIn(0f, 1f)
        labelPaint.alpha = (fadeIn * babyAlpha * 255f).toInt().coerceIn(0, 255)
        if (labelPaint.alpha > 0) {
            canvas.drawText(copy.stageBabyText, centerX, baseline, labelPaint)
        }
        labelPaint.alpha = (fadeIn * adultAlpha * 255f).toInt().coerceIn(0, 255)
        if (labelPaint.alpha > 0) {
            canvas.drawText(copy.stageAdultText, centerX, baseline, labelPaint)
        }
        labelPaint.alpha = 255
    }

    private fun drawGrownTitle(canvas: Canvas, elapsedMs: Long) {
        val titleAlpha: Float = if (reducedMotion) {
            EvolutionTimeline.reducedTitleAlpha(elapsedMs)
        } else {
            EvolutionTimeline.titleAlpha(elapsedMs)
        }
        if (titleAlpha <= 0.001f) return
        val slide: Float = (1f - titleAlpha) * titlePaint.textSize * 0.35f
        val alphaInt: Int = (titleAlpha * 255f).toInt().coerceIn(0, 255)
        titlePaint.alpha = alphaInt
        canvas.drawText(copy.grownTitle, centerX, titleBaseline + slide, titlePaint)
        subtitlePaint.alpha = alphaInt
        canvas.drawText(copy.grownSubtitle, centerX, subtitleBaseline + slide * 0.7f, subtitlePaint)
        titlePaint.alpha = 255
        subtitlePaint.alpha = 255
    }

    private fun drawUnlockedBadge(canvas: Canvas, elapsedMs: Long) {
        val alpha: Float = if (reducedMotion) {
            EvolutionTimeline.reducedBadgeAlpha(elapsedMs)
        } else {
            EvolutionTimeline.celebrationProgress(elapsedMs)
        }
        if (alpha <= 0.001f) return
        val slide: Float = (1f - alpha) * badgeRect.height() * 0.40f
        val left: Float = badgeRect.left
        val right: Float = badgeRect.right
        val top: Float = badgeRect.top + slide
        val bottom: Float = badgeRect.bottom + slide
        badgeFillPaint.color = goldLight
        badgeFillPaint.alpha = (alpha * 235f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(left, top, right, bottom, badgeRect.height() / 2f, badgeRect.height() / 2f, badgeFillPaint)
        badgeStrokePaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(left, top, right, bottom, badgeRect.height() / 2f, badgeRect.height() / 2f, badgeStrokePaint)
        val baseline: Float = (top + bottom) / 2f - (badgeTextPaint.ascent() + badgeTextPaint.descent()) / 2f
        badgeTextPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawText(copy.unlockedBadge, centerX, baseline, badgeTextPaint)
        badgeTextPaint.alpha = 255
        val sparkleSize: Float = badgeRect.height() * 0.30f
        val centerY: Float = (top + bottom) / 2f
        drawSpark(canvas, left - sparkleSize * 1.25f, centerY, sparkleSize, alpha * 0.9f, gold, 0f)
        drawSpark(canvas, right + sparkleSize * 1.25f, centerY, sparkleSize * 0.85f, alpha * 0.8f, pink, 0f)
        drawSpark(canvas, right + sparkleSize * 0.30f, top - sparkleSize * 0.35f, sparkleSize * 0.60f, alpha * 0.75f, goldLight, 0f)
    }

    private fun smooth(value: Float): Float = value * value * (3f - 2f * value)

    private fun pulseAt(elapsedMs: Long, startMs: Long, durationMs: Long): Float {
        val progress: Float = ((elapsedMs - startMs).toFloat() / durationMs).coerceIn(0f, 1f)
        return sin(progress * Math.PI.toFloat()).coerceAtLeast(0f)
    }

    private companion object {
        private const val ADULT_REST_SCALE = 1.12f
        private const val INTRO_HOP_START_MS = 650L
        private const val INTRO_HOP_DURATION_MS = 650L
        private const val WIND_UP_MS = 420L
        private const val CELEBRATION_HOP_DELAY_MS = 100L
        private const val CELEBRATION_HOP_DURATION_MS = 650L
        private const val CELEBRATION_GLOW_MS = 900L
        private const val REVEAL_BURST_MS = 1400L
        private const val CELEBRATION_BURST_MS = 1100L
    }

    private data class Spark(
        val angle: Float,
        val radius: Float,
        val size: Float,
        val turn: Float,
        val color: Int,
        val drift: Float = 0f,
    )

    private data class Mote(
        val x: Float,
        val y: Float,
        val radius: Float,
        val phase: Float,
        val speed: Float,
        val color: Int,
    )
}
