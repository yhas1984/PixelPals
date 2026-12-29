package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.feature.home.CompanionPreview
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
import com.pixelpals.app.databinding.FragmentStoreListBinding
import com.pixelpals.app.feature.rewards.RewardKind
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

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
    private var returnItem: String? = null
    private var openItem: String? = null
    private var lookIcon: android.graphics.Bitmap? = null
    private var filters = ExtraFilters()
    private var resetScroll = false
    private var portrait: android.graphics.Bitmap? = null
    private var portraitKey: Triple<com.pixelpals.app.core.domain.PetType, com.pixelpals.app.core.stage.PetStage, Boolean>? = null
    private var portraitJob: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val look = PetLook.entries.find { it.product == savedInstanceState?.getString("fittingLook") }
        val age = PetStage.entries.find { it.name == savedInstanceState?.getString("fittingAge") }
        if (look != null && age != null) reopen = look to age
        returnItem = savedInstanceState?.getString("reviewExtra")
        filters = ExtraFilters(
            ExtraType.entries.firstOrNull { it.name == savedInstanceState?.getString("type") } ?: ExtraType.ALL,
            ExtraCollection.entries.firstOrNull { it.name == savedInstanceState?.getString("collection") } ?: ExtraCollection.ALL,
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("reviewExtra", openItem ?: returnItem)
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
            val look = PetLook.entries.find { it.product == result.getString("look") }
            val age = PetStage.entries.find { it.name == result.getString("age") }
            reopen = if (look != null && age != null) look to age else null
            returnItem = result.getString("item")
        }
        adapter = CosmeticCatalogAdapter(::handleCosmeticAction, ::previewCosmetic, ::openLook)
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
        lookIcon = null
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
                combine(storeFragment.getStoreViewModel().uiState, TrialAppearance.pet) { state, _ -> state }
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

    private fun showEquipment(state: StoreUiState, wearingLook: Boolean) {
        val show = filters.collection == ExtraCollection.OWNED && filters.type == ExtraType.ALL &&
            !state.isInitialLoading && state.cosmetics.isNotEmpty()
        binding.equippedExtras.isVisible = show
        if (!show) return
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
        val animated = state.equipment.animated
        if (animated?.retired == true) bind(binding.equippedAura, animated, ExtraType.FLOAT, R.string.extra_slot_float)
        else bind(binding.equippedAura, animated, ExtraType.AURA, R.string.extra_slot_aura)
    }

    private fun render(state: StoreUiState) {
        val look = PetLook.forPet(state.selectedPet)
        if (fitting != null && fitting?.look != look) previewDialog?.dismiss()
        if (!state.isInitialLoading && filters.type !in filters.types(state)) {
            filters = filters.copy(type = ExtraType.ALL)
        }
        fitting?.render(state)
        resumeReview(state)
        val category = getString(filters.type.label)
        binding.extraCategory.contentDescription = getString(R.string.extra_filter_type, category)
        binding.activeCategory.isVisible = filters.type != ExtraType.ALL
        binding.activeCategory.text = "$category   ×"
        binding.activeCategory.contentDescription = "$category · " + getString(R.string.extra_clear)
        val stage = PetStageRegistry.stageOf(state.selectedPet)
        val key = Triple(state.selectedPet, stage, look?.equipped() == true)
        showEquipment(state, key.third)
        if (!state.isInitialLoading && portraitKey != key) {
            portraitKey = key
            portrait = null
            lookIcon = null
            portraitJob?.cancel()
            portraitJob = viewLifecycleOwner.lifecycleScope.launch {
                val pose = async { storeFragment.portraits.load(key.first, stage, false) }
                if (look != null) {
                    lookIcon = storeFragment.portraits.load(key.first, stage, true)
                    if (!pose.isCompleted && portraitKey == key && bindingReference != null) {
                        render(storeFragment.getStoreViewModel().uiState.value)
                    }
                }
                val bitmap = pose.await()
                if (portraitKey == key && bindingReference != null) {
                    portrait = bitmap
                    render(storeFragment.getStoreViewModel().uiState.value)
                }
            }
        }
        val rows = filters.rows(state, stage, portrait, lookIcon, wearingLook = key.third)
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
            if (resetScroll && bindingReference?.storeList === list) {
                list.scrollToPosition(0)
                resetScroll = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeReview(storeFragment.getStoreViewModel().uiState.value)
    }

    private fun resumeReview(state: StoreUiState) {
        if (!isResumed || state.isInitialLoading || state.isRefreshing || state.activeOperation != null ||
            storeFragment.getCurrentSection() != StoreSection.COSMETICS) return
        reopen?.let { (look, stage) ->
            reopen = null
            if (look.pet == state.selectedPet && fitting == null) openLook(look, stage)
        }
        val id = returnItem ?: return
        returnItem = null
        val item = state.cosmetics.find { it.id == id && !it.retired } ?: return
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
        val room = LookFittingRoom(requireContext(), viewLifecycleOwner.lifecycleScope, stage, look, {
            if (!storeFragment.rewardInProgress()) model.changeLook(look, it)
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
                if (panel == null && !state.isInitialLoading && !state.lookOwned &&
                    look.price - state.balance in 1..RewardKind.INVITE.amount) {
                    panel = RewardPanel(storeFragment, compact = true).also {
                        room.attachRewards(it)
                        room.render(state)
                    }
                }
                panel?.render(state, offers)
            }
        }
        storeFragment.fittingVisibility(true)
        fitting = room
        previewDialog = dialog
        dialog.setOnDismissListener {
            rewardJob.cancel()
            if (fitting === room) storeFragment.fittingVisibility(false)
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

    private fun previewCosmetic(cosmetic: Cosmetic) {
        previewDialog?.dismiss()
        val state = storeFragment.getStoreViewModel().uiState.value
        val selected = state.equipment.selectedFor(cosmetic)
        val current = selected?.takeUnless { it.id == cosmetic.id }
        val wearingLook = PetLook.selected(state.selectedPet)
        val proposed = state.equipment.equip(cosmetic)
        val plain = cosmetic.id !in proposed.visible(wearingLook)
        val compareTo = state.equipment.remove(cosmetic.id).visible(wearingLook && !plain)
        val tryingOn = proposed.visible(wearingLook && !plain)
        val scene = CompanionPreview.create(this, state.selectedPet, tryingOn, plainPreview = plain)
        val compare = when {
            current == null -> R.string.extra_compare_plain
            plain -> R.string.extra_compare_saved
            else -> R.string.extra_compare
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(cosmetic.displayName)
            .apply { if (plain) setMessage(R.string.extra_without_look) }
            .setView(scene)
            .setNeutralButton(compare, null)
            .setPositiveButton(R.string.home_done, null)
            .create()
        previewDialog = dialog
        dialog.setOnDismissListener {
            scene.releasePet()
            if (previewDialog === dialog) previewDialog = null
        }
        dialog.show()
        var trying = true
        val toggle = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        toggle.setOnClickListener {
            trying = !trying
            scene.equipment = if (trying) tryingOn else compareTo
            dialog.setTitle(if (trying) cosmetic.displayName else current?.displayName ?: getString(compare))
            toggle.setText(if (trying) compare else R.string.extra_compare_try)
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
        val scene = CompanionPreview.create(this, state.selectedPet, proposed)
        val message = buildList {
            if (buying) add(getString(R.string.store_confirm_cosmetic_purchase,
                cosmetic.displayName, price, state.balance - price))
            if (cosmetic.id !in proposed) add(getString(R.string.look_pauses_notice))
            val previous = state.equipment.selectedFor(cosmetic)
            if (previous != null && previous.id != cosmetic.id) {
                add(getString(R.string.extra_replaces, previous.displayName))
            }
        }
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(if (buying) getString(R.string.store_confirm_purchase_title) else cosmetic.displayName)
            .setView(scene)
            .setMessage(message.takeIf { it.isNotEmpty() }?.joinToString("\n\n"))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(if (buying) R.string.checkout_extra else R.string.store_equip_button) { _, _ ->
                if (!isResumed || storeFragment.rewardInProgress()) return@setPositiveButton
                if (buying) purchaseCosmetic(cosmetic, price, state)
                else storeFragment.getStoreViewModel().equipCosmetic(cosmetic)
            }.create()
        openItem = cosmetic.id.takeIf { buying }
        previewDialog = dialog
        dialog.setOnDismissListener {
            scene.releasePet()
            closeReview(dialog, cosmetic.id)
        }
        dialog.show()
    }

    private fun showInsufficientCoins(cosmetic: Cosmetic, price: Int, balance: Int) {
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(R.string.store_insufficient_coins)
            .setMessage(getString(R.string.extra_shortfall, cosmetic.displayName, price, balance) +
                " " + storeFragment.earningHint(price - balance))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.store_open_coins) { _, _ ->
                storeFragment.openCoinsForItem(cosmetic.id, com.pixelpals.app.navigation.StoreSection.COSMETICS)
            }
            .create()
        previewDialog = dialog
        openItem = cosmetic.id
        dialog.setOnDismissListener { closeReview(dialog, cosmetic.id) }
        dialog.show()
    }

    private fun closeReview(dialog: AlertDialog, id: String) {
        if (previewDialog !== dialog) return
        previewDialog = null
        openItem = null
        focusItem(id, R.id.btnCosmeticAction)
    }

    private fun purchaseCosmetic(cosmetic: Cosmetic, price: Int, quote: StoreUiState) {
        storeFragment.getStoreViewModel().purchaseCosmetic(cosmetic, quote) { isPurchased ->
            if (!isPurchased || !isAdded) return@purchaseCosmetic
            analytics.track(
                "cosmetic_purchased",
                mapOf("cosmetic_id" to cosmetic.id, "price" to price.toString()),
            )
        }
    }
}
