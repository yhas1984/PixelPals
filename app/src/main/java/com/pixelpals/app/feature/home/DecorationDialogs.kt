package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.store.coinQuantity
import com.pixelpals.app.feature.store.showStoreActions
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class DecorationPreview(context: Context, private val item: Decoration, private val pet: PetType = PetType.CORGI) : View(context) {
    private val painter: HomeScenePainter = HomeScenePainter()
    private val bounds: RectF = RectF()
    private val bitmapPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadGeneration: AtomicInteger = AtomicInteger(0)
    private var art: Bitmap? = null
    init {
        contentDescription = DecorationPresentation.title(context, item, pet)
        minimumHeight = HomeUi.dp(context, 150)
        val base = androidx.core.content.ContextCompat.getColor(context, R.color.surface_subtle)
        val accent = com.pixelpals.app.core.visuals.CompanionPalette.forPet(pet,
            com.pixelpals.app.core.stage.PetStageRegistry.stageOf(pet)).accent
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(base, androidx.core.graphics.ColorUtils.blendARGB(base, accent, .20f))
        ).apply { cornerRadius = HomeUi.dp(context, 16).toFloat() }
    }
    init {
        val generation: Int = loadGeneration.incrementAndGet()
        scope.launch {
            val loaded: Bitmap? = try { Home3dArtwork.loadPreview(context, pet, item.id) } catch (_: Exception) { null }
            post { if (generation == loadGeneration.get()) { art = loaded; invalidate() } }
        }
    }
    override fun onDetachedFromWindow() {
        loadGeneration.incrementAndGet()
        scope.cancel()
        super.onDetachedFromWindow()
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int): Unit {
        // A dialog supplies AT_MOST: plain View otherwise consumes its entire height.
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(suggestedMinimumHeight, heightMeasureSpec))
    }
    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        val size: Float = minOf(width.toFloat(), height.toFloat()) * .88f
        bounds.set((width - size) / 2, (height - size) / 2, (width + size) / 2, (height + size) / 2)
        val bitmap: Bitmap? = art
        if (bitmap == null) {
            painter.drawObject(canvas, item, bounds, pet = pet)
            return
        }
        val scale: Float = minOf(bounds.width() / bitmap.width, bounds.height() / bitmap.height)
        val drawnWidth: Float = bitmap.width * scale
        val drawnHeight: Float = bitmap.height * scale
        canvas.drawBitmap(bitmap, null, RectF(
            bounds.centerX() - drawnWidth / 2f,
            bounds.bottom - drawnHeight,
            bounds.centerX() + drawnWidth / 2f,
            bounds.bottom,
        ), bitmapPaint)
    }
}

/** Reserve room for the usage and spending details before allocating the picture. */
private class StorePreviewScroll(context: Context, private val scene: StoreDecorationStage) :
    android.widget.ScrollView(context) {
    private val preferred = HomeUi.dp(context, 200)
    // A two-line product title plus two stacked actions can leave under 80 dp for the preview.
    private val minimum = HomeUi.dp(context, if (resources.configuration.fontScale >= 1.3f) 76 else 96)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        scene.layoutParams.height = preferred
        getChildAt(0).forceLayout()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val overflow = getChildAt(0).measuredHeight - measuredHeight
        if (overflow > 0) {
            // At large font sizes the rest is still reachable by scrolling.
            scene.layoutParams.height = (preferred - overflow).coerceAtLeast(minimum)
            getChildAt(0).forceLayout()
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }
}

object DecorationDialogs {
    fun show(context: Context, item: Decoration, world: CompanionWorld, pet: PetType, model: CompanionViewModel,
             onUse: ((CareSceneAction) -> Unit)? = null, onPlaceByTouch: (() -> Unit)? = null): Unit {
        val (dialog, column) = buildDialog(context, item, pet)
        column.addView(HomeUi.button(context, context.getString(R.string.home_place), true) {
            dialog.dismiss()
            if (onPlaceByTouch != null && !HomeGrid.full(world.placements)) onPlaceByTouch()
            else choosePosition(context, item, world, pet, model)
        })
        if (onPlaceByTouch != null) column.addView(HomeUi.button(context, context.getString(R.string.home_place_buttons)) {
            dialog.dismiss(); choosePosition(context, item, world, pet, model)
        })
        column.addView(HomeUi.button(context, context.getString(R.string.home_stored)) {
            model.perform { model.repository.store(pet, item.id) }; dialog.dismiss()
        })
        item.action?.let { action ->
            if (onUse != null) {
                column.addView(HomeUi.button(context, context.getString(R.string.home_use)) { dialog.dismiss(); onUse(action) })
            }

        }
        dialog.show()
    }

