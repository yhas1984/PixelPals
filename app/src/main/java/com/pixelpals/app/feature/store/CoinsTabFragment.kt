package com.pixelpals.app.feature.store

import android.database.SQLException
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pixelpals.app.PetService
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.databinding.FragmentStoreCoinsBinding
import com.pixelpals.app.feature.rewards.OfferState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime

class CoinsTabFragment : Fragment() {
    private var bindingReference: FragmentStoreCoinsBinding? = null
    private val binding: FragmentStoreCoinsBinding get() = requireNotNull(bindingReference)
    private lateinit var store: StoreFragment
    private val model: StoreViewModel get() = store.getStoreViewModel()
    private val adapter = CoinPackAdapter(::purchasePack)
    private val retry = MutableStateFlow(0)
    private var buying = false
    private var switchPrompt: AlertDialog? = null
    private var returning: kotlinx.coroutines.Job? = null
    private var rewards: RewardPanel? = null
    private var passesExpanded = false
    private val returnBack = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (binding.coinGoalReturn.isEnabled) binding.coinGoalReturn.performClick()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        bindingReference = (parentFragment as? StoreFragment)?.tabPreparation?.takeCoins()
            ?: FragmentStoreCoinsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        store = requireParentFragment() as StoreFragment
        binding.coinList.layoutManager = LinearLayoutManager(requireContext())
        binding.coinList.adapter = adapter
        binding.coinCatalogRetry.setOnClickListener { model.loadCoinCatalog(isForced = true) }
        binding.earnCoins.setOnClickListener { showEarning() }
        binding.buyCoins.setOnClickListener { selectMode(true) }
        if (resources.configuration.fontScale > 1.15f || resources.configuration.screenWidthDp < 360) {
            binding.coinGoal.orientation = LinearLayout.VERTICAL
            binding.coinGoalLabel.layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        passesExpanded = savedInstanceState?.getBoolean("passes") ?: passesExpanded
        binding.dailyCare.expanded = savedInstanceState?.getBoolean("tasks") == true
        selectMode(savedInstanceState?.getBoolean("buying") ?: buying)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val panel = rewards ?: (store.tabPreparation?.takeRewards() ?: RewardPanel(store)).also {
                    rewards = it
                    binding.rewardContainer.addView(it)
                    it.expanded = passesExpanded
                }
                launch { collectProgress() }
                combine(model.uiState, store.rewardAds.offers) { state, offers -> state to offers }
                    .collect { (state, offers) ->
                        renderGoal(state, offers)
                        panel.render(state, offers)
                        renderCatalog(state, store.rewardInProgress())
                    }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("buying", buying)
        outState.putBoolean("passes", rewards?.expanded ?: passesExpanded)
        outState.putBoolean("tasks", bindingReference?.dailyCare?.expanded == true)
    }

    override fun onDestroyView() {
        binding.coinList.adapter = null
        passesExpanded = rewards?.expanded ?: passesExpanded
        rewards = null
        bindingReference = null
        super.onDestroyView()
    }

    internal fun showEarning() = selectMode(false)

    override fun onResume() {
        super.onResume()
        store.consumeEarnRequest(this)
        // A restored child can be created before the host installs its root navigation.
        requireActivity().onBackPressedDispatcher.addCallback(returnBack)
        renderGoal(model.uiState.value, store.rewardAds.offers.value)
    }

    override fun onPause() {
        switchPrompt?.dismiss()
        returning?.cancel()
        returnBack.remove()
        returnBack.isEnabled = false
        super.onPause()
    }

    private fun selectMode(purchase: Boolean) {
        buying = purchase
        val views = bindingReference ?: return
        views.earnContent.isVisible = !purchase
        views.buyContent.isVisible = purchase
        for (button in listOf(views.earnCoins, views.buyCoins)) {
            button.isSelected = (button === views.buyCoins) == purchase
            button.setTextColor(requireContext().getColor(if (button.isSelected) R.color.on_brand else R.color.text_primary))
        }
        views.coinScroll.scrollTo(0, 0)
        if (purchase) {
            if (isResumed) store.rewardAds.cancelPending()
            model.loadCoinCatalog()
        }
    }

    private fun renderGoal(state: StoreUiState, offers: OfferState) {
        val look = store.goal?.first?.takeIf { it.pet == state.selectedPet && it !in state.ownedLooks }
        val direct = store.itemGoal?.takeIf { it.pet == state.selectedPet }
        val previous = if (look == null && direct == null) store.wishes.previous(state) else null
        val item = direct ?: previous ?: store.wishes.goal(state)
        val product = when {
            look != null -> getString(look.title) to look.price
            previous != null -> state.cosmetics.find { it.id == previous.id }?.let { extra ->
                val label = getString(R.string.checkout_previous_item, extra.displayName,
                    getString(previous.pet.displayNameResId))
                extra.coinPrice?.let { label to it }
            }
            else -> item?.resolve(requireContext(), state)
        }
        binding.coinGoal.isVisible = product != null && state.hasLoadedBalance
        returnBack.isEnabled = binding.coinGoal.isVisible && isResumed && (look != null || direct != null)
        if (product == null || !state.hasLoadedBalance) return
        val (name, price) = product
        val gap = price - state.balance
        binding.coinGoalLabel.text = if (gap <= 0) getString(R.string.coin_goal_ready, name)
            else getString(R.string.coin_goal_label, name, resources.getQuantityString(R.plurals.store_short_by, gap, gap))
        binding.coinGoalReturn.apply {
            isEnabled = !offers.presenting && !state.savingReward && state.activeOperation == null && !state.isRefreshing
            setText(when {
                previous != null -> R.string.checkout_resume
                look != null -> R.string.reward_return
                else -> R.string.checkout_return
            })
            setOnClickListener {
                when {
                    previous != null -> confirmReturn(previous, state.selectedPet)
                    look != null -> store.returnToFitting()
                    item != null -> store.returnToItem(item)
                }
            }
        }
    }

