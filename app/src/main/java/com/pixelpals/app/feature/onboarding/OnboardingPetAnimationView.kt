package com.pixelpals.app.feature.onboarding

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.stage.GrowthFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Official resting animation for one onboarding carousel page.
 *
 * Hosts a [HomeSceneView] in its companion-only REST preview mode, so each pet
 * sleeps/rests with exactly the same frames, transitions, breathing and dream
 * bubbles as in Home (no synthetic bob, no care/petting animation, no new art),
 * played at a natural 0.8x pace so the short official rest entry reads clearly.
 * Only the visible page loads and animates. The catalog sprite is never drawn
 * while loading; it is revealed only if the rest pack cannot be loaded, so the
 * first thing seen on a page is the official rest start pose, not a portrait.
 * Reduced motion keeps the official rest still frame.
 */
class OnboardingPetAnimationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private val scene: HomeSceneView = HomeSceneView(context).apply {
        enterRestPreview()
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        visibility = View.INVISIBLE
    }
    private var scope: CoroutineScope? = null
    private var loadJob: Job? = null
    private var pet: PetType? = null
    private var reducedMotion: Boolean = false
    private var active: Boolean = false
    private var loaded: Boolean = false
    private var ready: Boolean = false

    /** Fired when the official rest preview is on screen (hides a failure fallback). */
    var onAnimationReady: (() -> Unit)? = null

    /** Fired only if the rest pack cannot be loaded, to reveal the static safety sprite. */
    var onRestPreviewUnavailable: (() -> Unit)? = null

    /** True once the official rest scene is actually on screen for this page. */
    val isRestPreviewShown: Boolean
        get() = active && ready && scene.isVisible && scene.isRestingPreview

    init {
        addView(scene)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isFocusable = false
    }

    fun bind(pet: PetType, reducedMotion: Boolean) {
        if (this.pet == pet && this.reducedMotion == reducedMotion) {
            if (active && ready) showRestPreview()
            else if (active && !loaded) start()
            return
        }
        stop()
        this.pet = pet
        this.reducedMotion = reducedMotion
        scene.previewReducedMotion = reducedMotion
        loaded = false
        ready = false
        scene.visibility = View.INVISIBLE
        if (active) start()
    }

    fun setActive(active: Boolean) {
        if (this.active == active) {
            if (active && ready) showRestPreview()
            else if (active && !loaded) start()
            return
        }
        this.active = active
        if (active) start() else stop()
    }

    private fun start() {
        val current: PetType = pet ?: return
        if (!active) return
        if (ready) {
            showRestPreview()
            return
        }
        if (loaded) return
        loaded = true
        scene.pause()
        val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = jobScope
        loadJob = jobScope.launch {
            val result = runCatching { scene.loadPet(current, onboardingStage(context, current)) }
            if (pet != current) return@launch
            if (result.isFailure) {
                loaded = false
                onRestPreviewUnavailable?.invoke()
                return@launch
            }
            ready = true
            if (active) showRestPreview()
        }
    }

    /** Shows/resumes the already-loaded rest scene. */
    private fun showRestPreview() {
        scene.visibility = View.VISIBLE
        if (reducedMotion) scene.pause() else scene.resume()
        scene.invalidate()
        onAnimationReady?.invoke()
    }

    private fun stop() {
        loadJob?.cancel()
        loadJob = null
        scope?.cancel()
        scope = null
        if (!ready) loaded = false
        scene.pause()
        scene.visibility = View.INVISIBLE
    }

    /** Frees the loaded rest bitmaps when the page holder is recycled or the dialog is gone. */
    fun release() {
        stop()
        active = false
        pet = null
        loaded = false
        ready = false
        scene.releaseRestPreview()
        scene.visibility = View.INVISIBLE
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active) {
            if (ready) showRestPreview() else start()
        }
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) {
            if (active && ready) showRestPreview()
        } else {
            scene.pause()
        }
    }
}

internal fun onboardingStage(context: Context, pet: PetType): PetStage =
    if (GrowthFeature.enabled && BabyPackGuard.isComplete(context.assets, pet)) PetStage.BABY else PetStage.ADULT
