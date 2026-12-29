package com.pixelpals.app

import com.pixelpals.app.feature.rewards.RewardKind
import com.pixelpals.app.feature.rewards.CoinVideo
import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.catalog.PetCatalogItem
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.databinding.ActivityPetSelectionBinding
import com.pixelpals.app.feature.home.CompanionPreview
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.RootNavigator
import com.pixelpals.app.navigation.StoreSection
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import kotlinx.coroutines.launch

class PetsFragment : Fragment() {
    private var bindingReference: ActivityPetSelectionBinding? = null
    private val binding: ActivityPetSelectionBinding
        get() = requireNotNull(bindingReference)
    private val viewModel: PetsViewModel by lazy {
        ViewModelProvider(this)[PetsViewModel::class.java]
    }
    private val analytics: AnalyticsTracker by lazy { AppServices.analytics(requireContext()) }
    private lateinit var adapter: PetCatalogAdapter
    private var isLaunchingPet: Boolean = false
    private var lastTrackedCatalogKey: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val inflatedBinding: ActivityPetSelectionBinding = ActivityPetSelectionBinding.inflate(
            inflater,
            container,
            false,
        )
        bindingReference = inflatedBinding
        return inflatedBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = PetCatalogAdapter(PetCatalogMode.SELECTION, ::handlePetAction)
        binding.catalogList.layoutManager = LinearLayoutManager(requireContext())
        binding.catalogList.adapter = adapter
        collectUiState()
    }

    override fun onResume() {
        super.onResume()
        isLaunchingPet = false
        viewModel.refreshIfNeeded(isForced = true)
    }

    override fun onDestroyView() {
        binding.catalogList.adapter = null
        bindingReference = null
        super.onDestroyView()
    }

    private fun collectUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: PetsUiState) {
        binding.progressSelection.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        val errorMessage: String? = state.errorMessage
        if (errorMessage != null) {
            renderError(errorMessage)
            adapter.submitList(emptyList())
            return
        }
        val snapshot = state.snapshot ?: return
        val selectedCount: Int = state.items.count { it.state == CatalogItemState.SELECTED }
        val ownedCount: Int = state.items.count { it.state == CatalogItemState.OWNED }
        val lockedCount: Int = state.items.count { it.state == CatalogItemState.LOCKED }
        binding.txtCurrentMood.text = getString(
            R.string.selection_current_pet_format,
            getString(state.selectedPet.displayNameResId),
            getMoodLabel(snapshot.mood),
            snapshot.bond,
        )
        binding.txtCurrentMood.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        binding.txtCatalogSummary.text = getString(
            R.string.selection_catalog_summary_format,
            selectedCount,
            ownedCount,
            lockedCount,
        )
        binding.txtCatalogSummary.setTextColor(
            ContextCompat.getColor(requireContext(), R.color.status_info_fg),
        )
        binding.txtSelectionHint.text = getString(
            R.string.selection_hint_format,
            getCareActionLabel(snapshot.dominantSuggestion),
            snapshot.careStreakDays,
        )
        binding.txtSelectionHint.setTextColor(
            ContextCompat.getColor(requireContext(), R.color.text_secondary),
        )
        adapter.submitList(state.items.map(::PetCatalogRow))
        trackCatalogOnce(state)
    }

    private fun renderError(message: String) {
        val localizedMessage: String = getString(R.string.selection_error)
        binding.txtCurrentMood.text = localizedMessage
        binding.txtCatalogSummary.text = localizedMessage
        binding.txtSelectionHint.text = message
        val errorColor: Int = ContextCompat.getColor(requireContext(), R.color.red_error)
        binding.txtCurrentMood.setTextColor(errorColor)
        binding.txtCatalogSummary.setTextColor(errorColor)
        binding.txtSelectionHint.setTextColor(errorColor)
    }

    private fun trackCatalogOnce(state: PetsUiState) {
        val key: String = "${state.selectedPet.name}:${state.items.size}"
        if (lastTrackedCatalogKey == key) return
        lastTrackedCatalogKey = key
        analytics.track(
            "selection_opened",
            mapOf(
                "selected_pet" to state.selectedPet.name.lowercase(),
                "catalog_size" to state.items.size.toString(),
            ),
        )
    }

    private fun handlePetAction(item: PetCatalogItem) {
        when (item.state) {
            CatalogItemState.LOCKED -> showLockedPetDialog(item)
            CatalogItemState.OWNED,
            CatalogItemState.SELECTED -> item.petType?.let(::launchPet)
        }
    }

    private fun videoTip(): String = if (CoinVideo.configured)
        "\n\n" + getString(R.string.video_explain, RewardKind.COINS.amount) else ""

    private fun showLockedPetDialog(item: PetCatalogItem) {
        val price: Int = item.coinPrice ?: 0
        val petType: PetType = item.petType ?: return
        val balance: Int = viewModel.uiState.value.snapshot?.softCurrency ?: 0
        val missing: Int = (price - balance).coerceAtLeast(0)
        val message: String = if (missing > 0) {
            getString(R.string.selection_locked_missing_format, item.displayName, price, balance, missing) + videoTip()
        } else {
            getString(R.string.selection_locked_ready_format, item.displayName, price, balance)
        }
        val builder = androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(item.displayName)
            .setView(CompanionPreview.create(this, petType))
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
        if (missing > 0) {
            builder.setPositiveButton(R.string.store_open_coins) { _, _ ->
                (requireActivity() as RootNavigator).navigate(
                    PixelPalsDestination.STORE,
                    StoreSection.COINS,
                )
            }
        } else {
            builder.setPositiveButton(R.string.store_buy_button) { _, _ -> purchaseLockedPet(item) }
        }
        builder.show()
    }

    private fun purchaseLockedPet(item: PetCatalogItem) {
        viewModel.unlockPremiumPet(item) { result ->
            if (!isAdded) return@unlockPremiumPet
            when (result) {
                CoinSpendResult.Purchased, CoinSpendResult.AlreadyOwned -> Unit
                CoinSpendResult.InsufficientFunds -> showInsufficientCoins()
                CoinSpendResult.QuoteChanged, is CoinSpendResult.Failure ->
                    Toast.makeText(requireContext(), R.string.store_purchase_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showInsufficientCoins() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.store_insufficient_coins)
            .setMessage(getString(R.string.store_insufficient_coins_detail) + videoTip())
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.store_open_coins) { _, _ ->
                (requireActivity() as RootNavigator).navigate(
                    PixelPalsDestination.STORE,
                    StoreSection.COINS,
                )
            }
            .show()
    }

    private fun launchPet(petType: PetType) {
        if (isLaunchingPet) return
        isLaunchingPet = true
        analytics.track(
            "pet_selected",
            mapOf(
                "pet_id" to petType.name.lowercase(),
                "display_name" to getString(petType.displayNameResId),
            ),
        )
        val context: Context = requireContext()
        val selectedPetStore = SelectedPetStore(context)
        // Elegir compañero no debe apagar el overlay si estaba activo: se cambia a la
        // nueva mascota cuando hay permiso de overlay o el servicio sigue corriendo.
        // Si no estaba activo, se guarda la selección sin arrancar nada.
        val shouldKeepOverlay: Boolean = selectedPetStore.isPetEnabled() &&
            (Settings.canDrawOverlays(context) || PetService.isRunning)
        if (shouldKeepOverlay) {
            PetService.requestPetChange(context, petType)
        } else {
            PetService.stopPet(context)
        }
        selectedPetStore.save(petType)
        viewModel.refreshIfNeeded(isForced = true)
        isLaunchingPet = false
        (requireActivity() as RootNavigator).navigate(PixelPalsDestination.HOME)
    }

    private fun getMoodLabel(mood: PetMood): String = getString(
        when (mood) {
            PetMood.HAPPY -> R.string.mood_happy
            PetMood.SLEEPY -> R.string.mood_sleepy
            PetMood.HUNGRY -> R.string.mood_hungry
            PetMood.DIRTY -> R.string.mood_dirty
            PetMood.BORED -> R.string.mood_bored
            PetMood.EXCITED -> R.string.mood_excited
        },
    )

    private fun getCareActionLabel(action: CareAction): String = getString(
        when (action) {
            CareAction.FEED -> R.string.action_feed
            CareAction.CLEAN -> R.string.action_clean
            CareAction.PLAY -> R.string.action_play
            CareAction.REST -> R.string.action_rest
            CareAction.CHECK_IN -> R.string.action_check_in
            CareAction.MEDICINE -> R.string.action_medicine
        },
    )
}