    private fun canReturn(target: CoinItemGoal, from: PetType): Boolean {
        if (!isResumed || bindingReference == null || store.rewardInProgress() ||
            store.goal != null || store.itemGoal != null) return false
        val state = model.uiState.value
        return state.selectedPet == from && !state.isInitialLoading && !state.isRefreshing &&
            state.activeOperation == null && !state.savingReward &&
            SelectedPetStore(requireContext()).load() == from && store.wishes.previous(state) == target
    }

    private fun confirmReturn(target: CoinItemGoal, from: PetType) {
        if (switchPrompt != null || returning?.isActive == true || !canReturn(target, from)) return
        val pet = getString(target.pet.displayNameResId)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(getString(R.string.checkout_switch_title, pet))
            .setMessage(getString(R.string.checkout_switch_message, pet))
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.checkout_forget_return) { _, _ ->
                store.wishes.returned(target.pet, target.id)
                renderGoal(model.uiState.value, store.rewardAds.offers.value)
            }
            .setPositiveButton(R.string.checkout_switch_confirm) { _, _ ->
                returning = viewLifecycleOwner.lifecycleScope.launch {
                    if (!canReturn(target, from)) return@launch
                    val unlocked = try {
                        AppServices.repository(requireContext()).isPetUnlocked(target.pet)
                    } catch (_: SQLException) {
                        false
                    }
                    if (!unlocked || !canReturn(target, from)) {
                        if (isResumed) model.refresh()
                        return@launch
                    }
                    PetService.selectCompanion(requireContext(), target.pet)
                    if (model.refreshAfterSelection(target.pet) && isResumed && !store.rewardInProgress()) {
                        store.returnToItem(target)
                    }
                }
            }.create()
        switchPrompt = dialog
        dialog.setOnDismissListener { if (switchPrompt === dialog) switchPrompt = null }
        dialog.showStoreActions()
    }

    private suspend fun collectProgress() {
        val app = requireContext().applicationContext
        val repo = AppServices.repository(app)
        val changes = AppDatabase.getDatabase(app).invalidationTracker.createFlow("daily_task_state")
        val selected = model.uiState.filter { !it.isInitialLoading }.map { it.selectedPet }.distinctUntilChanged()
        combine(selected, changes, localDays(), retry) { pet, _, _, _ -> pet }
            .collectLatest { pet ->
                val progress = try { DailyProgress(repo.getDailyTasks(pet)) } catch (_: SQLException) { null }
                binding.dailyCare.render(pet, progress) { retry.value++ }
            }
    }

    private fun localDays(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            val now = ZonedDateTime.now()
            val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, next).toMillis().coerceAtLeast(1L))
        }
    }

    private fun renderCatalog(state: StoreUiState, presenting: Boolean) {
        val catalog = state.coinCatalogState
        val active = state.activeOperation as? ActiveStoreOperation.PurchaseCoins
        val prices = (catalog as? CoinCatalogState.Available)?.prices.orEmpty()
        adapter.submitList(CoinProduct.CATALOG.map { product ->
            val price = prices[product.productId]?.takeIf { it.isNotBlank() }
            val pending = product.productId in state.pendingPackIds
            val canReview = pending && state.activeOperation == null && !state.isRefreshing
            CoinPackRow(product, price, !presenting && (canReview || state.priceFor(product.productId) != null),
                active?.id == product.productId, pending, state.confirmedPackId == product.productId)
        })
        val retry = catalog.needsRetry()
        binding.coinCatalogState.isVisible = retry || catalog == CoinCatalogState.Loading
        binding.coinCatalogProgress.isVisible = catalog == CoinCatalogState.Loading
        binding.coinCatalogRetry.isVisible = retry
        binding.coinCatalogMessage.setText(when {
            catalog == CoinCatalogState.Loading -> R.string.store_loading
            retry && prices.isNotEmpty() -> R.string.coin_partial_prices
            else -> R.string.store_catalog_unavailable
        })
    }

    private fun purchasePack(pack: CoinProduct) {
        val state = model.uiState.value
        if (!buying || !isResumed || state.activeOperation != null || store.rewardInProgress()) return
        if (pack.productId in state.pendingPackIds) {
            model.restorePurchases()
            return
        }
        val price = state.priceFor(pack.productId) ?: return
        if (childFragmentManager.isStateSaved || childFragmentManager.findFragmentByTag(PackConfirmation.TAG) != null) return
        AppServices.analytics(requireContext()).track("coin_pack_buy_tap", mapOf("product_id" to pack.productId))
        PackConfirmation.create(pack, price, state.balance, binding.coinGoal.isVisible)
            .showNow(childFragmentManager, PackConfirmation.TAG)
    }

    internal fun confirmPack(pack: CoinProduct, price: String, balance: Int) {
        val state = model.uiState.value
        if (!buying || !isResumed || store.rewardInProgress() || state.activeOperation != null) return
        if (price != state.priceFor(pack.productId) || state.balance != balance) {
            model.requestReview()
            return
        }
        model.checkout(requireActivity(), pack.productId, price)
    }
}
