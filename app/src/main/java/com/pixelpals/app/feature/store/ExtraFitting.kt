package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.PetStageVisuals
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.HomeUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One fitting scene at a time. Nothing in here writes to the wardrobe or to growth. */
internal class ExtraFitting(
    fragment: Fragment,
    val pet: PetType,
    private val item: Cosmetic,
    proposal: CosmeticEquipment,
    saved: Bundle?,
    withoutLook: Boolean,
    private val comparisonName: String,
) : LinearLayout(fragment.requireContext()) {
    private val controls = ScrollView(context)
    private val content = HomeUi.column(context)
    private val split = with(resources.configuration) { screenWidthDp >= 480 && screenHeightDp < 480 }

    private val scope = fragment.viewLifecycleOwner.lifecycleScope
    private var request: Job? = null
    private var tryingOn = saved?.getBoolean("comparing") != true
    private var ready = false
    private var decision: Button? = null
    private var available = false
    private var stage = PetStage.entries.find { it.name == saved?.getString("age") } ?: PetStageRegistry.stageOf(pet)
    val scene = HomeSceneView(context).also {
        it.equipment = proposal
        it.previewDesktop = saved?.getBoolean("desktop") == true
        it.fittingItem = item
        it.allowDemonstration = tryingOn
        it.isClickable = false
        it.beginLoad()
    }
    private val tip = HomeUi.text(context, item.description, 14f)
    private val action = when (val effect = item.effect) {
        is CosmeticEffect.TouchEffect -> if (effect.style.trigger == CosmeticEffect.Trigger.TAP)
            R.string.extra_try_tap else R.string.extra_try_stroke
        is CosmeticEffect.TrailEffect -> R.string.extra_try_walk
        else -> null
    }?.let { label -> HomeUi.button(context, context.getString(label), primary = true) { replay() } }

    init {
        val gap = HomeUi.dp(context, 14)
        content.setPadding(gap, 0, gap, gap)
        controls.addView(content)
        if (split) {
            // Keep the entire animation in view even with the controls scrolled to the bottom.
            // HomeSceneView expects a 1000 x 760 viewport, so constrain both axes together.
            val stageBox = object : FrameLayout(context) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    val width = MeasureSpec.getSize(widthMeasureSpec)
                    val available = MeasureSpec.getSize(heightMeasureSpec)
                    val viewport = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED)
                        width else minOf(width, (available / .76f).toInt())
                    scene.measure(MeasureSpec.makeMeasureSpec(viewport, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
                    setMeasuredDimension(width, scene.measuredHeight)
                }
            }
            stageBox.addView(scene, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            gravity = Gravity.CENTER_VERTICAL
            addView(stageBox, LayoutParams(0, -2, .44f))
            addView(controls, LayoutParams(0, -2, .56f))
        } else {
            addView(controls, -1, -2)
        }
        content.addView(StoreFilters(context).apply {
            setChoices(PetStage.entries.map { PetStageVisuals.stageLabel(pet, it) }, stage.ordinal) {
                val age = PetStage.entries[it]
                if (age != stage || !ready) {
                    stage = age
                    load()
                }
            }
        })
        if (!split) content.addView(scene, -1, -2)
        content.addView(StoreFilters(context).apply {
            val labels = listOf(R.string.extra_home_preview, R.string.extra_desk_preview)
            setChoices(labels, if (scene.previewDesktop) 1 else 0) {
                scene.previewDesktop = it == 1
                describeScene()
                if (tryingOn && ready) replay()
            }
        })
        if (withoutLook) content.addView(HomeUi.text(context, context.getString(R.string.extra_without_look), 14f))
        content.addView(tip)
        if (scene.reducedPreview) content.addView(HomeUi.text(context, context.getString(R.string.extra_reduced), 13f))
        action?.let { content.addView(it) }
        load()
    }

    private fun replay() {
        if (!split && controls.height > 0) {
            val top = scene.top - (controls.height - scene.height) / 2
            controls.scrollTo(0, top.coerceAtLeast(0))
        }
        scene.demonstrateExtra()
    }

    private fun load() {
        request?.cancel()
        scene.beginLoad()
        ready = false
        updateControls()
        scene.contentDescription = context.getString(R.string.store_loading)
        request = scope.launch {
            try {
                scene.loadPet(pet, stage, plainPreview = item.effect is CosmeticEffect.TintEffect)
                if (item.pilot) com.pixelpals.app.core.services.AppServices.analytics(context).track(
                    "extra_trial_ready", mapOf("product" to item.id, "stage" to stage.id,
                        "surface" to if (scene.previewDesktop) "desktop" else "home"))
                tip.text = item.description
                ready = scene.isPetLoaded
                check(ready)
                describeScene()
                updateControls()
                if (tryingOn) scene.demonstrateExtra()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ready = false
                updateControls()
                scene.contentDescription = null
                tip.setText(R.string.care_scene_assets_error)
            }
        }
    }

    private fun describeScene() {
        if (!ready) return
        val age = PetStageVisuals.stageLabel(pet, stage)
        val surface = if (scene.previewDesktop) R.string.extra_desk_preview else R.string.extra_home_preview
        val description = listOf(context.getString(pet.displayNameResId), context.getString(age),
            context.getString(surface), if (tryingOn) item.displayName else comparisonName)
        scene.contentDescription = context.getString(R.string.store_pet_preview_description, description.joinToString(" · "))
    }

    fun attachDecision(button: Button, state: StoreUiState) {
        decision = button
        render(state)
    }

    fun render(state: StoreUiState) {
        val button = decision ?: return
        val owned = item.productId in state.ownedCosmeticIds
        available = state.selectedPet == pet && item.id !in state.equipment && state.activeOperation == null &&
            (owned || item.coinPrice != null)
        val offer = context.extraActionText(item, if (owned) CosmeticAction.EQUIP else CosmeticAction.BUY, state.balance)
        if (button.text != offer.label) button.text = offer.label
        if (button.contentDescription != offer.description) button.contentDescription = offer.description
        updateControls()
    }

    private fun updateControls() {
        action?.isEnabled = tryingOn && ready
        decision?.isEnabled = tryingOn && ready && available
    }

    fun enableWish(initial: Boolean, toggle: () -> Boolean) {
        val button = HomeUi.button(context, "") {}
        fun show(saved: Boolean) {
            button.isSelected = saved
            button.setText(if (saved) R.string.extra_unwish else R.string.extra_wish)
        }
        show(initial)
        button.setOnClickListener { show(toggle()) }
        content.addView(button)
    }

    fun compare(trying: Boolean) {
        tryingOn = trying
        scene.allowDemonstration = trying
        describeScene()
        updateControls()
        if (trying && ready) replay()
    }

    fun snapshot() = Bundle().apply {
        putString("pet", pet.name)
        putString("age", stage.name)
        putString("id", item.id)
        putBoolean("desktop", scene.previewDesktop)
        putBoolean("comparing", !tryingOn)
    }

    fun release() {
        request?.cancel()
        decision = null
        scene.releasePet()
    }
}
