package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.PetStageVisuals
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.store.*
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.*

/** Only the local trial follows navigation. A quote and a confirmation are never restored. */
internal class ThemeTrial {
    var pet: PetType? = null
    var stage: PetStage? = null
    var time = 0
    var compare = false
    var offset = 0

    fun start(room: StoreRoomArt) {
        if (pet == room.pet) return
        pet = room.pet
        stage = room.stage
        time = 0
        compare = false
        offset = 0
    }

    fun save(out: Bundle) {
        out.putString("trialRoomPet", pet?.name)
        out.putString("trialRoomStage", stage?.name)
        out.putInt("trialRoomTime", time)
        out.putBoolean("trialRoomCompare", compare)
        out.putInt("trialRoomOffset", offset)
    }

    fun restore(state: Bundle) {
        pet = PetType.entries.find { it.name == state.getString("trialRoomPet") }
        stage = PetStage.entries.find { it.name == state.getString("trialRoomStage") }
        time = state.getInt("trialRoomTime").coerceIn(0, 2)
        compare = state.getBoolean("trialRoomCompare")
        offset = state.getInt("trialRoomOffset").coerceAtLeast(0)
    }
}

/** A fitting card for one room theme, isolated from the editable room and its equipment. */
internal class RoomThemeShelf(
    context: Context,
    private val shop: StoreFragment,
    private val offer: RoomTheme,
    private val trial: ThemeTrial,
    private val scope: CoroutineScope,
    private val images: DecorationSprites,
    private val visible: () -> Boolean,
) : ScrollView(context) {
    private val model = shop.getStoreViewModel()
    private val title = context.getString(offer.title)
    private val status = HomeUi.text(context, "", 15f)
    private val picture = RoomThemePreview(context)
    private val hours = listOf(R.string.room_theme_morning, R.string.room_theme_dusk, R.string.room_theme_night)
    private val time = StoreFilters(context)
    private val age = StoreFilters(context)
    private val compare = HomeUi.button(context, "") { trial.compare = !trial.compare; revealTrial() }
    private val action = HomeUi.button(context, "", primary = true) { activate() }
    private val hint = HomeUi.text(context, "", 14f)
    private var base: StoreRoomArt? = null
    private var pieces = emptyList<Pair<HomeDecorationEntity, Bitmap?>>()
    private var positions: List<HomeDecorationEntity>? = null
    private var theme: RoomWall? = null
    private var fixtures: Home3dArtwork? = null
    private var alternate: Bitmap? = null
    private var look: PetLook? = null
    private var drawing: Job? = null
    private var confirmation: AlertDialog? = null
    private var ready = false
    private var failed = false
    private var quoted: StoreUiState? = null
    internal val loaded get() = ready && !failed && picture.visibility == VISIBLE

    init {
        val card = HomeUi.card(context)
        val pad = HomeUi.dp(context, 12)
        card.setPadding(pad, pad, pad, pad)
        card.addView(HomeUi.text(context, title, 20f))
        status.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        card.addView(status)
        card.addView(picture, -1, -2)
        card.addView(time, -1, -2)
        card.addView(age, -1, -2)
        card.addView(compare)
        card.addView(HomeUi.text(context, context.getString(R.string.room_theme_scope), 14f))
        card.addView(hint)
        card.addView(action)
        addView(card, -1, -2)
        setPadding(pad, pad, pad, pad)
        clipToPadding = false
    }

    fun bind(scene: StoreRoomArt, placed: List<HomeDecorationEntity>, equipped: PetLook?) {
        val previous = base
        if (previous != null && previous.pet == scene.pet && previous.stage == scene.stage &&
            look == equipped && positions == placed && !failed) {
            base = scene
            showTrial()
            return
        }
        trial.start(scene)
        drawing?.cancel()
        confirmation?.dismiss()
        base = scene
        positions = placed
        look = equipped
        ready = false
        failed = false
        alternate = null
        fixtures = null
        pieces = emptyList()
        picture.visibility = INVISIBLE
        time.setChoices(hours, trial.time) { trial.time = it; revealTrial() }
        val ages: List<Int> = PetStage.entries.map { PetStageVisuals.stageLabel(scene.pet, it) }
        age.setChoices(ages, (trial.stage ?: scene.stage).ordinal) {
            trial.stage = PetStage.entries[it]
            revealTrial()
        }
        renderWallet()
        drawing = scope.launch {
            try {
                theme = offer.open()
                if (theme != null) {
                    val other = if (scene.stage == PetStage.BABY) PetStage.ADULT else PetStage.BABY
                    // A second age must not evict the pet's current portrait from the shared tab cache.
                    alternate = if (equipped == null) renderExtraPose(context.applicationContext, scene.pet, other)
                        else equipped.showcasePortrait(context.applicationContext, other)
                    fixtures = Home3dArtwork.storeFixtures(context, scene.pet)
                    pieces = placed.filter { it.petId == scene.pet.name.lowercase() }
                        .sortedBy { it.row }.map { it to images.sprite(scene.pet, it.decorationId) }
                }
                failed = theme == null || alternate == null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
            ensureActive()
            ready = true
            showTrial()
            post { if (isAttachedToWindow) scrollTo(0, trial.offset) }
        }
    }

    private fun revealTrial() {
        showTrial()
        picture.post {
            if (loaded && picture.isAttachedToWindow) {
                picture.requestRectangleOnScreen(android.graphics.Rect(0, 0, picture.width, picture.height), true)
            }
        }
    }

    private fun showTrial() {
        val room = base ?: return
        val stage = trial.stage ?: room.stage
        val name = context.getString(room.environment.title)
        compare.text = if (trial.compare) context.getString(R.string.room_theme_back)
            else context.getString(R.string.room_theme_compare, name)
        compare.isSelected = trial.compare
        val portrait = if (stage == room.stage) room.portrait else alternate
        val show = ready && !failed && portrait != null && !room.loading
        picture.visibility = if (show) VISIBLE else INVISIBLE
        if (show) {
            picture.contentDescription = context.getString(R.string.room_theme_preview,
                if (trial.compare) name else title, context.getString(room.pet.displayNameResId),
                context.getString(PetStageVisuals.stageLabel(room.pet, stage)), context.getString(hours[trial.time]))
            picture.bind(room.copy(stage = stage, portrait = portrait), theme.takeUnless { trial.compare },
                when (trial.time) { 0 -> 9; 1 -> 18; else -> 22 }, pieces, fixtures)
        }
        renderWallet()
    }

    fun renderWallet() {
        val scene = base ?: return
        val wallet = model.uiState.value
        val pet = context.getString(scene.pet.displayNameResId)
        val current = wallet.themes.selected == offer.product
        val owned = offer.product in wallet.themes.owned
        val short = !owned && wallet.balance < offer.price
        val unavailable = failed || (!scene.loading && scene.portrait == null)
        status.text = when {
            unavailable -> context.getString(R.string.room_theme_unavailable)
            current -> context.getString(R.string.room_theme_active, pet)
            owned -> context.getString(R.string.home_owned)
            else -> context.coinQuantity(offer.price)
        }
        status.showCoinIcon(!owned && !unavailable)
        val message = if (short && wallet.hasLoadedBalance) shop.earningHint(offer.price - wallet.balance) else ""
        hint.text = message
        action.text = when {
            current -> context.getString(R.string.room_theme_remove, context.getString(scene.environment.title))
            owned -> context.getString(R.string.room_theme_apply, pet)
            short -> context.getString(R.string.store_open_coins)
            else -> context.getString(R.string.checkout_confirm_item, context.coinQuantity(offer.price))
        }
        action.contentDescription = listOf(title, context.getString(R.string.room_theme_scope),
            status.text, action.text).joinToString(". ")
        // Never sell a different wall while the included room is on screen.
        action.visibility = if (trial.compare) GONE else VISIBLE
        hint.visibility = if (trial.compare || message.isBlank()) GONE else VISIBLE
        action.isEnabled = !trial.compare && (loaded || current) && wallet.hasLoadedBalance &&
            wallet.selectedPet == scene.pet && wallet.activeOperation == null &&
            !wallet.isRefreshing && !wallet.isInitialLoading && !wallet.savingReward
        compare.isEnabled = loaded
        quoted = wallet
    }

    private fun activate() {
        val wallet = quoted ?: return
        val pet = base?.pet ?: return
        if (!action.isEnabled || !visible() || shop.rewardInProgress() || confirmation != null) return
        val now = model.uiState.value
        if (wallet.selectedPet != pet || now.selectedPet != pet || wallet.themes != now.themes ||
            wallet.balance != now.balance || now.activeOperation != null) {
            renderWallet()
            return
        }
        if (offer.product in wallet.themes.owned) {
            model.changeTheme(offer, pet, wallet.themes.selected)
        } else if (wallet.balance < offer.price) {
            rememberOffset()
            shop.openCoinsForItem(offer.product, StoreSection.DECORATIONS)
        } else {
            val remaining = context.coinQuantity(wallet.balance - offer.price)
            confirmation = MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
                .setTitle(title)
                .setMessage(context.getString(R.string.room_theme_pay, remaining))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(action.text) { _, _ ->
                    if (visible() && !shop.rewardInProgress() && base?.pet == pet && loaded) {
                        model.purchaseTheme(offer, pet, wallet.balance)
                    }
                }
                .create().also { window ->
                    window.setOnDismissListener {
                        if (confirmation === window) confirmation = null
                        if (visible()) action.requestFocus()
                    }
                    window.showStoreActions()
                }
        }
    }

    fun rememberOffset() {
        if (loaded) trial.offset = scrollY
    }

    fun release() {
        rememberOffset()
        confirmation?.dismiss()
        drawing?.cancel()
        picture.stop()
    }
}