    internal fun showStore(
        context: Context,
        item: Decoration,
        owned: Boolean,
        rooms: StateFlow<StoreRoomArt?>,
        balance: Int?,
        scope: CoroutineScope,
        images: DecorationSprites?,
        earningHint: String? = null,
        pinned: Boolean = false,
        onDesktop: (() -> Unit)? = null,
        onClosed: (AlertDialog) -> Unit,
        onBuy: () -> Unit,
    ): AlertDialog {
        val room = requireNotNull(rooms.value)
        val title = DecorationPresentation.title(context, item, room.pet)
        val scene = StoreDecorationStage(context).apply {
            id = R.id.decorScene
            contentDescription = title
            bind(room, item, null, true)
        }
        val column = HomeUi.column(context)
        column.setPadding(column.paddingLeft, HomeUi.dp(context, 8), column.paddingRight, HomeUi.dp(context, 4))
        column.addView(scene, -1, HomeUi.dp(context, 200))
        val ownedGame = owned && item.use.roomPlay && !item.isCareToy
        val scopeText = when (item.use) {
            DecorationUse.PLAY_BOTH -> if (owned) R.string.decor_visiting_game_owned else R.string.decor_scope_visiting_game
            DecorationUse.PLAY_HOME -> if (owned) R.string.decor_room_game_owned else R.string.decor_scope_room_game
            DecorationUse.DISPLAY -> R.string.decor_scope_home
            else -> R.string.decor_scope_desktop
        }
        column.addView(HomeUi.text(context, context.getString(scopeText), 14f).apply {
            setPadding(0, HomeUi.dp(context, 4), 0, 0)
        })
        val row = StoreDecoration(item, room, owned, false, false, false)
        val dialog = com.google.android.material.dialog.MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
            .setTitle(title)
            .setView(StorePreviewScroll(context, scene).apply { addView(column) })
            .setNegativeButton(if (row.forSale && balance != null) android.R.string.cancel else R.string.home_done, null)
        if (row.forSale && balance != null) {
            val action = if (balance < item.price) {
                column.addView(HomeUi.text(context, row.status(context), 15f))
                earningHint?.let { column.addView(HomeUi.text(context, it, 14f)) }
                context.getString(R.string.store_open_coins)
            } else {
                column.addView(HomeUi.text(context, context.getString(R.string.checkout_after,
                    context.coinQuantity(balance - item.price)), 15f))
                context.getString(R.string.checkout_confirm_item, context.coinQuantity(item.price))
            }
            dialog.setPositiveButton(action) { _, _ -> onBuy() }
        } else {
            if (!ownedGame) {
                val info = if (owned) context.getString(R.string.home_owned_place_hint) else row.status(context)
                column.addView(HomeUi.text(context, info, 15f))
            }
            if (owned && item.use.desktop && onDesktop != null) {
                dialog.setPositiveButton(if (pinned) R.string.decor_unpin else R.string.home_desktop_object) { _, _ ->
                    onDesktop()
                }
            }
        }
        val job = scope.launch {
            val sprite = if (images != null) images.sprite(room.pet, item.id)
                else Home3dArtwork.loadPreview(context, room.pet, item.id)
            // A quick tap can open the dialog before the room has finished loading.
            rooms.filterNotNull().collect { latest ->
                if (latest.pet == room.pet) scene.bind(latest, item, sprite, true)
            }
        }
        return dialog.create().also { window ->
            window.setOnDismissListener {
                job.cancel()
                onClosed(window)
            }
            window.showStoreActions()
        }
    }

    private fun buildDialog(context: Context, item: Decoration, pet: PetType): Pair<AlertDialog, android.widget.LinearLayout> {
        val column: android.widget.LinearLayout = HomeUi.column(context)
        column.addView(DecorationPreview(context, item, pet), android.widget.LinearLayout.LayoutParams(-1, HomeUi.dp(context, 150)))
        val dialog: AlertDialog = AlertDialog.Builder(context)
            .setTitle(DecorationPresentation.title(context, item, pet))
            .setView(column)
            .setNegativeButton(R.string.home_done, null)
            .create()
        return dialog to column
    }

    private fun choosePosition(context: Context, item: Decoration, world: CompanionWorld, pet: PetType, model: CompanionViewModel): Unit {
        val positions: List<Pair<Int, Int>> = (0 until HomeGrid.ROWS).flatMap { row -> (0 until HomeGrid.COLUMNS).map { it to row } }
            .filter { (column, row) -> world.placements.none { it.decorationId != item.id && it.column == column && it.row == row } }
        if (positions.isEmpty()) {
            FullRoomPlacement().show(context, pet, item, world.placements, model)
            return
        }
        AlertDialog.Builder(context).setTitle(R.string.home_place)
            .setItems(positions.map { context.getString(R.string.home_named_slot, context.resources.getStringArray(R.array.home_depth_names)[it.second], context.resources.getStringArray(R.array.home_side_names)[it.first]) }.toTypedArray()) { _, index ->
                val position: Pair<Int, Int> = positions[index]
                model.perform {
                    if (!model.repository.place(pet, item.id, position.first, position.second))
                        Toast.makeText(context, R.string.home_occupied, Toast.LENGTH_LONG).show()
                }
            }.show()
    }
}
