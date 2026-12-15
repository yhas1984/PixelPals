package com.pixelpals.app.feature.onboarding

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CarePosePack
import com.pixelpals.app.feature.care.CareSceneRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Plays the pet's real care animation (the existing care_v1 atlas and
 * [CareSceneRenderer], petting clip on loop) inside the onboarding
 * carousel. No new assets and no redrawn sprites: the same scenes the
 * home screen uses. Only the visible page loads its atlas and animates;
 * every other page stays still, and the static sprite underneath remains
 * as the fallback until the atlas is ready or if loading fails.
 */
class OnboardingPetAnimationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val renderer = CareSceneRenderer()
    private var scope: CoroutineScope? = null
    private var loadJob: Job? = null
    private var pack: CarePosePack? = null
    private var pet: PetType? = null
    private var reducedMotion: Boolean = false
    private var active: Boolean = false
    private var controller: CareSceneController? = null
    private var lastFrameMs: Long = 0L
    private var scheduled: Boolean = false

    /** Fired once the real animation is on screen, to hide the fallback. */
    var onAnimationReady: (() -> Unit)? = null

    private val frame = object : Runnable {
        override fun run() {
            scheduled = false
            if (!active || !isAttachedToWindow || !isShown) return
            val now = SystemClock.uptimeMillis()
            val delta = if (lastFrameMs == 0L) 0L else (now - lastFrameMs).coerceAtMost(100L)
            lastFrameMs = now
            val scene = controller
            if (scene != null) {
                scene.advance(delta)
                if (scene.isComplete) controller = newScene()
            }
            invalidate()
            schedule()
        }
    }

    fun bind(pet: PetType, reducedMotion: Boolean) {
        if (this.pet == pet && this.reducedMotion == reducedMotion) return
        stop()
        this.pet = pet
        this.reducedMotion = reducedMotion
        pack = null
        controller = null
        if (active) start()
    }

    fun setActive(active: Boolean) {
        if (this.active == active) return
        this.active = active
        if (active) start() else stop()
    }

    private fun start() {
        val current = pet ?: return
        if (pack == null) {
            if (!CarePoseLoader.isAvailable(context.assets, current)) return
            val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = jobScope
            loadJob = jobScope.launch {
                val loaded = runCatching {
                    withContext(Dispatchers.IO) { CarePoseLoader.load(context.assets, current) }
                }.getOrNull() ?: return@launch
                if (pet != current || !active) return@launch
                pack = loaded
                controller = newScene()
                onAnimationReady?.invoke()
                invalidate()
                schedule()
            }
        } else {
            if (controller == null) controller = newScene()
            invalidate()
            schedule()
        }
    }

    private fun newScene(): CareSceneController? {
        val poses = pack ?: return null
        return CareSceneController(
            action = CareSceneAction.PET,
            mode = CareSceneMode.AUTOMATIC,
            timing = poses.spec.timings.getValue(CareSceneAction.PET),
        )
    }

    private fun schedule() {
        if (scheduled || reducedMotion || pack == null || !active) return
        if (!isAttachedToWindow || !isShown) return
        scheduled = true
        postOnAnimation(frame)
    }

    private fun stop() {
        removeCallbacks(frame)
        scheduled = false
        lastFrameMs = 0L
        loadJob?.cancel()
        loadJob = null
        scope?.cancel()
        scope = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active) start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val poses = pack ?: return
        // Gentle rendering, no home background: the pet alone on the
        // onboarding gradient, exactly as drawn in its care scene.
        renderer.draw(canvas, poses, controller, reducedMotion, gentle = true)
    }
}
