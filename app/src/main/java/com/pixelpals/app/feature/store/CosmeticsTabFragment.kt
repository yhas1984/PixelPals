package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.feature.home.CompanionPreview
import com.pixelpals.app.feature.home.HomeUi
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.pixelpals.app.R
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.databinding.FragmentStoreListBinding
import com.pixelpals.app.feature.rewards.RewardKind
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class CosmeticsTabFragment : Fragment() {
    private var bindingReference: FragmentStoreListBinding? = null
    private val binding: FragmentStoreListBinding
        get() = requireNotNull(bindingReference)
    private val analytics: AnalyticsTracker by lazy { AppServices.analytics(requireContext()) }
    private lateinit var storeFragment: StoreFragment
    private lateinit var adapter: CosmeticCatalogAdapter
    private var previewDialog: AlertDialog? = null
    private var fitting: LookFittingRoom? = null
    private var reopen: Pair<PetLook, PetStage>? = null
    private var returnItem: CoinItemGoal? = null
    private var returnPosition: ExtraPosition? = null
    private var sample: ExtraFitting? = null
    private var restoredSample: Bundle? = null
    private var openItem: CoinItemGoal? = null
    private val lookIcons = mutableMapOf<PetLook, android.graphics.Bitmap?>()
    private var filters = ExtraFilters()
    private var resetScroll = false
    private var portrait: android.graphics.Bitmap? = null
    private var portraitKey: Triple<PetType, PetStage, PetLook?>? = null
    private var portraitJob: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val look = PetLook.byProduct(savedInstanceState?.getString("fittingLook"))
        val age = PetStage.entries.find { it.name == savedInstanceState?.getString("fittingAge") }
        if (look != null && age != null) reopen = look to age
        val reviewPet = PetType.entries.find { it.name == savedInstanceState?.getString("reviewPet") }
        val reviewId = savedInstanceState?.getString("reviewExtra")
        if (reviewPet != null && reviewId != null) returnItem = CoinItemGoal(reviewId, StoreSection.COSMETICS, reviewPet)
        restoredSample = savedInstanceState?.getBundle("sample")
        filters = ExtraFilters(
            ExtraType.entries.firstOrNull { it.name == savedInstanceState?.getString("type") } ?: ExtraType.ALL,
            ExtraCollection.entries.firstOrNull { it.name == savedInstanceState?.getString("collection") } ?: ExtraCollection.ALL,
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        (openItem ?: returnItem)?.let {
            outState.putString("reviewExtra", it.id)
            outState.putString("reviewPet", it.pet.name)
        }
        outState.putBundle("sample", sample?.snapshot() ?: restoredSample)
        (fitting?.let { it.look to it.previewStage } ?: reopen)?.let {
            outState.putString("fittingLook", it.first.product)
            outState.putString("fittingAge", it.second.name)
        }
        outState.putString("type", filters.type.name)
        outState.putString("collection", filters.collection.name)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val inflatedBinding: FragmentStoreListBinding = FragmentStoreListBinding.inflate(
            inflater,
            container,
            false,
        )
        bindingReference = inflatedBinding
        return inflatedBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storeFragment = requireParentFragment() as StoreFragment
        parentFragmentManager.setFragmentResultListener(StoreSection.COSMETICS.name, viewLifecycleOwner) { _, result ->
            val look = PetLook.byProduct(result.getString("look"))
            val age = PetStage.entries.find { it.name == result.getString("age") }
            reopen = if (look != null && age != null) look to age else null
            val pet = PetType.entries.find { it.name == result.getString("pet") }
            val id = result.getString("item")
            returnItem = if (pet != null && id != null) CoinItemGoal(id, StoreSection.COSMETICS, pet) else null
            if (isResumed) render(storeFragment.getStoreViewModel().uiState.value)
        }
        adapter = CosmeticCatalogAdapter(::handleCosmeticAction, ::previewCosmetic, ::openLook) { header ->
            if (header.stableId == "reset") confirmReset()
            else updateFilters(filters.copy(type = ExtraType.NEW))
        }
        binding.storeList.layoutManager = LinearLayoutManager(requireContext())
        binding.storeList.adapter = adapter
        adapter.stateRestorationPolicy = androidx.recyclerview.widget.RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.extraCategory.setOnClickListener {
            val types = filters.types(storeFragment.getStoreViewModel().uiState.value)
            choose(binding.extraCategory, types.map { it.label }, types.indexOf(filters.type).coerceAtLeast(0)) {
                updateFilters(filters.copy(type = types[it]))
            }
        }
        binding.activeCategory.setOnClickListener { updateFilters(filters.copy(type = ExtraType.ALL)) }
        binding.extraCollection.setChoices(ExtraCollection.entries.map { it.label }, filters.collection.ordinal) {
            updateFilters(filters.copy(collection = ExtraCollection.entries[it]))
        }
        collectUiState()
    }

    override fun onDestroyView() {
        previewDialog?.dismiss()
        previewDialog = null
        portraitJob?.cancel()
        portraitJob = null
        lookIcons.clear()
        portrait = null
        portraitKey = null
        binding.storeList.adapter = null
        adapter.submitList(null)
        bindingReference = null
        super.onDestroyView()
    }

    private fun collectUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(storeFragment.getStoreViewModel().uiState, TrialAppearance.changes) { state, _ -> state }
                    .collect(::render)
            }
        }
    }

    private fun choose(button: View, labels: List<Int>, selected: Int, onChoice: (Int) -> Unit) {
        val popup = PopupMenu(requireContext(), button)
        labels.forEachIndexed { index, label -> popup.menu.add(0, index, index, label) }
        popup.menu.setGroupCheckable(0, true, true)
        popup.menu.getItem(selected).isChecked = true
        popup.setOnMenuItemClickListener { onChoice(it.itemId); true }
        popup.show()
    }

    private fun updateFilters(next: ExtraFilters) {
        filters = if (next.type == ExtraType.FLOAT && next.collection != ExtraCollection.OWNED)
            next.copy(type = ExtraType.ALL) else next
        binding.extraCollection.select(filters.collection.ordinal)
        resetScroll = true
        render(storeFragment.getStoreViewModel().uiState.value)
    }

    private fun confirmReset() {
        val model = storeFragment.getStoreViewModel()
        val quote = model.uiState.value
        if (previewDialog != null || storeFragment.rewardInProgress()) return
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(R.string.extra_reset)
            .setMessage(getString(R.string.extra_reset_body, getString(quote.selectedPet.displayNameResId)))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.extra_reset) { _, _ ->
                if (isResumed && !storeFragment.rewardInProgress()) model.resetAppearance(quote)
            }.create()
        previewDialog = dialog
        dialog.setOnDismissListener { if (previewDialog === dialog) previewDialog = null }
        dialog.show()
    }

    private fun showEquipment(state: StoreUiState, wearingLook: Boolean) {
        val show = filters.collection == ExtraCollection.OWNED && filters.type == ExtraType.ALL &&
            !state.isInitialLoading && state.cosmetics.isNotEmpty()
        binding.equippedExtras.isVisible = show
        if (!show) {
            binding.equippedMotion.isVisible = false
            return
        }
        // A paused family may still be available to a previous owner.
        val available = filters.types(state)
        binding.equippedTouch.isVisible = ExtraType.TOUCH in available
        binding.equippedTrail.isVisible = ExtraType.TRAIL in available
        binding.equippedMotion.isVisible = binding.equippedTouch.isVisible || binding.equippedTrail.isVisible
        val visible = state.equipment.visible(wearingLook)
        fun bind(button: android.widget.Button, item: Cosmetic?, category: ExtraType, title: Int) {
            val label = getString(title)
            val heading = if (item != null && item.id !in visible) getString(R.string.extra_slot_paused, label) else label
            button.text = heading + "\n" + (item?.displayName ?: getString(R.string.extra_slot_choose))
            button.setOnClickListener {
                updateFilters(ExtraFilters(category, if (item == null) ExtraCollection.ALL else ExtraCollection.OWNED))
            }
        }
        bind(binding.equippedTint, state.equipment.tint, ExtraType.TINT, R.string.extra_slot_tint)
        bind(binding.equippedTouch, state.equipment.touch, ExtraType.TOUCH, R.string.extra_touches)
        bind(binding.equippedTrail, state.equipment.trail, ExtraType.TRAIL, R.string.extra_trails)
        val animated = state.equipment.animated
        if (animated?.retired == true) bind(binding.equippedAura, animated, ExtraType.FLOAT, R.string.extra_slot_float)
        else bind(binding.equippedAura, animated, ExtraType.AURA, R.string.extra_slot_aura)
    }

    private fun render(state: StoreUiState) {
        filters = filters.copy(wishes = storeFragment.wishes.list(state), rotation = storeFragment.wishes.rotation)
        val looks = PetLook.allFor(state.selectedPet)
        if (fitting?.look?.let { it !in looks } == true) previewDialog?.dismiss()
        if (openItem?.pet?.let { it != state.selectedPet } == true) previewDialog?.dismiss()
        resumeReview(state)
        if (!state.isInitialLoading && filters.type !in filters.types(state)) {
            filters = filters.copy(type = ExtraType.ALL)
        }
        if (sample?.pet?.let { it != state.selectedPet } == true) previewDialog?.dismiss()
        fitting?.render(state)
        sample?.render(state)
        val category = getString(filters.type.label)
        binding.extraCategory.contentDescription = getString(R.string.extra_filter_type, category)
        binding.activeCategory.isVisible = filters.type != ExtraType.ALL
        binding.activeCategory.text = "$category   ×"
        binding.activeCategory.contentDescription = "$category · " + getString(R.string.extra_clear)
        val stage = PetStageRegistry.stageOf(state.selectedPet)
        val visibleLook = looks.singleOrNull { it.equipped() }
        val key = Triple(state.selectedPet, stage, visibleLook ?: PetLook.forPet(state.selectedPet))
        val wearing = visibleLook != null
        showEquipment(state, wearing)
        if (!state.isInitialLoading && portraitKey != key) {
            portraitKey = key
            portrait = null
            lookIcons.clear()
            portraitJob?.cancel()
            portraitJob = viewLifecycleOwner.lifecycleScope.launch {
                val pose = async { storeFragment.portraits.load(key.first, stage, null) }
                // Load the active card first so the effects can reuse its portrait.
                for (look in looks.sortedByDescending { it == key.third }) {
                    val icon = storeFragment.portraits.card(look, stage, key.third)
                    if (portraitKey != key || bindingReference == null) return@launch
                    lookIcons[look] = icon
                    if (!pose.isCompleted || looks.size > 1) render(storeFragment.getStoreViewModel().uiState.value)
                }
                val bitmap = pose.await()
                if (portraitKey == key && bindingReference != null) {
                    portrait = bitmap
                    render(storeFragment.getStoreViewModel().uiState.value)
                }
            }
        }
        val rows = filters.rows(state, stage, portrait, lookIcons, visibleLook)
        val empty = rows.isEmpty() && !state.isInitialLoading
        binding.storeEmptyState.visibility = if (empty) View.VISIBLE else View.GONE
        binding.storeList.visibility = if (empty) View.GONE else View.VISIBLE
        val missing = state.cosmetics.isEmpty()
        binding.storeEmptyMessage.setText(if (missing) R.string.extra_unavailable else R.string.extra_empty)
        binding.storeEmptyAction.setText(if (missing) R.string.selection_retry else R.string.extra_clear)
        binding.storeEmptyAction.setOnClickListener {
            if (missing) storeFragment.getStoreViewModel().refresh() else updateFilters(ExtraFilters())
        }
        val list = binding.storeList
        adapter.submitList(rows) {
            if (bindingReference?.storeList !== list || state.isInitialLoading) return@submitList
            val previous = returnPosition
            if (previous != null && rows.isNotEmpty()) {
                returnPosition = null
                val index = rows.indexOfFirst { it.stableId == previous.row }
                if (index >= 0) {
                    val offset = (previous.topDp * resources.displayMetrics.density).roundToInt()
                    (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(index, offset)
                }
            } else if (resetScroll) {
                list.scrollToPosition(0)
                resetScroll = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val state = storeFragment.getStoreViewModel().uiState.value
        if (returnItem != null) render(state) else resumeReview(state)
    }

    private fun resumeReview(state: StoreUiState) {
        if (!isResumed || state.isInitialLoading || state.isRefreshing || state.activeOperation != null ||
            storeFragment.getCurrentSection() != StoreSection.COSMETICS) return
        reopen?.let { (look, stage) ->
            reopen = null
            if (look.pet == state.selectedPet && fitting == null) openLook(look, stage)
        }
        restoredSample?.let { saved ->
            restoredSample = null
            val extra = state.cosmetics.find { it.id == saved.getString("id") && !it.retired }
            if (extra != null && saved.getString("pet") == state.selectedPet.name) {
                previewCosmetic(extra, saved)
                return
            }
        }
        val target = returnItem ?: return
        returnItem = null
        if (target.pet != state.selectedPet || SelectedPetStore(requireContext()).load() != target.pet) return
        val id = target.id
        val item = state.cosmetics.find { it.id == id && !it.retired } ?: return
        val wishes = storeFragment.wishes
        val previous = wishes.position(target.pet, id)
        wishes.returned(target.pet, id)
        if (previous != null) {
            filters = filters.copy(type = previous.type, collection = previous.collection)
            binding.extraCollection.select(previous.collection.ordinal)
            returnPosition = previous
            resetScroll = false
        }
        // Returning or restoring a dialog must never toggle an already equipped item.
        if (id in state.equipment || item.productId in state.ownedCosmeticIds) previewCosmetic(item)
        else handleCosmeticAction(item)
    }

    private fun focusItem(id: String, button: Int) {
        if (!isResumed) return
        bindingReference?.storeList?.restoreStoreFocus(button) { adapter.currentList.indexOfFirst { it.stableId == id } }
    }

    internal fun openLook(look: PetLook, stage: PetStage) {
        val model = storeFragment.getStoreViewModel()
        if (model.uiState.value.selectedPet != look.pet) return
        previewDialog?.dismiss()
        val room = LookFittingRoom(requireContext(), viewLifecycleOwner.lifecycleScope, stage, look, { action, balance ->
            if (!storeFragment.rewardInProgress()) model.changeLook(look, action, balance)
        }) {
            storeFragment.goal = look to (fitting?.previewStage ?: stage)
            previewDialog?.dismiss()
            storeFragment.openCoinsTab()
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setView(room)
            .setNegativeButton(R.string.explorer_close, null)
            .create()
        val rewardJob = viewLifecycleOwner.lifecycleScope.launch {
            var panel: RewardPanel? = null
            combine(model.uiState, storeFragment.rewardAds.offers) { state, offers ->
                state to offers
            }.collect { (state, offers) ->
                if (panel == null && !state.isInitialLoading && look !in state.ownedLooks &&
                    look.price - state.balance in 1..RewardKind.INVITE.amount) {
                    panel = RewardPanel(storeFragment, compact = true).also {
                        room.attachRewards(it)
                        room.render(state)
                    }
                }
                panel?.render(state, offers)
            }
        }
        storeFragment.fittingVisibility(look)
        fitting = room
        previewDialog = dialog
        dialog.setOnDismissListener {
            rewardJob.cancel()
            if (fitting === room) storeFragment.fittingVisibility(null)
            room.release()
            if (fitting === room) fitting = null
            if (previewDialog === dialog) previewDialog = null
            focusItem(look.product, R.id.openExplorer)
        }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(requireContext().getColor(R.color.brand_primary))
        room.render(model.uiState.value)
        room.load()
    }

    private fun previewCosmetic(cosmetic: Cosmetic, saved: Bundle? = null) {
        previewDialog?.dismiss()
        val state = storeFragment.getStoreViewModel().uiState.value
        val selected = state.equipment.selectedFor(cosmetic)
        val current = selected?.takeUnless { it.id == cosmetic.id }
        val wearingLook = PetLook.selected(state.selectedPet)
        val proposed = state.equipment.equip(cosmetic)
        val plain = cosmetic.id !in proposed.visible(wearingLook)
        val compareTo = state.equipment.remove(cosmetic.id).visible(wearingLook && !plain)
        val tryingOn = proposed.visible(wearingLook && !plain)
        val previousTrial = saved ?: storeFragment.wishes.trial(state.selectedPet, cosmetic)
        val comparisonName = current?.displayName ?: getString(R.string.extra_compare_plain)
        var trying = previousTrial?.getBoolean("comparing") != true
        val room = if (!cosmetic.retired) ExtraFitting(this, state.selectedPet, cosmetic,
            if (trying) tryingOn else compareTo, previousTrial, plain, comparisonName) else null
        if (room != null && cosmetic.productId !in state.ownedCosmeticIds) {
            room.enableWish(cosmetic.id in filters.wishes) {
                val added = storeFragment.wishes.toggle(state.selectedPet, cosmetic)
                if (added) storeFragment.wishes.remember(state.selectedPet, cosmetic, room.snapshot())
                render(storeFragment.getStoreViewModel().uiState.value)
                added
            }
        }
        sample = room
        val scene = room?.scene ?: CompanionPreview.create(this, state.selectedPet, tryingOn, plainPreview = plain)
        val compare = when {
            current == null -> R.string.extra_compare_plain
            plain -> R.string.extra_compare_saved
            else -> R.string.extra_compare
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(cosmetic.displayName)
            .apply { if (plain && room == null) setMessage(R.string.extra_without_look) }
            .setView(room ?: scene)
            .setNeutralButton(compare, null)
            .setNegativeButton(R.string.home_done, null)
            .apply {
                if (room != null && cosmetic.id !in state.equipment) {
                    setPositiveButton(if (cosmetic.productId in state.ownedCosmeticIds)
                        R.string.store_equip_button else R.string.store_buy_button) { _, _ ->
                        val latest = storeFragment.getStoreViewModel().uiState.value
                        if (isResumed && latest.selectedPet == state.selectedPet && cosmetic.id !in latest.equipment) {
                            if (cosmetic.productId !in latest.ownedCosmeticIds)
                                storeFragment.wishes.remember(state.selectedPet, cosmetic, room.snapshot())
                            handleCosmeticAction(cosmetic)
                        }
                    }
                }
            }
            .create()
        previewDialog = dialog
        dialog.setOnDismissListener {
            if (room == null) scene.releasePet() else room.release()
            if (sample === room) sample = null
            if (previewDialog === dialog) {
                previewDialog = null
                focusItem(cosmetic.id, R.id.btnCosmeticPreview)
            }
        }
        dialog.showStoreActions()
        if (room != null && cosmetic.id !in state.equipment) {
            room.attachDecision(dialog.getButton(AlertDialog.BUTTON_POSITIVE), state)
        }
        val toggle = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        fun showComparisonState() {
            dialog.setTitle(if (trying) cosmetic.displayName else comparisonName)
            toggle.setText(if (trying) compare else R.string.extra_compare_try)
        }
        if (!trying) showComparisonState()
        toggle.setOnClickListener {
            trying = !trying
            scene.equipment = if (trying) tryingOn else compareTo
            room?.compare(trying)
            showComparisonState()
        }
    }

    private fun handleCosmeticAction(cosmetic: Cosmetic) {
        val viewModel: StoreViewModel = storeFragment.getStoreViewModel()
        val state: StoreUiState = viewModel.uiState.value
        val action: CosmeticAction = StoreCatalogPolicy.cosmeticAction(
            isOwned = cosmetic.productId in state.ownedCosmeticIds,
            isEquipped = cosmetic.id in state.equipment,
        )
        when (action) {
            CosmeticAction.EQUIPPED -> viewModel.unequipCosmetic(cosmetic)
            CosmeticAction.EQUIP -> showCosmeticConfirmation(cosmetic, state, buying = false)
            CosmeticAction.BUY -> {
                val price = cosmetic.coinPrice ?: return
                if (state.balance < price) showInsufficientCoins(cosmetic, price, state.balance)
                else showCosmeticConfirmation(cosmetic, state, buying = true)
            }
        }
    }

    private fun showCosmeticConfirmation(cosmetic: Cosmetic, state: StoreUiState, buying: Boolean) {
        previewDialog?.dismiss()
        val price = cosmetic.coinPrice ?: 0
        val proposed = state.equipment.equip(cosmetic).visible(PetLook.selected(state.selectedPet))
        val trial = if (buying && cosmetic.pilot) storeFragment.wishes.trial(state.selectedPet, cosmetic) else null
        // Below this height Material stacks the three actions, but reserves space
        // for only the first one when a custom view and the buttons compete.
        val compact = buying && with(resources.configuration) {
            screenHeightDp < 660 || fontScale > 1.3f || screenWidthDp < 360
        }
        val scene = if (compact) null else CompanionPreview.create(this, state.selectedPet, proposed,
            sample = cosmetic.takeIf { it.pilot },
            trialStage = PetStage.entries.find { it.name == trial?.getString("age") },
            desktop = trial?.getBoolean("desktop") == true)
        val message = buildList {
            if (buying) {
                val context = requireContext()
                add(getString(R.string.store_confirm_cosmetic_purchase, cosmetic.displayName, context.coinQuantity(price),
                    context.coinQuantity(state.balance - price)))
                add(getString(R.string.extra_all_pets) + " · " + getString(state.selectedPet.displayNameResId))
            }
            if (cosmetic.id !in proposed) add(getString(R.string.look_pauses_notice))
            val previous = state.equipment.selectedFor(cosmetic)
            if (previous != null && previous.id != cosmetic.id) {
                add(getString(R.string.extra_replaces, previous.displayName))
            }
        }
        // A message panel and a separate custom panel can push the action bar outside
        // a short window. Keep all the variable-height content in one scrolling panel.
        val body = if (scene == null) null else android.widget.ScrollView(requireContext()).apply {
            val column = HomeUi.column(context).apply { setPadding(0, 0, 0, 0) }
            if (message.isNotEmpty()) {
                val inset = HomeUi.dp(context, 20)
                column.addView(HomeUi.text(context, message.joinToString("\n\n"), 15f).apply {
                    setPadding(inset, HomeUi.dp(context, 12), inset, HomeUi.dp(context, 12))
                })
            }
            column.addView(scene, -1, -2)
            addView(column)
        }
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(if (buying) getString(R.string.store_confirm_purchase_title) else cosmetic.displayName)
            .apply {
                if (body != null) setView(body)
                else setMessage(message.joinToString("\n"))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .apply {
                if (buying) setNeutralButton(R.string.extra_save) { _, _ ->
                    if (isResumed && !storeFragment.rewardInProgress())
                        purchaseCosmetic(cosmetic, price, state, equip = false)
                }
            }
            .setPositiveButton(if (buying) R.string.checkout_extra else R.string.store_equip_button) { _, _ ->
                if (!isResumed || storeFragment.rewardInProgress()) return@setPositiveButton
                if (buying) purchaseCosmetic(cosmetic, price, state)
                else if (storeFragment.getStoreViewModel().uiState.value.selectedPet == state.selectedPet)
                    storeFragment.getStoreViewModel().equipCosmetic(cosmetic)
            }.create()
        openItem = if (buying) CoinItemGoal(cosmetic.id, StoreSection.COSMETICS, state.selectedPet) else null
        previewDialog = dialog
        dialog.setOnDismissListener {
            scene?.releasePet()
            closeReview(dialog, cosmetic.id)
        }
        dialog.showStoreActions()
    }

    private fun showInsufficientCoins(cosmetic: Cosmetic, price: Int, balance: Int) {
        val selected = storeFragment.getStoreViewModel().uiState.value.selectedPet
        val gap = price - balance
        val shortfall = getString(R.string.extra_shortfall, cosmetic.displayName, price, balance) +
            resources.getQuantityString(R.plurals.store_short_by, gap, gap).let { " $it. " }
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(R.string.store_insufficient_coins)
            .setMessage(shortfall + storeFragment.earningHint(gap))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.store_open_coins) { _, _ ->
                val model = storeFragment.getStoreViewModel()
                if (model.uiState.value.selectedPet == selected) {
                    val list = binding.storeList
                    val layout = list.layoutManager as LinearLayoutManager
                    val first = layout.findFirstVisibleItemPosition()
                    val row = adapter.currentList.getOrNull(first)?.stableId ?: cosmetic.id
                    val top = layout.findViewByPosition(first)?.let { layout.getDecoratedTop(it) - list.paddingTop } ?: 0
                    val position = ExtraPosition(filters.type, filters.collection, row,
                        (top / resources.displayMetrics.density).roundToInt())
                    storeFragment.openCoinsForItem(cosmetic.id, StoreSection.COSMETICS, position)
                } else model.requestReview()
            }
            .create()
        previewDialog = dialog
        openItem = CoinItemGoal(cosmetic.id, StoreSection.COSMETICS, selected)
        dialog.showStoreActions()
        val updates = viewLifecycleOwner.lifecycleScope.launch {
            storeFragment.videoState.collect {
                if (dialog.isShowing) dialog.setMessage(shortfall + storeFragment.earningHint(gap))
            }
        }
        dialog.setOnDismissListener {
            updates.cancel()
            closeReview(dialog, cosmetic.id)
        }
    }

    private fun closeReview(dialog: AlertDialog, id: String) {
        if (previewDialog !== dialog) return
        previewDialog = null
        openItem = null
        focusItem(id, R.id.btnCosmeticAction)
    }

    private fun purchaseCosmetic(cosmetic: Cosmetic, price: Int, quote: StoreUiState, equip: Boolean = true) {
        storeFragment.getStoreViewModel().purchaseCosmetic(cosmetic, quote, equip) { isPurchased ->
            if (!isPurchased || !isAdded) return@purchaseCosmetic
            storeFragment.wishes.bought(cosmetic)
            if (equip && cosmetic.pilot && isResumed && previewDialog == null &&
                storeFragment.getCurrentSection() == StoreSection.COSMETICS &&
                storeFragment.getStoreViewModel().uiState.value.selectedPet == quote.selectedPet) previewCosmetic(cosmetic)
            analytics.track(
                "cosmetic_purchased",
                mapOf("cosmetic_id" to cosmetic.id, "price" to price.toString()),
            )
        }
    }
}
