package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.BloopWardrobe

import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.feature.home.SceneCosmeticPainter
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.HomeSpriteFrames
import com.pixelpals.app.feature.rewards.RewardKind
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.pixelpals.app.R
import android.graphics.Bitmap
import android.graphics.Rect
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.PatitoRain
import com.pixelpals.app.core.visuals.PatitoSheets
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.home.CompanionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Keep the same buttons, focus and selection when the dialog is too narrow for a row. */
private class FittingChoices(context: Context) : LinearLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (childCount > 1 && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val count = (0 until childCount).count { getChildAt(it).visibility != GONE }
            val cell = MeasureSpec.getSize(widthMeasureSpec) / count.coerceAtLeast(1)
            val stack = (0 until childCount).any { index ->
                val button = getChildAt(index) as Button
                if (button.visibility == GONE) return@any false
                val params = button.layoutParams as LayoutParams
                val space = cell - params.leftMargin - params.rightMargin -
                    button.compoundPaddingLeft - button.compoundPaddingRight
                android.text.Layout.getDesiredWidth(button.text, button.paint) > space
            }
            val direction = if (stack) VERTICAL else HORIZONTAL
            if (orientation != direction) {
                orientation = direction
                for (i in 0 until childCount) {
                    val params = getChildAt(i).layoutParams as LayoutParams
                    params.width = if (stack) LayoutParams.MATCH_PARENT else 0
                    params.weight = if (stack) 0f else 1f
                }
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

/** A local camera and clock. No live pet, growth store or service in the fitting room. */
internal class LookFittingRoom(
    context: Context,
    private val scope: CoroutineScope,
    initialStage: PetStage,
    val look: PetLook,
    private val change: (CosmeticAction, Int) -> Unit,
    private val openCoins: () -> Unit,
) : ScrollView(context) {
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val stageView: LookModel = if (look.selection != null) FrameFittingModel(context, look)
        else FittingModel(context, look)
    private val frames = mutableMapOf<Boolean, HomeSpriteFrames>()
    internal val previewStage get() = stage
    private var stage = initialStage
    private var rewards: View? = null

    fun attachRewards(panel: RewardPanel) {
        rewards = android.widget.FrameLayout(context).apply {
            addView(panel, -1, -2)
            column.addView(this, -1, -2)
        }
    }
    private var dressed = true
    private var request: Job? = null
    // At most the two comparison sheets for the current age, only while this dialog is open.
    private val comparison = mutableMapOf<Boolean, Bitmap>()
    private var confirming = false
    private var confirmationStarted = 0L
    private val confirmButtons: List<Button>
    private var state = StoreUiState()
    private val currentOutfit: TextView?
    private val status: TextView
    private val price: TextView
    private val action: Button
    private val age: List<Button>
    private val style: List<Button>
    private val poses: List<Button>
    private var failed = false
    internal var ready = false
        private set

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

    private fun label(id: Int, size: Float, color: Int = R.color.text_primary) = TextView(context).apply {
        if (id != 0) setText(id)
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(context.getColor(color))
        setPadding(0, dp(4), 0, dp(4))
        column.addView(this, -1, -2)
    }

    private fun options(vararg labels: Int, choose: (Int) -> Unit): List<Button> {
        val row = FittingChoices(context)
        column.addView(row, -1, -2)
        return labels.mapIndexed { index, id ->
            Button(context).apply {
                setText(id)
                isAllCaps = false
                setSingleLine(false)
                textSize = 14f
                minWidth = 0
                minHeight = dp(48)
                setPadding(dp(2), 0, dp(2), 0)
                setOnClickListener { choose(index) }
                row.addView(this, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                })
            }
        }
    }

    private fun highlight(buttons: List<Button>, selection: Int) {
        buttons.forEachIndexed { index, button ->
            button.isSelected = index == selection
            button.backgroundTintList = context.getColorStateList(
                if (button.isSelected) R.color.brand_primary else R.color.surface_tinted)
            button.setTextColor(context.getColor(if (button.isSelected) R.color.on_brand else R.color.text_primary))
        }
    }

    init {
        addView(column, -1, -2)
        column.setPadding(dp(16), dp(12), dp(16), dp(10))
        column.setBackgroundColor(context.getColor(R.color.surface_elevated))
        label(look.title, 21f).paint.isFakeBoldText = true
        label(look.coverage, 14f, R.color.text_secondary)
        val adult = if (look.pet == PetType.GINGER) R.string.coquette_adult else PetStageVisuals.stageLabel(look.pet, PetStage.ADULT)
        val baby: Int = PetStageVisuals.stageLabel(look.pet, PetStage.BABY)
        age = options(baby, adult) {
            if (stage.ordinal == it && !failed) return@options
            if (stage.ordinal != it) {
                comparison.clear()
                frames.clear()
                stageView.clear(stage)
            }
            stage = PetStage.entries[it]
            load()
        }
        column.addView(stageView, -1, dp(176))
        style = options(R.string.explorer_plain, look.style) {
            if (dressed == (it == 1) && !failed) return@options
            dressed = it == 1
            if (look == PetLook.FIREFIGHTER && !dressed && stageView.pose == 3) stageView.pose = 0
            load()
        }
        val labels: IntArray = when (look) {
            PetLook.SAILOR, PetLook.RAINCOAT -> intArrayOf(R.string.explorer_stand, R.string.explorer_walk,
                R.string.sailor_fly, R.string.sailor_swim)
            PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> intArrayOf(R.string.illusionist_hover, R.string.illusionist_heart,
                R.string.illusionist_magic, R.string.illusionist_sleep)
            PetLook.FIREFIGHTER -> intArrayOf(R.string.explorer_stand, R.string.explorer_walk,
                R.string.explorer_turn, R.string.firefighter_jump)
            PetLook.EXPLORER, PetLook.NINJA, PetLook.RANGER, PetLook.GARDENER, PetLook.CARTOGRAPHER ->
                intArrayOf(R.string.explorer_stand, R.string.explorer_walk, R.string.explorer_turn)
            PetLook.COQUETTE, PetLook.PAINTER -> intArrayOf(R.string.coquette_sit, R.string.explorer_walk, R.string.explorer_turn)
            PetLook.ASTRAL, PetLook.DAWN -> intArrayOf(R.string.explorer_stand, R.string.explorer_walk, R.string.explorer_turn, R.string.astral_magic)
            else -> OutfitFitting.labels(look)
        }
        val basic = options(*labels) {
            stageView.pose = it
            updateOptions()
        }
        val extra = when (look) {
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> intArrayOf(R.string.gardener_shell, R.string.gardener_pinwheel)
            PetLook.NINJA, PetLook.RANGER -> intArrayOf(R.string.ninja_hunt, R.string.ninja_camouflage)
            else -> null
        }
        poses = if (extra != null) basic + options(*extra) {
            stageView.pose = basic.size + it
            updateOptions()
        } else basic
        label(R.string.explorer_hint, 13f, R.color.text_secondary)
        currentOutfit = if (PetLook.allFor(look.pet).size > 1) label(0, 14f, R.color.text_primary).apply {
            visibility = GONE
        } else null
        status = label(0, 14f, R.color.brand_primary)
        price = label(0, 14f, R.color.price_text)
        action = options(R.string.explorer_try) { act() }.single()
        action.backgroundTintList = context.getColorStateList(R.color.golden_accent)
        action.setTextColor(context.getColor(R.color.on_golden))
        confirmButtons = options(android.R.string.cancel, R.string.explorer_yes) { index ->
            // The new buttons occupy the purchase row. Ignore the second half of a double tap.
            if (confirming && (index == 0 || SystemClock.uptimeMillis() - confirmationStarted >=
                    android.view.ViewConfiguration.getDoubleTapTimeout())) {
                confirming = false
                render(state)
                if (index == 1 && action.isEnabled) change(CosmeticAction.BUY, state.balance)
            }
        }
        highlight(confirmButtons, 1)
        status.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun updateOptions() {
        highlight(age, stage.ordinal)
        highlight(style, if (dressed) 1 else 0)
        if (look == PetLook.FIREFIGHTER) poses.last().visibility = if (dressed) VISIBLE else GONE
        highlight(poses, stageView.pose)
    }

    fun load() {
        request?.cancel()
        confirming = false
        ready = false
        failed = false
        stageView.clear(stage)
        updateOptions()
        render(state)
        val selected = dressed
        val age = stage
        request = scope.launch {
            ready = try {
                when (val view = stageView) {
                    is FrameFittingModel -> {
                        val art = frames[selected] ?: HomeLocomotion.fittingFrames(context, look, age, selected)
                            ?.also { frames[selected] = it }
                        view.show(art, age, selected)
                        art != null
                    }
                    is FittingModel -> {
                        val art = comparison[selected] ?: withContext(Dispatchers.IO) {
                            loadFittingSheet(context, look, age, selected)
                        }?.also { comparison[selected] = it }
                        view.show(art, age, selected)
                        art != null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            failed = !ready
            render(state)
        }
    }

    fun render(newState: StoreUiState) {
        if (newState.balance != state.balance || look in newState.ownedLooks || newState.activeOperation != null ||
            newState.isRefreshing) confirming = false
        state = newState
        stageView.equipment = state.equipment.visible(dressed)
        val buy = look !in state.ownedLooks
        val saving = state.activeOperation is ActiveStoreOperation.Wardrobe
        val gap = look.price - state.balance
        val remaining = state.balance - look.price
        currentOutfit?.apply {
            val active = state.equippedLook?.takeIf { it.pet == look.pet && (it != look || !dressed) }
            visibility = if (active == null || confirming) GONE else VISIBLE
            if (active != null) text = context.getString(R.string.wardrobe_wearing, context.getString(active.style))
        }
        status.text = when {
            saving -> context.getString(R.string.explorer_saving)
            confirming -> resources.getQuantityString(R.plurals.explorer_confirm, remaining, look.price, remaining, context.getString(look.title))
            state.notice?.type == StoreNoticeType.RECHECK_ITEM -> context.getString(R.string.checkout_changed) + "\n" +
                resources.getQuantityString(R.plurals.explorer_balance, state.balance, state.balance)
            state.notice?.type == StoreNoticeType.EQUIP_AFTER_PURCHASE_FAILED &&
                state.notice?.detail == look.product && look in state.ownedLooks ->
                context.getString(R.string.store_equip_after_purchase_failed)
            state.notice?.type == StoreNoticeType.STORE_FAILURE -> context.getString(R.string.explorer_error)
            failed -> context.getString(R.string.explorer_missing)
            !ready -> context.getString(R.string.explorer_loading)
            state.equippedLook == look -> context.getString(R.string.explorer_active)
            look in state.ownedLooks -> context.getString(R.string.explorer_owned)
            else -> resources.getQuantityString(R.plurals.explorer_balance, state.balance, state.balance)
        }
        price.visibility = if (buy && gap > 0) VISIBLE else GONE
        if (gap > 0) price.text = resources.getQuantityString(R.plurals.explorer_short, gap, gap)
        rewards?.visibility = if (dressed && ready && buy && !confirming &&
            gap in 1..RewardKind.INVITE.amount) VISIBLE else GONE
        action.visibility = if (confirming) GONE else VISIBLE
        (confirmButtons.first().parent as View).visibility = if (confirming) VISIBLE else GONE
        action.text = when {
            saving -> context.getString(R.string.explorer_wardrobe_busy)
            !dressed -> context.getString(R.string.look_return, context.getString(look.style))
            state.equippedLook == look -> context.getString(R.string.store_unequip_button)
            failed -> context.getString(R.string.explorer_retry)
            look in state.ownedLooks -> context.getString(R.string.store_equip_button)
            gap > 0 -> context.getString(R.string.store_open_coins)
            else -> context.getString(R.string.explorer_buy, look.price)
        }
        action.isEnabled = state.selectedPet == look.pet && !state.isInitialLoading && !state.isRefreshing &&
            state.activeOperation == null && !state.savingReward &&
            (ready || failed || state.equippedLook == look)
    }

    private fun act() {
        if (!action.isEnabled || confirming) return
        when {
            !dressed -> {
                dressed = true
                load()
            }
            state.equippedLook == look -> change(CosmeticAction.EQUIPPED, state.balance)
            failed -> {
                dressed = true
                look.retry()
                load()
            }
            look in state.ownedLooks -> change(CosmeticAction.EQUIP, state.balance)
            state.balance < look.price -> openCoins()
            else -> {
                confirming = true
                confirmationStarted = SystemClock.uptimeMillis()
                render(state)
                post { fullScroll(FOCUS_DOWN) }
            }
        }
    }

    fun release() {
        confirming = false
        request?.cancel()
        comparison.clear()
        frames.clear()
        stageView.clear(stage)
    }
}

internal fun loadFittingSheet(context: Context, look: PetLook, age: PetStage, dressed: Boolean): Bitmap? {
    if (dressed) check(look.prepare(context.assets))
    return when (look) {
        PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> BloopFitting.load(context, age, dressed, BloopWardrobe.forLook(look))
        PetLook.SAILOR, PetLook.RAINCOAT -> if (dressed) {
            PatitoSheets.forLook(look).run { motion(context.assets, motionPath(age)) }
        } else {
            val folder: String = PetStageVisuals.assetFolder(look.pet, age)
            PetMotionAtlas.decode(context.assets, folder + "/patito_motion_v2.png")
        }
        else -> OutfitFitting.load(context, look, age, dressed)
    }
}

internal sealed class LookModel(context: Context, private val species: com.pixelpals.app.core.domain.PetType) : View(context) {
    private val extras = SceneCosmeticPainter(context)
    protected var tint: android.graphics.ColorMatrixColorFilter? = null
        private set
    var equipment: CosmeticEquipment = CosmeticEquipment()
        set(value) {
            if (value == field) return
            field = value
            tint = (value.tint?.effect as? CosmeticEffect.TintEffect)?.let {
                android.graphics.ColorMatrixColorFilter(it.toColorMatrix(species))
            }
            invalidate()
        }

    /** Reuse the fitting pose clock. No extra redraw loop for a stationary preview. */
    protected fun drawEffects(canvas: Canvas, elapsed: Long) {
        val effect = equipment.animated?.effect ?: return
        val size = minOf(width, height) * .68f
        extras.drawAt(canvas, effect, width * .5f, height * .5f, size, size,
            width.toFloat(), height.toFloat(), elapsed / 1000f, 1f)
    }

    abstract var pose: Int
    abstract fun clear(age: PetStage)
}

internal class FittingModel(context: Context, look: PetLook = PetLook.SAILOR) : LookModel(context, look.pet) {
    override fun clear(age: PetStage): Unit = show(null, age)
    private val outfit = AtlasOutfit.forLook(look)?.let { OutfitFitting(it) }
    private val raincoat = look == PetLook.RAINCOAT
    private val bloop: BloopFitting? = if (look.pet == com.pixelpals.app.core.domain.PetType.BLOOP) BloopFitting() else null
    private var dressed: Boolean = true
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val animated = ValueAnimator.areAnimatorsEnabled() && !CompanionPreferences(context).reducedMotion
    private var art: Bitmap? = null
    private var stage = PetStage.ADULT
    private var elapsed = 0L
    private var last = 0L
    var running = false
        set(value) {
            field = value
            last = 0
            invalidate()
        }
    override var pose = 0
        set(value) {
            field = value
            elapsed = 0
            last = 0
            invalidate()
        }

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            if (bloop != null) intArrayOf(0xff7466ab.toInt(), 0xffc7c0eb.toInt())
            else if (look.pet == PetType.ANGEL || look.pet == PetType.YUKI)
                intArrayOf(0xff99b4dd.toInt(), 0xffe6ebff.toInt())
            else intArrayOf(0xfffcf5dd.toInt(), 0xfff0dfc3.toInt())).apply {
            cornerRadius = 16f * resources.displayMetrics.density
        }
    }

    private val source: Rect = Rect()
    private val flight: IntArray = intArrayOf(8, 4, 9, 4, 9, 4, 9, 6, 7, 8)
    private val pond: IntArray = intArrayOf(0, 2, 1, 3, 1, 2, 0)
    private val elevation: FloatArray = floatArrayOf(0f, .03f, .06f, .08f, .08f, .08f, .06f, .03f, 0f, 0f)

    fun show(model: Bitmap?, age: PetStage, dressed: Boolean = true): Unit {
        this.dressed = dressed
        art = model
        stage = age
        running = model != null
    }

    private fun frame(): Int = when (pose) {
        1 -> if (animated) 10 + (elapsed / 130 % 6).toInt() else 11
        2 -> flight[flightStep()]
        3 -> if (animated) pond[(elapsed / 250 % pond.size).toInt()] else 1
        else -> 8
    }

    private fun flightStep(): Int = if (animated) (elapsed / 155 % flight.size).toInt() else 4

    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        val model: Bitmap = art ?: return
        val moving: Boolean = running && animated && (pose != 0 || bloop != null || outfit != null) && isShown && hasWindowFocus()
        val now: Long = SystemClock.uptimeMillis()
        if (moving && last != 0L) elapsed += (now - last).coerceIn(0L, 80L)
        last = if (moving) now else 0
        drawEffects(canvas, elapsed)
        if (bloop != null) {
            bloop.draw(canvas, model, stage, dressed, pose, if (animated) elapsed else null, width, height, tint)
            if (moving) postInvalidateDelayed(40)
            return
        }
        if (outfit != null) {
            outfit.draw(canvas, model, stage, pose, if (animated) elapsed else null, width, height, tint)
            if (moving) postInvalidateDelayed(40)
            return
        }
        val species = PetLook.SAILOR.pet
        // Keep one scale for every pose, leaving headroom for the cap at peak lift.
        val side: Float = minOf(width * .78f, height * .86f) *
            PetArtworkScale.growthScale(species, stage) * PetArtworkScale.stageArtworkScale(species, stage)
        val ground: Float = height * .91f
        val x: Float = width * .5f
        val lift: Float = if (pose == 2) side * elevation[flightStep()] else 0f
        val water: Boolean = pose == 3
        val baseline: Float = ground - if (water) side * .105f else 0f
        paint.color = if (water) 0x8056bfd9.toInt() else 0x262f2515
        val radius: Float = side * if (water) .58f else .31f
        val depth: Float = side * if (water) .125f else .035f
        canvas.drawOval(x - radius, baseline - depth, x + radius, baseline + depth, paint)
        paint.color = android.graphics.Color.WHITE
        val cell: Int = model.width / 4
        val index: Int = frame()
        val left: Int = (index % 4) * cell
        val top: Int = (index / 4) * cell
        source.set(left, top, left + cell, top + cell)
        target.set(x - side / 2, ground - side * .96f - lift, x + side / 2, ground + side * .04f - lift)
        if (water && dressed && raincoat) {
            target.offset(0f, baseline - target.top - side * PatitoRain.waterline(stage == PetStage.BABY, index))
        }
        paint.colorFilter = tint
        canvas.drawBitmap(model, source, target, paint)
        paint.colorFilter = null
        if (moving) postInvalidateDelayed(40)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        last = 0
        if (hasWindowFocus) invalidate()
    }
}
