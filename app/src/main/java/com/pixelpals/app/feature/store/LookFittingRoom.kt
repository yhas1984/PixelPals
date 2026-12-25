package com.pixelpals.app.feature.store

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
import com.pixelpals.app.core.motion.GingerTurnMotion
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.CorgiTurnMotion
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.MokiInsect
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.visuals.TaroGardener
import com.pixelpals.app.feature.care.CarePropPainter
import com.pixelpals.app.core.visuals.MokiNinja
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.HomeSpriteFrames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A local camera and clock. No live pet, growth store or service in the fitting room. */
internal class LookFittingRoom(
    context: Context,
    private val scope: CoroutineScope,
    initialStage: PetStage,
    val look: PetLook,
    private val change: (CosmeticAction) -> Unit,
    private val openCoins: () -> Unit,
) : ScrollView(context) {
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val stageView = FittingModel(context, look)
    private var stage = initialStage
    private var dressed = true
    private var request: Job? = null
    // At most the two comparison sheets for the current age, only while this dialog is open.
    private val comparison = mutableMapOf<Boolean, HomeSpriteFrames>()
    private var confirming = false
    private var confirmationStarted = 0L
    private val confirmButtons: List<Button>
    private var state = StoreUiState()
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
        val row = LinearLayout(context)
        column.addView(row, -1, -2)
        return labels.mapIndexed { index, id ->
            Button(context).apply {
                setText(id)
                isAllCaps = false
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
        val adult = if (look == PetLook.COQUETTE) R.string.coquette_adult else R.string.growth_stage_adult
        age = options(R.string.growth_stage_baby, adult) {
            if (stage.ordinal == it && !failed) return@options
            if (stage.ordinal != it) {
                comparison.clear()
                stageView.show(null, stage)
            }
            stage = PetStage.entries[it]
            load()
        }
        column.addView(stageView, -1, dp(176))
        style = options(R.string.explorer_plain, look.style) {
            if (dressed == (it == 1) && !failed) return@options
            dressed = it == 1
            load()
        }
        val idle = if (look == PetLook.COQUETTE) R.string.coquette_sit else R.string.explorer_stand
        val labels = intArrayOf(idle, R.string.explorer_walk, R.string.explorer_turn)
        val basic = options(*(if (look == PetLook.ASTRAL) labels + R.string.astral_magic else labels)) {
            stageView.pose = it
            updateOptions()
        }
        val extra = when (look) {
            PetLook.GARDENER -> intArrayOf(R.string.gardener_shell, R.string.gardener_pinwheel)
            PetLook.NINJA -> intArrayOf(R.string.ninja_hunt, R.string.ninja_camouflage)
            else -> null
        }
        poses = if (extra != null) basic + options(*extra) {
            stageView.pose = basic.size + it
            updateOptions()
        } else basic
        label(R.string.explorer_hint, 13f, R.color.text_secondary)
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
                if (index == 1 && action.isEnabled) change(CosmeticAction.BUY)
            }
        }
        highlight(confirmButtons, 1)
        status.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun updateOptions() {
        highlight(age, stage.ordinal)
        highlight(style, if (dressed) 1 else 0)
        highlight(poses, stageView.pose)
    }

    fun load() {
        request?.cancel()
        confirming = false
        ready = false
        failed = false
        stageView.running = false
        updateOptions()
        render(state)
        val selected = dressed
        val age = stage
        request = scope.launch {
            val art = comparison[selected] ?: try {
                HomeLocomotion.fittingFrames(context, look.pet, age, selected)?.also { comparison[selected] = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            ready = art != null
            failed = !ready
            stageView.show(art, age, selected)
            render(state)
        }
    }

    fun render(newState: StoreUiState) {
        if (newState.balance != state.balance || newState.lookOwned || newState.activeOperation != null ||
            newState.isRefreshing) confirming = false
        state = newState
        val buy = state.lookAction == CosmeticAction.BUY
        val saving = state.activeOperation is ActiveStoreOperation.Wardrobe
        val gap = look.price - state.balance
        val remaining = state.balance - look.price
        status.text = when {
            saving -> context.getString(R.string.explorer_saving)
            confirming -> resources.getQuantityString(R.plurals.explorer_confirm, remaining, look.price, remaining, context.getString(look.title))
            state.notice?.type == StoreNoticeType.STORE_FAILURE -> context.getString(R.string.explorer_error)
            failed -> context.getString(R.string.explorer_missing)
            !ready -> context.getString(R.string.explorer_loading)
            state.lookEquipped -> context.getString(R.string.explorer_active)
            state.lookOwned -> context.getString(R.string.explorer_owned)
            else -> resources.getQuantityString(R.plurals.explorer_balance, state.balance, state.balance)
        }
        price.visibility = if (buy && gap > 0) VISIBLE else GONE
        if (gap > 0) price.text = resources.getQuantityString(R.plurals.explorer_short, gap, gap)
        action.visibility = if (confirming) GONE else VISIBLE
        (confirmButtons.first().parent as View).visibility = if (confirming) VISIBLE else GONE
        action.text = when {
            saving -> context.getString(R.string.explorer_wardrobe_busy)
            !dressed -> context.getString(R.string.look_return, context.getString(look.style))
            state.lookEquipped -> context.getString(R.string.store_unequip_button)
            failed -> context.getString(R.string.explorer_retry)
            state.lookOwned -> context.getString(R.string.store_equip_button)
            gap > 0 -> context.getString(R.string.store_open_coins)
            else -> context.getString(R.string.explorer_buy, look.price)
        }
        action.isEnabled = state.selectedPet == look.pet && !state.isInitialLoading && !state.isRefreshing && state.activeOperation == null &&
            (ready || failed || state.lookEquipped)
    }

    private fun act() {
        if (!action.isEnabled || confirming) return
        when {
            !dressed -> {
                dressed = true
                load()
            }
            state.lookEquipped -> change(CosmeticAction.EQUIPPED)
            failed -> {
                dressed = true
                look.retry()
                load()
            }
            state.lookOwned -> change(CosmeticAction.EQUIP)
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
        stageView.show(null, stage)
    }
}

private class FittingModel(context: Context, private val look: PetLook) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val animated = ValueAnimator.areAnimatorsEnabled() && !CompanionPreferences(context).reducedMotion
    private var art: HomeSpriteFrames? = null
    private var stage = PetStage.ADULT
    private var elapsed = 0L
    private var last = 0L
    var running = false
        set(value) {
            field = value
            last = 0
            invalidate()
        }
    var pose = 0
        set(value) {
            field = value
            elapsed = 0
            last = 0
            invalidate()
        }

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xfffcf5dd.toInt(), 0xfff0dfc3.toInt())).apply {
            cornerRadius = 16f * resources.displayMetrics.density
        }
    }

    private var dressed = false

    fun show(model: HomeSpriteFrames?, age: PetStage, wearing: Boolean = false) {
        dressed = wearing
        art = model
        stage = age
        running = model != null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val model = art ?: return
        val moving = running && animated && pose != 0 && isShown && hasWindowFocus()
        val now = SystemClock.uptimeMillis()
        if (moving && last != 0L) elapsed += (now - last).coerceIn(0L, 80L)
        last = if (moving) now else 0
        val zoom = when (look) {
            PetLook.COQUETTE -> 1.27f
            PetLook.GARDENER -> 1f
            else -> 1.05f
        }
        val side = minOf(width * .86f, height * zoom) * PetArtworkScale.growthScale(look.pet, stage)
        val ground = height * .88f
        val x = width * .5f - if (look == PetLook.GARDENER && pose == 4) side * .14f else 0f
        target.set(x - side / 2, ground - side * .96f, x + side / 2, ground + side * .04f)
        paint.color = 0x262f2515
        canvas.drawOval(x - side * .31f, ground - side * .035f, x + side * .31f, ground + side * .04f, paint)
        paint.color = android.graphics.Color.WHITE
        canvas.save()
        if (look == PetLook.ASTRAL || look == PetLook.NINJA || look == PetLook.GARDENER) {
            when (look) {
                PetLook.GARDENER -> drawTaro(canvas, model)
                PetLook.NINJA -> drawMoki(canvas, model)
                else -> drawLumi(canvas, model)
            }
            canvas.restore()
            if (moving) postInvalidateDelayed(40)
            return
        }
        val frame = if (look == PetLook.COQUETTE) {
            when (pose) {
                1 -> 4 + ((elapsed / 135) % 4).toInt()
                2 -> {
                    val turn = GingerTurnMotion.poseAt(if (animated) (elapsed % 1100) / 1000f else .25f)
                    val simple = stage == PetStage.BABY && !dressed
                    val index = if (simple) 18 else turn.frame
                    val flip = turn.mirrored xor (elapsed / 1100 % 2 == 1L)
                    if (index != 23 && flip) canvas.scale(-1f, 1f, x, ground)
                    index
                }
                else -> 0
            }
        } else when (pose) {
            1 -> CorgiGait.frameAt((elapsed % 640) * .44f * side / 640f, side)
            2 -> {
                val turn = CorgiTurnMotion.poseAt(if (animated) (elapsed % 1100) / 1000f else .26f)
                if (turn.mirrored != (elapsed / 1100 % 2 == 1L)) canvas.scale(-1f, 1f, x, ground)
                turn.frame
            }
            else -> 0
        }
        val index = if (look == PetLook.COQUETTE) GingerCoquette.previewIndex(frame) else frame
        model.draw(canvas, paint, target, index)
        canvas.restore()
        if (moving) postInvalidateDelayed(40)
    }

    private val cell = RectF()

    private val pinwheel by lazy { CarePropPainter() }

    private fun drawTaro(canvas: Canvas, model: HomeSpriteFrames) {
        val time = if (animated) elapsed else 0L
        val frames = TaroGardener.previewFrames
        fun slot(frame: Int): Int = frames.indexOf(frame)
        val index = when (pose) {
            1 -> slot(4 + (time / 180 % 8).toInt())
            2 -> {
                // The original turn uses M12..M15. Its upright M24 would lift the head mid-turn.
                val step = when {
                    !animated -> if (dressed) 3 else 1
                    dressed -> (time % 1200 / 120).toInt().coerceAtMost(6)
                    else -> (time % 1200 / 300).toInt()
                }
                val reflected = (time / 1200 % 2 == 1L) xor (dressed && step > 3)
                if (reflected) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
                if (dressed) when (minOf(step, 6 - step)) {
                    0 -> slot(12)
                    1 -> frames.size
                    2 -> slot(13)
                    else -> frames.size + 1
                } else when (step) {
                    0 -> slot(12)
                    1 -> slot(13)
                    2 -> frames.size
                    else -> frames.size + 1
                }
            }
            3 -> {
                val beat = if (animated) (time / 260 % 12).toInt() else 4
                slot(when (beat) {
                    0, 11 -> 0
                    in 1..4 -> 15 + beat
                    5, 6 -> 19
                    else -> 20 + beat - 7
                })
            }
            4 -> slot(36 + (if (animated) (time % 1440 / 360).toInt() else 2))
            else -> slot(24)
        }
        model.draw(canvas, paint, target, index)
        if (pose != 4) return
        val size = target.width()
        val foot = target.bottom - size * .04f
        val diameter = size * .39f
        pinwheel.toyRotation = TaroPinwheel.angle(time / 1000f, null)
        pinwheel.draw(canvas, CareSceneAction.PLAY, target.centerX() + size * .51f,
            foot - diameter * (58f / 134f), diameter, pet = PetType.TARO)
    }

    private var hunt: MokiHunt? = null
    private var insect: MokiInsect? = null
    private var huntTime = 0L
    private var huntAge: PetStage? = null

    private fun drawMoki(canvas: Canvas, model: HomeSpriteFrames) {
        val time = if (animated) elapsed else 0L
        val frames = MokiNinja.previewFrames
        fun draw(frame: Int) = model.draw(canvas, paint, target, frames.indexOf(frame))
        when (pose) {
            1 -> draw(4 + (time / 150 % 4).toInt())
            2 -> {
                val step = if (animated) (time % 1100 / 110).toInt().coerceAtMost(4) else 2
                if ((step > 2) xor (time / 1100 % 2 == 1L)) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
                val phase = minOf(step, 4 - step)
                if (dressed) model.draw(canvas, paint, target, frames.size + phase)
                else draw(if (phase == 0) 4 else 0)
            }
            3 -> {
                if (!animated) return draw(14)
                val tick = time % 2200
                if (huntAge != stage || tick < huntTime) {
                    huntAge = stage
                    hunt = MokiHunt(stage)
                    insect = MokiInsect(stage)
                    huntTime = 0L
                }
                val chase = checkNotNull(hunt)
                val fly = checkNotNull(insect)
                while (huntTime < tick) {
                    val delta = minOf(100L, tick - huntTime)
                    chase.advance(delta / 1000f)
                    huntTime += delta
                }
                draw(chase.frame)
                model.cellBounds(target, frames.indexOf(14), cell)
                val x = cell.left + cell.width() * fly.tipU
                val y = cell.top + cell.height() * (fly.tipV + model.mokiStrikeOffset)
                val clearance = if (dressed) x else target.centerX() + target.width() * .43f
                fly.draw(canvas, chase, x, y, cell.width(), clearance)
            }
            4 -> draw(if (!animated || time % 1680 in 420L..<840L) 12 else 0)
            else -> draw(0)
        }
    }

    private fun drawLumi(canvas: Canvas, model: HomeSpriteFrames) {
        val step = (elapsed % 1100 / 110).toInt().coerceAtMost(4)
        val frame = when (pose) {
            1 -> 4 + (elapsed / 115 % 8).toInt()
            2 -> if (!animated) 14 else if (dressed) ASTRAL_TURN[step] else 12 + step.coerceAtMost(3)
            3 -> if (!animated) 38 else 36 + (elapsed / 620 % 4).toInt()
            else -> 0
        }
        // The outgoing three-quarter pose shares its texture with the incoming one.
        val reverse = pose == 2 && elapsed / 1100 % 2 == 1L
        val mirror = LumiOrb.mirrored(frame) && !(pose == 2 && step == 3 && dressed)
        if ((mirror xor reverse) && !(dressed && frame == 14)) {
            canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        }
        val index = LumiAstral.previewFrames.indexOf(frame)
        val orb = if (pose == 3) model.magicOrbs?.get(frame - 36) else null
        val seconds = elapsed / 1000f
        if (orb != null) {
            model.cellBounds(target, index, cell)
            LumiMagicPainter.drawAura(canvas, cell.centerX(), cell.centerY(), cell.width(),
                seconds, 1f, !animated, orb.u, orb.v)
        }
        model.draw(canvas, paint, target, index)
        if (orb != null) LumiMagicPainter.drawMotes(canvas, cell.centerX(), cell.centerY(), cell.width(),
            seconds, 1f, !animated, orb.u, orb.v, (elapsed % 2480) / 2480f)
    }

    private companion object {
        val ASTRAL_TURN = intArrayOf(12, 13, 14, 13, 15)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        last = 0
        if (hasWindowFocus) invalidate()
    }
}
