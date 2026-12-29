package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.Button
import android.widget.PopupMenu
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
        filters = ExtraFilters(
            ExtraType.entries.firstOrNull { it.name == savedInstanceState?.getString("type") } ?: ExtraType.ALL,
            ExtraCollection.entries.firstOrNull { it.name == savedInstanceState?.getString("collection") } ?: ExtraCollection.ALL,
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        fitting?.let {
            outState.putString("fittingLook", it.look.product)
            outState.putString("fittingAge", it.previewStage.name)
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
        adapter = CosmeticCatalogAdapter(::handleCosmeticAction, ::previewCosmetic, ::openLook)
        binding.storeList.layoutManager = LinearLayoutManager(requireContext())
        binding.storeList.adapter = adapter
        adapter.stateRestorationPolicy = androidx.recyclerview.widget.RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.extraCategory.setOnClickListener {
            val hasLook = PetLook.forPet(storeFragment.getStoreViewModel().uiState.value.selectedPet) != null
            val types = ExtraType.entries.filter { hasLook || it != ExtraType.LOOK }
            choose(binding.extraCategory, types.map { it.label }, types.indexOf(filters.type).coerceAtLeast(0)) {
                updateFilters(filters.copy(type = types[it]))
            }
        }
        binding.extraCollection.setOnClickListener {
            choose(binding.extraCollection, ExtraCollection.entries.map { it.label }, filters.collection.ordinal) {
                updateFilters(filters.copy(collection = ExtraCollection.entries[it]))
            }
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
        bindingReference = null
        super.onDestroyView()
    }

    private fun collectUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                storeFragment.getStoreViewModel().uiState.collect(::render)
            }
        }
    }

    private fun choose(button: Button, labels: List<Int>, selected: Int, onChoice: (Int) -> Unit) {
        val popup = PopupMenu(requireContext(), button)
        labels.forEachIndexed { index, label -> popup.menu.add(0, index, index, label) }
        popup.menu.setGroupCheckable(0, true, true)
        popup.menu.getItem(selected).isChecked = true
        popup.setOnMenuItemClickListener { onChoice(it.itemId); true }
        popup.show()
    }

    private fun updateFilters(next: ExtraFilters) {
        filters = next
        resetScroll = true
        render(storeFragment.getStoreViewModel().uiState.value)
    }

    private fun render(state: StoreUiState) {
        val look = PetLook.forPet(state.selectedPet)
        if (fitting != null && fitting?.look != look) previewDialog?.dismiss()
        if (look == null) {
            if (filters.type == ExtraType.LOOK) filters = filters.copy(type = ExtraType.ALL)
        }
        fitting?.render(state)
        if (!state.isInitialLoading && storeFragment.getCurrentSection() == com.pixelpals.app.navigation.StoreSection.COSMETICS) {
            val saved = reopen
            reopen = null
            if (saved != null && saved.first == look && fitting == null) openLook(saved.first, saved.second)
        }
        binding.extraCategory.text = getString(filters.type.label) + " ▾"
        binding.extraCollection.text = getString(filters.collection.label) + " ▾"
        val stage = PetStageRegistry.stageOf(state.selectedPet)
        val key = Triple(state.selectedPet, stage, look?.equipped() == true)
        if (!state.isInitialLoading && portraitKey != key) {
            portraitKey = key
            portrait = null
            lookIcon = null
            portraitJob?.cancel()
            val context = requireContext().applicationContext
            portraitJob = viewLifecycleOwner.lifecycleScope.launch {
                if (look != null) {
                    lookIcon = withContext(Dispatchers.IO) { look.portrait(context.assets, stage) }
                    if (portraitKey == key && bindingReference != null) render(storeFragment.getStoreViewModel().uiState.value)
                }
                val pose = if (key.third && lookIcon != null) lookIcon else try {
                    renderExtraPose(context, state.selectedPet, stage)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return@launch // The standard companion portrait remains available.
                }
                if (portraitKey == key && bindingReference != null) {
                    portrait = pose
                    render(storeFragment.getStoreViewModel().uiState.value)
                }
            }
        }
        val rows = filters.rows(state, stage, portrait, lookIcon)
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

    internal fun openLook(look: PetLook, stage: PetStage) {
        val model = storeFragment.getStoreViewModel()
        if (model.uiState.value.selectedPet != look.pet) return
        previewDialog?.dismiss()
        val room = LookFittingRoom(requireContext(), viewLifecycleOwner.lifecycleScope, stage, look, { model.changeLook(look, it) }) {
            storeFragment.goal = look to (fitting?.previewStage ?: stage)
            previewDialog?.dismiss()
            storeFragment.openCoinsTab()
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setView(room)
            .setNegativeButton(R.string.explorer_close, null)
            .create()
        val panel = RewardPanel(storeFragment, compact = true)
        room.attachRewards(panel)
        val rewardJob = viewLifecycleOwner.lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(model.uiState, storeFragment.rewardAds.offers) { state, offers ->
                state to offers
            }.collect { (state, offers) ->
                panel.render(state, offers)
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
        }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(requireContext().getColor(R.color.brand_primary))
        room.render(model.uiState.value)
        room.load()
    }

    private fun previewCosmetic(cosmetic: Cosmetic) {
        previewDialog?.dismiss()
        val state = storeFragment.getStoreViewModel().uiState.value
        val scene = CompanionPreview.create(this, state.selectedPet, cosmetic.effect)
        val current = state.cosmetics.firstOrNull { it.id == state.equippedCosmeticId && it.id != cosmetic.id }
        val compare = if (current == null) R.string.extra_compare_plain else R.string.extra_compare
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(cosmetic.displayName)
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
            scene.cosmeticEffect = if (trying) cosmetic.effect else current?.effect
            dialog.setTitle(if (trying) cosmetic.displayName else current?.displayName ?: getString(compare))
            toggle.setText(if (trying) compare else R.string.extra_compare_try)
        }
    }

    private fun handleCosmeticAction(cosmetic: Cosmetic) {
        val viewModel: StoreViewModel = storeFragment.getStoreViewModel()
        val state: StoreUiState = viewModel.uiState.value
        val action: CosmeticAction = StoreCatalogPolicy.cosmeticAction(
            isOwned = cosmetic.productId in state.ownedCosmeticIds,
            isEquipped = cosmetic.id == state.equippedCosmeticId,
        )
        when (action) {
            CosmeticAction.EQUIPPED -> viewModel.unequipCosmetic()
            CosmeticAction.EQUIP -> AlertDialog.Builder(requireContext())
                .setTitle(cosmetic.displayName)
                .setView(com.pixelpals.app.feature.home.CompanionPreview.create(this, state.selectedPet, cosmetic.effect))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.home_done) { _, _ -> viewModel.equipCosmetic(cosmetic) }.show()
            CosmeticAction.BUY -> requestCosmeticPurchase(cosmetic, state.balance)
        }
    }

    private fun requestCosmeticPurchase(cosmetic: Cosmetic, balance: Int) {
        val price: Int = cosmetic.coinPrice ?: return
        if (balance < price) {
            showInsufficientCoins(cosmetic, price, balance)
            return
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.store_confirm_purchase_title)
            .setView(com.pixelpals.app.feature.home.CompanionPreview.create(this, storeFragment.getStoreViewModel().uiState.value.selectedPet, cosmetic.effect))
            .setMessage(
                getString(
                    R.string.store_confirm_cosmetic_purchase,
                    cosmetic.displayName,
                    price,
                    balance - price,
                ),
            )
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.store_buy_button) { _, _ ->
                purchaseCosmetic(cosmetic, price)
            }
            .show()
    }

    private fun showInsufficientCoins(cosmetic: Cosmetic, price: Int, balance: Int) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.store_insufficient_coins)
            .setMessage(getString(R.string.extra_shortfall, cosmetic.displayName, price, balance) +
                " " + getString(R.string.store_insufficient_coins_detail))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.store_open_coins) { _, _ -> storeFragment.openCoinsTab() }
            .show()
    }

    private fun purchaseCosmetic(cosmetic: Cosmetic, price: Int) {
        storeFragment.getStoreViewModel().purchaseCosmetic(cosmetic) { isPurchased ->
            if (!isPurchased || !isAdded) return@purchaseCosmetic
            analytics.track(
                "cosmetic_purchased",
                mapOf("cosmetic_id" to cosmetic.id, "price" to price.toString()),
            )
            Toast.makeText(
                requireContext(),
                getString(R.string.cosmetic_unlocked_toast, cosmetic.displayName),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
