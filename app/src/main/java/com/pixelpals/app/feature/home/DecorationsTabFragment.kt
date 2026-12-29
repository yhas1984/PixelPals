package com.pixelpals.app.feature.home

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.feature.store.StoreFilters
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import com.pixelpals.app.R
import com.pixelpals.app.feature.store.ActiveStoreOperation
import com.pixelpals.app.feature.store.restoreStoreFocus
import kotlinx.coroutines.launch

class DecorationsTabFragment : Fragment() {
    // ViewPager creates this page offscreen. Wait until it is actually used to observe the home.
    private val companionModel = lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(this)[CompanionViewModel::class.java]
    }
    private val model by companionModel
    private var body: LinearLayout? = null
    private var previewDialog: AlertDialog? = null
    private var returnItem: String? = null
    private var openItem: String? = null
    private var purchaseStatus: TextView? = null
    private var filter: DecorationKind? = null
    private var list: RecyclerView? = null
    private val room = MutableStateFlow<StoreRoomArt?>(null)
    private var roomKey: Triple<PetType, PetStage, Boolean>? = null
    private var roomJob: Job? = null
    private var resetScroll = false
    private val store: StoreFragment? get() = parentFragment as? StoreFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        filter = DecorationKind.entries.find { it.name == savedInstanceState?.getString("roomFilter") }
        returnItem = savedInstanceState?.getString("reviewDecor")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("roomFilter", filter?.name)
        outState.putString("reviewDecor", openItem ?: returnItem)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = inflater.context
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(HomeUi.text(context, getString(R.string.home_purchase_processing), 16f).also {
                purchaseStatus = it
                it.visibility = View.GONE
                it.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            })
            val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            body = column
            addView(column, LinearLayout.LayoutParams(-1, 0, 1f))
            val margin = HomeUi.dp(context, 16)
            column.addView(StoreFilters(context).apply {
                setPadding(0, HomeUi.dp(context, 5), 0, HomeUi.dp(context, 5))
                insetChoices(margin)
                val labels = listOf(R.string.extra_all) + DecorationKind.entries.map { it.storeLabel }
                setChoices(labels, filter?.ordinal?.plus(1) ?: 0) { index ->
                    filter = DecorationKind.entries.getOrNull(index - 1)
                    resetScroll = true
                    render(model.world.value)
                }
            }, -1, -2)
            val catalogue = RecyclerView(context).apply {
                id = R.id.decorList
                layoutManager = object : LinearLayoutManager(context) {
                    // On return, use spare cards from the previous visit for the rows just
                    // below the fold. Do not extend the window while the list is moving.
                    override fun calculateExtraLayoutSpace(state: RecyclerView.State, extraLayoutSpace: IntArray) {
                        super.calculateExtraLayoutSpace(state, extraLayoutSpace)
                        if (childCount != 0 || state.isPreLayout) return
                        val ready = recycledViewPool.getRecycledViewCount(R.layout.item_store_decor)
                        val row = HomeUi.dp(context, 104) // 76dp image, padding and bottom margin
                        val spare = (ready * row - height).coerceIn(0, height)
                        extraLayoutSpace[1] = maxOf(extraLayoutSpace[1], spare)
                    }
                }
                setHasFixedSize(true)
                // Keep visited rows bound only while this tab is open. The adapter is
                // detached on exit and only its small, unbound pool survives a tab swap.
                setItemViewCacheSize(24)
                // Replace placeholder art in place, keeping a single actionable card and its focus.
                (itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
                setPadding(margin, 0, margin, margin)
                clipToPadding = false
            }
            list = catalogue
            column.addView(catalogue, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        parentFragmentManager.setFragmentResultListener(StoreSection.DECORATIONS.name, viewLifecycleOwner) { _, result ->
            returnItem = result.getString("item")
        }
        val resources = store?.roomResources ?: StoreRoomResources(requireContext(), viewLifecycleOwner.lifecycleScope)
        list?.setRecycledViewPool(resources.cards)
        val adapter = StoreDecorationAdapter(viewLifecycleOwner.lifecycleScope, resources, ::preview).apply {
            stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }
        list?.swapAdapter(adapter, true)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { model.world.collect { render(it) } }
                launch { store?.getStoreViewModel()?.uiState?.collect { state ->
                    updatePurchaseState(state.activeOperation is ActiveStoreOperation.PurchaseDecoration)
                    resumeReview()
                } }
                launch { TrialAppearance.pet.collect { render(model.world.value) } }
                launch { model.error.collect { if (it) {
                    Toast.makeText(requireContext(), R.string.home_error, Toast.LENGTH_LONG).show()
                    model.error.value = false
                } } }
            }
        }
    }

    private fun updatePurchaseState(busy: Boolean) {
        purchaseStatus?.visibility = if (busy) View.VISIBLE else View.GONE
    }

    private fun render(world: CompanionWorld) {
        val pet = model.pet.value
        val stage = PetStageRegistry.stageOf(pet)
        val key = Triple(pet, stage, PetLook.forPet(pet)?.equipped() == true)
        val environment = HomeEnvironment.entries.find { it.name == world.home?.environment } ?: HomeEnvironment.COZY
        if (key != roomKey) {
            roomKey = key
            room.value = StoreRoomArt(pet, stage, environment, loading = true)
            roomJob?.cancel()
            val context = requireContext().applicationContext
            roomJob = viewLifecycleOwner.lifecycleScope.launch {
                val resources = store?.roomResources
                val backdrop = async {
                    if (resources == null) Home3dArtwork.storeBackdrop(context, pet)
                    else resources.backdrop(pet)
                }
                val art = store?.portraits?.load(pet, stage, key.third)
                val background = backdrop.await()
                room.value = room.value?.copy(portrait = art, backdrop = background, loading = false)
                render(model.world.value)
            }
        }
        val scene = room.value?.copy(environment = environment) ?: return
        room.value = scene
        val catalogue = list ?: return
        val adapter = catalogue.adapter as? StoreDecorationAdapter ?: return
        adapter.submitList(StoreDecoration.rows(world, scene, filter)) {
            if (resetScroll && catalogue === list) {
                catalogue.scrollToPosition(0)
                resetScroll = false
            }
        }
    }

    private fun resumeReview() {
        val id = returnItem ?: return
        val wallet = store?.getStoreViewModel()?.uiState?.value ?: return
        if (!isResumed || wallet.isInitialLoading || wallet.isRefreshing || !wallet.hasLoadedBalance ||
            wallet.activeOperation != null || wallet.selectedPet != model.pet.value) return
        returnItem = null
        val item = DecorationCatalog.find(id) ?: return
        preview(item, id in wallet.ownedDecorations || item in DecorationCatalog.starters)
    }

    private fun preview(item: Decoration, owned: Boolean): Unit {
        val shop = store
        val wallet = shop?.getStoreViewModel()?.uiState?.value
        if (model.busy.value || wallet?.activeOperation != null || shop?.rewardInProgress() == true) return
        if (wallet != null && wallet.selectedPet != model.pet.value) return
        previewDialog?.dismiss()
        if (room.value?.pet != model.pet.value) render(model.world.value)
        openItem = item.id
        val pet = model.pet.value
        val selected = model.world.value.home?.takeIf { it.petId == pet.name.lowercase() }?.desktopObject
        val pinned = selected == item.id
        previewDialog = DecorationDialogs.showStore(
            pinned = pinned,
            onDesktop = if (selected == null) null else ({
                if (isResumed && model.pet.value == pet && shop?.rewardInProgress() != true) {
                    val context = requireContext().applicationContext
                    model.perform {
                        val applied = model.repository.changeDesktopObject(pet, selected, if (pinned) "" else item.id)
                        if (!applied) model.error.value = true
                        else {
                            val label = DecorationPresentation.title(context, item, pet)
                            val message = if (pinned) context.getString(R.string.decor_removed)
                                else context.getString(R.string.decor_pinned, label)
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }),
            balance = wallet?.takeIf { it.hasLoadedBalance }?.balance,
            earningHint = wallet?.let { shop?.earningHint(item.price - it.balance) },
            context = requireContext(), item = item, owned = owned || item.id in wallet?.ownedDecorations.orEmpty(),
            rooms = room, scope = viewLifecycleOwner.lifecycleScope,
            images = shop?.roomResources,
            onClosed = {
                if (previewDialog === it) {
                    previewDialog = null
                    openItem = null
                    if (isResumed) list?.restoreStoreFocus(R.id.decorCard) {
                        (list?.adapter as? StoreDecorationAdapter)?.currentList?.indexOfFirst { row ->
                            row.item.id == item.id
                        } ?: -1
                    }
                }
            },
            onBuy = {
                if (!isResumed || shop == null || wallet == null || shop.rewardInProgress()) return@showStore
                if (wallet.balance < item.price) {
                    shop.openCoinsForItem(item.id, com.pixelpals.app.navigation.StoreSection.DECORATIONS)
                    return@showStore
                }
                shop.getStoreViewModel().purchaseDecoration(item, wallet.selectedPet, wallet.balance,
                    DecorationPresentation.title(requireContext(), item, wallet.selectedPet))
            },
        )
    }
    override fun onResume() {
        super.onResume()
        // The first collector creates the model, which performs its own initial refresh.
        if (companionModel.isInitialized()) model.refresh()
    }
    override fun onDestroyView(): Unit {
        previewDialog?.dismiss()
        previewDialog = null
        purchaseStatus = null
        roomJob?.cancel()
        roomJob = null
        roomKey = null
        room.value = null
        list?.swapAdapter(null, true)
        list = null
        body = null
        super.onDestroyView()
    }
}
