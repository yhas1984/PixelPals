package com.pixelpals.app.feature.evolution

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.CompanionPreferences
import kotlinx.coroutines.launch

/**
 * Full-screen growth evolution cutscene.
 *
 * Extras: [EXTRA_PET] = [PetType.name]. Result: [RESULT_OK] when the pet ended ADULT
 * (naturally, skipped, or already adult); [RESULT_CANCELED] when the user leaves before
 * completion or saving fails without a successful retry. The optional [EXTRA_EVOLVED]
 * boolean is true on [RESULT_OK].
 */
class EvolutionActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_PET: String = "pet"
        const val EXTRA_EVOLVED: String = "evolved"

        fun createIntent(context: Context, pet: PetType): Intent =
            Intent(context, EvolutionActivity::class.java).putExtra(EXTRA_PET, pet.name)
    }

    private val ink: Int = Color.parseColor("#3A1E17")
    private val inkSoft: Int = Color.parseColor("#6F4B37")
    private val cream: Int = Color.parseColor("#FFF4DE")
    private val bgMid: Int = Color.parseColor("#F8E7D2")

    private var currentPet: PetType? = null
    private var finished: Boolean = false
    private var viewModel: EvolutionViewModel? = null

    private lateinit var root: FrameLayout
    private lateinit var scene: EvolutionCutsceneView
    private lateinit var statusText: TextView
    private lateinit var skipButton: Button
    private lateinit var controls: LinearLayout
    private lateinit var continueButton: Button
    private lateinit var errorPanel: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var retryButton: Button
    private lateinit var closeButton: Button

    private var skipLayoutParams: FrameLayout.LayoutParams? = null
    private var statusLayoutParams: FrameLayout.LayoutParams? = null
    private var controlsLayoutParams: FrameLayout.LayoutParams? = null
    private var errorLayoutParams: FrameLayout.LayoutParams? = null

    private var boundName: String? = null
    private var boundCopy: EvolutionCopy? = null
    private var spritesBound: Boolean = false
    private var finalAnnounced: Boolean = false
    private var lastAnnouncedError: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val pet: PetType = parsePet(intent) ?: run {
            finishWithResult(RESULT_CANCELED)
            return
        }
        currentPet = pet
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        configureFullScreen()
        val model: EvolutionViewModel = ViewModelProvider(this)[EvolutionViewModel::class.java]
        viewModel = model
        buildUi(pet)
        installBackHandler()
        model.start(pet)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state -> renderState(state) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::scene.isInitialized) scene.resume()
    }

    override fun onPause() {
        if (::scene.isInitialized) scene.pause()
        super.onPause()
    }

    override fun onDestroy() {
        if (::scene.isInitialized) scene.stop()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // singleTop: a second launch while the cutscene is already on screen must not replay it.
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun parsePet(intent: Intent?): PetType? {
        val raw: String? = intent?.getStringExtra(EXTRA_PET) ?: return null
        return PetType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }

    private fun buildUi(pet: PetType) {
        val speciesName: String = getString(pet.displayNameResId)
        val initialCopy: EvolutionCopy = EvolutionCopy.create(this, speciesName, pet)
        boundName = speciesName
        boundCopy = initialCopy
        scene = EvolutionCutsceneView(this, initialCopy).apply {
            contentDescription = initialCopy.contentDescription
            onFinished = { viewModel?.onPlaybackFinished() }
        }
        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(ink)
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = pillBackground()
            elevation = dp(4).toFloat()
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            text = getString(R.string.evolution_loading)
        }
        skipButton = createButton(getString(R.string.evolution_skip), ink) { onSkipClicked() }.apply {
            contentDescription = getString(R.string.evolution_skip_content_description)
            visibility = View.GONE
        }
        continueButton = createButton(getString(R.string.evolution_continue), ink) { onContinueClicked() }
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(6), dp(18), dp(6))
            background = pillBackground()
            elevation = dp(6).toFloat()
            visibility = View.GONE
            addView(continueButton)
        }
        errorText = TextView(this).apply {
            textSize = 16f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE
        }
        retryButton = createButton(getString(R.string.evolution_retry), ink) { onRetryClicked() }
        closeButton = createButton(getString(R.string.evolution_close), inkSoft) {
            finishWithResult(RESULT_CANCELED)
        }
        errorPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
            background = pillBackground()
            elevation = dp(8).toFloat()
            visibility = View.GONE
            addView(
                errorText,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(6) },
            )
            addView(retryButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(closeButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        val skipLp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ).apply {
            topMargin = dp(16)
            marginEnd = dp(14)
        }
        val statusLp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply {
            bottomMargin = dp(34)
        }
        val controlsLp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply {
            bottomMargin = dp(34)
        }
        val errorLp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply {
            marginStart = dp(20)
            marginEnd = dp(20)
            bottomMargin = dp(34)
        }
        skipLayoutParams = skipLp
        statusLayoutParams = statusLp
        controlsLayoutParams = controlsLp
        errorLayoutParams = errorLp

        root = FrameLayout(this).apply {
            setBackgroundColor(bgMid)
            addView(
                scene,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
            )
            addView(statusText, statusLp)
            addView(skipButton, skipLp)
            addView(controls, controlsLp)
            addView(errorPanel, errorLp)
        }
        setContentView(root)
        applyWindowInsets()
    }

    private fun installBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (val state = viewModel?.state?.value) {
                    is EvolutionState.Final -> finishWithResult(RESULT_OK)
                    EvolutionState.AlreadyAdult -> finishWithResult(RESULT_OK)
                    // The idempotent commit is already in flight; wait for its result instead
                    // of racing a CANCELED result against a persisted ADULT stage.
                    is EvolutionState.Saving -> Unit
                    else -> finishWithResult(RESULT_CANCELED)
                }
            }
        })
    }

    private fun renderState(state: EvolutionState) {
        if (finished || isFinishing || isDestroyed) return
        when (state) {
            EvolutionState.Loading -> {
                hideSkip()
                hideControls()
                hideError()
                showStatus(R.string.evolution_loading)
                bindInitialCopy()
            }
            is EvolutionState.Playing -> {
                bindCopy(state.displayName, grown = false)
                bindSprites()
                hideStatus()
                hideError()
                hideControls()
                showSkip()
                scene.play()
            }
            is EvolutionState.Saving -> {
                bindCopy(state.displayName, grown = true)
                bindSprites()
                scene.showFinalFrame()
                hideSkip()
                hideControls()
                hideError()
                showStatus(R.string.evolution_saving)
            }
            is EvolutionState.Final -> {
                bindCopy(state.displayName, grown = true)
                bindSprites()
                scene.showFinalFrame()
                hideSkip()
                hideStatus()
                hideError()
                showControls()
                announceFinalOnce()
            }
            is EvolutionState.SaveError -> {
                bindCopy(state.displayName, grown = true)
                bindSprites()
                scene.showFinalFrame()
                hideSkip()
                hideControls()
                hideStatus()
                showError(state.message)
            }
            is EvolutionState.LoadError -> {
                bindInitialCopy()
                hideSkip()
                hideControls()
                hideStatus()
                showError(state.message)
            }
            EvolutionState.AlreadyAdult -> finishWithResult(RESULT_OK)
            EvolutionState.NotReady -> finishWithResult(RESULT_CANCELED)
        }
    }

    private fun bindInitialCopy() {
        val copy: EvolutionCopy = boundCopy ?: return
        scene.contentDescription = copy.contentDescription
    }

    private fun bindCopy(displayName: String, grown: Boolean) {
        val existing: EvolutionCopy? = boundCopy
        val copy: EvolutionCopy = if (existing == null || boundName != displayName) {
            val created: EvolutionCopy = EvolutionCopy.create(this, displayName, currentPet)
            boundCopy = created
            boundName = displayName
            scene.setCopy(created)
            created
        } else {
            existing
        }
        scene.contentDescription = if (grown) copy.grownContentDescription else copy.contentDescription
    }

    private fun bindSprites() {
        if (spritesBound) return
        val loaded: EvolutionSprites = viewModel?.sprites ?: return
        scene.setSprites(loaded.baby, loaded.adult)
        spritesBound = true
    }

    private fun showSkip() {
        skipButton.animate().cancel()
        skipButton.alpha = 1f
        skipButton.isEnabled = true
        skipButton.visibility = View.VISIBLE
    }

    private fun hideSkip() {
        skipButton.animate().cancel()
        skipButton.visibility = View.GONE
    }

    private fun showControls() {
        hideSkip()
        if (controls.visibility != View.VISIBLE) {
            controls.animate().cancel()
            controls.visibility = View.VISIBLE
            if (isReducedMotion()) {
                controls.alpha = 1f
            } else {
                controls.alpha = 0f
                controls.animate().alpha(1f).setDuration(220L).start()
            }
        } else {
            controls.animate().cancel()
            controls.alpha = 1f
        }
        continueButton.isEnabled = true
        continueButton.requestFocus()
    }

    private fun hideControls() {
        controls.animate().cancel()
        controls.visibility = View.GONE
    }

    private fun showStatus(resource: Int) {
        val label: String = getString(resource)
        if (statusText.text.toString() != label) statusText.text = label
        statusText.animate().cancel()
        statusText.alpha = 1f
        statusText.visibility = View.VISIBLE
    }

    private fun hideStatus() {
        statusText.animate().cancel()
        statusText.visibility = View.GONE
    }

    private fun showError(message: String) {
        errorText.text = message
        errorPanel.animate().cancel()
        errorPanel.alpha = 1f
        errorPanel.visibility = View.VISIBLE
        retryButton.isEnabled = true
        closeButton.isEnabled = true
        if (lastAnnouncedError != message) {
            lastAnnouncedError = message
            errorPanel.announceForAccessibility(message)
        }
    }

    private fun hideError() {
        errorPanel.animate().cancel()
        errorPanel.visibility = View.GONE
        lastAnnouncedError = null
    }

    private fun announceFinalOnce() {
        if (finalAnnounced) return
        finalAnnounced = true
        val copy: EvolutionCopy = boundCopy ?: return
        scene.announceForAccessibility(copy.grownTitle)
    }

    private fun onSkipClicked() {
        if (finished) return
        val model: EvolutionViewModel = viewModel ?: return
        if (model.state.value !is EvolutionState.Playing) return
        skipButton.isEnabled = false
        if (!scene.skip()) {
            model.onPlaybackFinished()
        }
    }

    private fun onContinueClicked() {
        if (finished) return
        if (viewModel?.state?.value !is EvolutionState.Final) return
        continueButton.isEnabled = false
        finishWithResult(RESULT_OK)
    }

    private fun onRetryClicked() {
        if (finished) return
        retryButton.isEnabled = false
        viewModel?.retry()
    }

    private fun finishWithResult(result: Int) {
        if (finished) return
        finished = true
        val data: Intent = Intent().apply {
            currentPet?.let { putExtra(EXTRA_PET, it.name) }
            if (result == RESULT_OK) putExtra(EXTRA_EVOLVED, true)
        }
        setResult(result, data)
        finish()
    }

    private fun isReducedMotion(): Boolean =
        !ValueAnimator.areAnimatorsEnabled() || CompanionPreferences(this).reducedMotion

    private fun configureFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = bgMid
        window.navigationBarColor = bgMid
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val rtl: Boolean = ViewCompat.getLayoutDirection(view) == ViewCompat.LAYOUT_DIRECTION_RTL
            skipLayoutParams?.apply {
                topMargin = dp(16) + bars.top
                marginEnd = dp(14) + if (rtl) bars.left else bars.right
            }
            statusLayoutParams?.bottomMargin = dp(34) + bars.bottom
            controlsLayoutParams?.bottomMargin = dp(34) + bars.bottom
            errorLayoutParams?.apply {
                marginStart = dp(20) + bars.left
                marginEnd = dp(20) + bars.right
                bottomMargin = dp(34) + bars.bottom
            }
            view.requestLayout()
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun createButton(label: String, textColor: Int, onClick: () -> Unit): Button {
        return Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTextColor(textColor)
            minimumHeight = dp(48)
            minHeight = dp(48)
            minWidth = dp(48)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { onClick() }
        }
    }

    private fun pillBackground(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(28).toFloat()
        setColor(cream)
        setStroke(dp(1), Color.parseColor("#403A1E17"))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
