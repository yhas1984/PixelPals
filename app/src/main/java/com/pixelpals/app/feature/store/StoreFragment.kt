package com.pixelpals.app.feature.store

import com.pixelpals.app.feature.rewards.CoinVideo
import com.pixelpals.app.feature.rewards.RewardKind
import com.pixelpals.app.feature.rewards.VideoStep
import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayoutMediator
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.ConsentStateListener
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.databinding.ActivityStoreBinding
import com.pixelpals.app.feature.home.StoreRoomResources
import com.pixelpals.app.feature.home.LivingHomeFragment
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.feature.rewards.RewardAds
import com.pixelpals.app.feature.rewards.RewardCenter
import com.pixelpals.app.navigation.StoreSection
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StoreFragment : Fragment() {
    private var bindingReference: ActivityStoreBinding? = null
    private val binding: ActivityStoreBinding
        get() = requireNotNull(bindingReference)
    private val analytics: AnalyticsTracker by lazy { AppServices.analytics(requireContext()) }
    private val consentManager: GoogleMobileAdsConsentManager by lazy {
        GoogleMobileAdsConsentManager.getInstance(requireContext().applicationContext)
    }
    private var options: PopupMenu? = null
    private var largeOptions: AlertDialog? = null
    private lateinit var storeViewModel: StoreViewModel
    internal lateinit var rewardAds: RewardAds
        private set
    internal var goal: Pair<PetLook, PetStage>? = null
    internal val wishes by lazy { ExtraWishes(requireContext().applicationContext) }
    internal val roomTrial = com.pixelpals.app.feature.home.ThemeTrial()
    internal var itemGoal: CoinItemGoal? = null
        private set
    private var portraitCache: StorePortraits? = null
    internal val portraits: StorePortraits get() = requireNotNull(portraitCache)
    internal var roomResources: StoreRoomResources? = null
        private set
    private var fittingLook: PetLook? = null
    private var adView: AdView? = null
    private var tabMediator: TabLayoutMediator? = null
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private var bannerWidthDp: Int? = null
    private var pendingSection: StoreSection? = null
    private val videoVisibility = kotlinx.coroutines.flow.MutableStateFlow(false)
    internal val videoState: kotlinx.coroutines.flow.StateFlow<Boolean> get() = videoVisibility
    internal val videoAvailable: Boolean get() = videoVisibility.value
    private var showEarnOnEntry = false
    private var trimPages: Job? = null
    // Allow time to read a price between taps. Keep the shorter retention on low-RAM devices.
    private val pageRetentionMs by lazy {
        if (requireContext().getSystemService(ActivityManager::class.java)?.isLowRamDevice == true) 1_200L else 3_000L
    }
    internal var tabPreparation: StoreTabPreparation? = null
        private set
    // El listener se ata al ciclo de vida de la vista (alta en onViewCreated,
    // baja en onDestroyView) para retirar/recrear el banner si cambia el
    // consentimiento UMP, por ejemplo al volver de Ajustes.
    private val consentListener: ConsentStateListener = ConsentStateListener { canLoadAds ->
        onConsentStateChanged(canLoadAds)
    }
    private val pageChangeCallback: ViewPager2.OnPageChangeCallback =
        object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                renderVideoEntry()
                if (position == StoreSection.DECORATIONS.pageIndex) prepareRoom()
                keepPagesDuringSwitch()
                if (position != StoreSection.COINS.pageIndex && storeViewModel.uiState.value.notice?.type ==
                    StoreNoticeType.PURCHASE_CANCELLED) storeViewModel.clearNotice()
                rewardAds.discard()
                rewardAds.refresh()
                syncBannerWithConsent()
                if (position != StoreSection.COINS.pageIndex) {
                    showEarnOnEntry = false
                    goal = null
                    itemGoal = null
                    childFragmentManager.fragments.filterIsInstance<CoinsTabFragment>().firstOrNull()?.showEarning()
                }
            }

            override fun onPageScrollStateChanged(state: Int) {
                if (state == ViewPager2.SCROLL_STATE_DRAGGING || state == ViewPager2.SCROLL_STATE_IDLE) {
                    keepPagesDuringSwitch()
                }
            }
        }
    private val bannerLayoutChangeListener = View.OnLayoutChangeListener {
        _, left, _, right, _, oldLeft, _, oldRight, _ ->
        val width: Int = right - left
        val oldWidth: Int = oldRight - oldLeft
        if (width > 0 && width != oldWidth && adView != null) configureBannerAd()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let(roomTrial::restore)
        val savedLook = PetLook.byProduct(savedInstanceState?.getString("goalLook"))
        val savedAge = PetStage.entries.find { it.name == savedInstanceState?.getString("goalStage") }
        if (savedLook != null && savedAge != null) goal = savedLook to savedAge
        val itemId = savedInstanceState?.getString("goalItem")
        val section = StoreSection.entries.find { it.name == savedInstanceState?.getString("goalOrigin") }
        val pet = com.pixelpals.app.core.domain.PetType.entries.find { it.name == savedInstanceState?.getString("goalPet") }
        if (itemId != null && section != null && pet != null) itemGoal = CoinItemGoal(itemId, section, pet)
        storeViewModel = ViewModelProvider(
            this,
            StoreViewModel.Factory(requireActivity().application),
        )[StoreViewModel::class.java]
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        roomTrial.save(outState)
        itemGoal?.let {
            outState.putString("goalItem", it.id)
            outState.putString("goalOrigin", it.origin.name)
            outState.putString("goalPet", it.pet.name)
        }
        goal?.let {
            outState.putString("goalLook", it.first.product)
            outState.putString("goalStage", it.second.name)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val inflatedBinding: ActivityStoreBinding = ActivityStoreBinding.inflate(inflater, container, false)
        bindingReference = inflatedBinding
        return inflatedBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        portraitCache = StorePortraits(requireContext().applicationContext, viewLifecycleOwner.lifecycleScope)
        roomResources = StoreRoomResources(requireContext(), viewLifecycleOwner.lifecycleScope)
        rewardAds = RewardAds(this)
        ViewCompat.setAccessibilityHeading(binding.txtStoreTitle, true)
        binding.btnStoreOptions.setOnClickListener { showOptions() }
        binding.storeRoot.findViewById<android.widget.Button>(R.id.coinVideoEntry).apply {
            CoinVideo.bindEntry(this)
            setOnClickListener { openCoinsTab() }
        }
        CoinVideo.observe(this, ::setVideoAvailable, rewardAds::networkChanged)
        binding.storeWalletCard.setOnClickListener { openCoinsTab() }
        binding.configureStoreHeader()
        configurePager()
        binding.storePager.registerOnPageChangeCallback(pageChangeCallback)
        val preparation = StoreTabPreparation()
        tabPreparation = preparation
        viewLifecycleOwner.lifecycleScope.launch {
            preparation.prepare(this@StoreFragment, binding.storePager, requireNotNull(roomResources))
        }
        collectStoreState()
        if (BuildConfig.BANNER_ADS_ENABLED || BuildConfig.REWARDS_ENABLED) {
            consentManager.addListener(consentListener)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    // Outlive the root fade, but cancel on quick returns and before leaving the store.
                    delay(1_000)
                    val home = parentFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                    (home as? LivingHomeFragment)?.releaseHiddenRoomForStore()
                }
                launch {
                    RewardCenter.revision.collect { revision ->
                        if (revision > 0) storeViewModel.refreshWallet()
                        rewardAds.refresh()
                    }
                }
                while (isActive) {
                    delay(15_000)
                    if (suppressBanner()) rewardAds.refresh()
                }
            }
        }
        configureConsentAndAds()
        binding.storeRoot.addOnLayoutChangeListener(bannerLayoutChangeListener)
        analytics.track("store_opened_v16")
    }

    override fun onResume() {
        super.onResume()
        if (bindingReference == null) return
        // Reconciliación con throttle en cada primer plano de la Tienda: reintenta
        // PENDING/consume/ack y refresca el saldo aunque haya un aviso visible.
        if (!rewardInProgress()) storeViewModel.reconcilePurchasesIfDue()
        storeViewModel.refreshIfStale()
        syncBannerWithConsent()
        adView?.resume()
    }

    override fun onPause() {
        rewardAds.discard()
        adView?.pause()
        super.onPause()
    }

    override fun onDestroyView() {
        trimPages?.cancel()
        trimPages = null
        tabPreparation = null
        pendingSection = getCurrentSection()
        videoVisibility.value = false
        fittingLook = null
        rewardAds.discard()
        options?.dismiss()
        options = null
        largeOptions?.dismiss()
        largeOptions = null
        tabMediator?.detach()
        tabMediator = null
        binding.storePager.unregisterOnPageChangeCallback(pageChangeCallback)
        binding.storePager.adapter = null
        binding.storeRoot.removeOnLayoutChangeListener(bannerLayoutChangeListener)
        if (BuildConfig.BANNER_ADS_ENABLED || BuildConfig.REWARDS_ENABLED) {
            consentManager.removeListener(consentListener)
        }
        destroyBanner()
        portraitCache = null
        roomResources = null
        bindingReference = null
        super.onDestroyView()
    }

    fun selectSection(section: StoreSection) {
        pendingSection = section
        bindingReference?.storePager?.setCurrentItem(section.pageIndex, false)
    }

    fun getStoreViewModel(): StoreViewModel = storeViewModel

    fun getCurrentSection(): StoreSection = StoreSection.entries.firstOrNull { section ->
        section.pageIndex == binding.storePager.currentItem
    } ?: StoreSection.COSMETICS

    internal fun rewardLook(state: StoreUiState): PetLook? =
        fittingLook?.takeIf { it.pet == state.selectedPet }
            ?: goal?.first?.takeIf { it.pet == state.selectedPet && it !in state.ownedLooks }
            ?: PetLook.allFor(state.selectedPet).firstOrNull { it !in state.ownedLooks }
            ?: PetLook.forPet(state.selectedPet)

    internal fun fittingVisibility(look: PetLook?) {
        fittingLook = look
        if (look == null) rewardAds.discard()
        if (bindingReference != null) {
            syncBannerWithConsent()
            rewardAds.refresh()
        }
    }

    internal fun suppressBanner(): Boolean = fittingLook != null || bindingReference?.storePager?.currentItem == StoreSection.COINS.pageIndex

    internal fun returnToFitting() {
        val (look, stage) = goal ?: return
        childFragmentManager.setFragmentResult(StoreSection.COSMETICS.name, Bundle().apply {
            putString("look", look.product)
            putString("age", stage.name)
        })
        selectSection(StoreSection.COSMETICS)
    }

    internal fun setVideoAvailable(available: Boolean) {
        videoVisibility.value = available
        renderVideoEntry()
    }

    private fun renderVideoEntry() {
        val entry = bindingReference?.storeRoot?.findViewById<View>(R.id.coinVideoEntry) ?: return
        entry.visibility = if (videoAvailable && getCurrentSection() != StoreSection.COINS) View.VISIBLE else View.GONE
    }

    internal fun earningHint(missing: Int): String {
        if (!videoAvailable) return getString(R.string.store_insufficient_coins_detail)
        val amount = RewardKind.COINS.amount
        return if (missing in 1..amount) getString(R.string.extra_gap_after, amount, amount - missing)
        else getString(R.string.extra_gap_more, amount, missing - amount)
    }

    fun openCoinsTab() {
        showEarnOnEntry = true
        selectSection(StoreSection.COINS)
        childFragmentManager.fragments.filterIsInstance<CoinsTabFragment>().firstOrNull { it.isResumed }
            ?.let { consumeEarnRequest(it) }
    }

    internal fun consumeEarnRequest(tab: CoinsTabFragment) {
        if (showEarnOnEntry) {
            showEarnOnEntry = false
            tab.showEarning()
        }
    }

    internal fun openCoinsForItem(id: String, origin: StoreSection, position: ExtraPosition? = null) {
        goal = null
        val selected = storeViewModel.uiState.value.selectedPet
        itemGoal = CoinItemGoal(id, origin, selected)
        if (origin == StoreSection.COSMETICS) wishes.rememberReturn(selected, id, position)
        openCoinsTab()
    }

    internal fun rewardInProgress(): Boolean {
        val offers = rewardAds.offers.value
        return offers.presenting || RewardCenter.saving.value > 0 || (suppressBanner() && offers.status?.busy == true) ||
            com.pixelpals.app.PetService.isRewardAdActive
    }

    internal fun returnToItem(item: CoinItemGoal) {
        val state = storeViewModel.uiState.value
        if (item.pet != state.selectedPet || (itemGoal ?: wishes.goal(state)) != item) return
        if (item.origin == StoreSection.COINS || item.resolve(requireContext(), state) == null) return
        // The target fragment can already be recycled. Deliver once when its new view starts.
        childFragmentManager.setFragmentResult(item.origin.name, Bundle().apply {
            putString("item", item.id)
            putString("pet", item.pet.name)
        })
        selectSection(item.origin)
    }

    private fun prepareRoom() {
        val state = storeViewModel.uiState.value
        val pet = if (state.isInitialLoading) SelectedPetStore(requireContext()).load() else state.selectedPet
        val stage = PetStageRegistry.stageOf(pet)
        val look = PetLook.allFor(pet).singleOrNull { it.equipped() }
        roomResources?.prepareRoom(pet)
        viewLifecycleOwner.lifecycleScope.launch { portraits.load(pet, stage, look) }
    }

    /** Reuse already visited pages during a burst of taps. Never preload a neighbouring tab. */
    private fun keepPagesDuringSwitch() {
        val pager = bindingReference?.storePager ?: return
        val pages = pager.getChildAt(0) as? RecyclerView ?: return
        trimPages?.cancel()
        pages.setItemViewCacheSize(StoreSection.entries.size - 1)
        trimPages = viewLifecycleOwner.lifecycleScope.launch {
            delay(pageRetentionMs)
            if (pager.scrollState == ViewPager2.SCROLL_STATE_IDLE) pages.setItemViewCacheSize(0)
        }
    }

    private fun configurePager() {
        binding.storePager.adapter = StorePagerAdapter(this)
        // Let ViewPager2 save inactive pages instead of pinning both neighbouring catalogues.
        (binding.storePager.getChildAt(0) as? RecyclerView)?.apply {
            setItemViewCacheSize(0)
            layoutManager?.isItemPrefetchEnabled = false
        }
        // A tap goes directly to its destination. Swipes still track the finger via ViewPager2.
        tabMediator = TabLayoutMediator(binding.storeTabs, binding.storePager, true, false) { tab, position ->
            tab.text = getString(
                when (position) {
                    StoreSection.COSMETICS.pageIndex -> R.string.store_tab_extras
                    StoreSection.COINS.pageIndex -> R.string.store_tab_coins
                    StoreSection.DECORATIONS.pageIndex -> R.string.store_tab_home
                    else -> R.string.store_tab_coins
                },
            )
        }.also(TabLayoutMediator::attach)
        pendingSection?.let(::selectSection)
    }

    private fun collectStoreState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { RewardCenter.saving.collect { storeViewModel.setSavingReward(it > 0) } }
                storeViewModel.uiState.collect { state ->
                    if (bindingReference == null) return@collect
                    binding.renderWallet(state)
                    goal?.first?.let { look ->
                        if (!state.isInitialLoading && (look in state.ownedLooks || look.pet != state.selectedPet)) goal = null
                    }
                    if (!state.isInitialLoading && itemGoal?.pet != state.selectedPet) itemGoal = null
                    renderStoreState(state)
                    if (state.activeOperation == null && !state.isRefreshing) rewardAds.refresh()
                }
            }
        }
    }

    private fun renderStoreState(state: StoreUiState) {
        val notice: StoreNotice? = state.notice
        val restoring: Boolean = state.activeOperation is ActiveStoreOperation.RestorePurchases
        binding.cardStoreState.visibility = if (state.isInitialLoading || restoring || notice != null || state.savingReward) {
            View.VISIBLE
        } else {
            View.GONE
        }
        binding.progressStoreLoading.visibility = if (state.isInitialLoading || restoring) View.VISIBLE else View.GONE
        val status = when {
            state.savingReward -> getString(R.string.reward_saving)
            restoring -> getString(R.string.store_restore_in_progress)
            else -> notice?.let(::getNoticeText).orEmpty()
        }
        if (binding.txtStoreStatus.text.toString() != status) binding.txtStoreStatus.text = status
        binding.cardStoreState.setBackgroundResource(if (isErrorNotice(notice)) R.drawable.bg_status_error else R.drawable.bg_status_info)
        binding.txtStoreStatus.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (isErrorNotice(notice)) R.color.status_error_fg else R.color.status_info_fg,
            ),
        )
        val canOpenCoins: Boolean = notice?.type == StoreNoticeType.INSUFFICIENT_COINS
        val checkPayment = state.pendingPackIds.isEmpty() && when (notice?.type) {
            StoreNoticeType.PURCHASE_PENDING, StoreNoticeType.PURCHASE_FAILED, StoreNoticeType.RESTORE_FAILED,
            StoreNoticeType.BILLING_UNAVAILABLE -> true
            else -> false
        }
        val canRetry = notice?.type == StoreNoticeType.STORE_FAILURE
        binding.btnStoreRetry.visibility = if (notice != null && !restoring && !state.savingReward) {
            View.VISIBLE
        } else {
            View.GONE
        }
        binding.btnStoreRetry.setText(
            when {
                canOpenCoins -> R.string.store_open_coins
                checkPayment -> R.string.checkout_check
                canRetry -> R.string.selection_retry
                else -> android.R.string.ok
            },
        )
        binding.btnStoreRetry.setOnClickListener {
            if (canOpenCoins) {
                storeViewModel.clearNotice()
                openCoinsTab()
            } else if (checkPayment) {
                if (!rewardInProgress()) storeViewModel.restorePurchases()
            } else if (canRetry) {
                storeViewModel.refresh()
            } else {
                storeViewModel.clearNotice()
            }
        }
        updateRestoreItem(state)
    }

    private fun showOptions() {
        // AppCompat popup rows are single-line and truncate both actions at large font scales.
        if (resources.configuration.fontScale > 1.15f) {
            val panel = layoutInflater.inflate(R.layout.store_options_large, null)
            val dialog = MaterialAlertDialogBuilder(requireContext())
                .setView(panel)
                .setNegativeButton(android.R.string.cancel, null)
                .create()
            panel.findViewById<View>(R.id.btnStoreEconomyInfo).setOnClickListener {
                dialog.dismiss()
                showEconomyHelp()
            }
            panel.findViewById<View>(R.id.btnRestorePurchases).setOnClickListener {
                dialog.dismiss()
                if (!rewardInProgress()) storeViewModel.restorePurchases()
            }
            dialog.setOnDismissListener { largeOptions = null }
            largeOptions = dialog
            dialog.show()
            updateRestoreItem(storeViewModel.uiState.value)
            return
        }
        val popup: PopupMenu = PopupMenu(
            requireContext(), binding.btnStoreOptions, android.view.Gravity.END, 0, R.style.PixelPalsStoreOptions,
        )
        popup.inflate(R.menu.store_options)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.btnStoreEconomyInfo -> showEconomyHelp()
                R.id.btnRestorePurchases -> if (!rewardInProgress()) storeViewModel.restorePurchases()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        popup.setOnDismissListener { options = null }
        options = popup
        updateRestoreItem(storeViewModel.uiState.value)
        popup.show()
    }

    private fun updateRestoreItem(state: StoreUiState) {
        if (options == null && largeOptions == null) return
        val available = !rewardInProgress() && !state.isInitialLoading && !state.isRefreshing && state.activeOperation == null
        val label = if (state.activeOperation is ActiveStoreOperation.RestorePurchases) {
            R.string.store_restore_in_progress
        } else R.string.store_restore
        options?.menu?.findItem(R.id.btnRestorePurchases)?.apply {
            isEnabled = available
            setTitle(label)
        }
        largeOptions?.findViewById<android.widget.Button>(R.id.btnRestorePurchases)?.apply {
            isEnabled = available
            setText(label)
        }
    }

    internal fun showEconomyHelp() {
        if (childFragmentManager.isStateSaved) return
        StoreEconomyDialog().show(childFragmentManager, "storeEconomy")
    }

    private fun getNoticeText(notice: StoreNotice): String = when (notice.type) {
        StoreNoticeType.INSUFFICIENT_COINS -> getString(R.string.store_insufficient_coins)
        StoreNoticeType.PURCHASE_CANCELLED -> getString(R.string.store_purchase_cancelled)
        StoreNoticeType.PURCHASE_PENDING -> getString(R.string.store_purchase_pending)
        StoreNoticeType.BILLING_UNAVAILABLE -> getString(R.string.store_billing_unavailable)
        StoreNoticeType.PURCHASE_FAILED -> getString(R.string.store_purchase_failed)
        StoreNoticeType.STORE_FAILURE -> getString(
            if (notice.detail == "pilot_artwork") R.string.store_extra_unavailable else R.string.store_error
        )
        StoreNoticeType.EQUIP_AFTER_PURCHASE_FAILED -> getString(R.string.store_equip_after_purchase_failed)
        StoreNoticeType.RESTORE_SUCCEEDED -> resources.getQuantityString(
            R.plurals.store_restored_count, notice.count, notice.count,
        )
        StoreNoticeType.NOTHING_TO_RESTORE -> getString(R.string.store_restore_nothing)
        StoreNoticeType.RESTORE_FAILED -> getString(if (storeViewModel.uiState.value.pendingPackIds.isEmpty())
            R.string.store_restore_failed else R.string.checkout_retry)
        StoreNoticeType.ITEM_BOUGHT -> getString(R.string.checkout_owned, notice.detail,
            requireContext().coinQuantity(storeViewModel.uiState.value.balance))
        StoreNoticeType.RECHECK_ITEM -> getString(R.string.checkout_changed)
        StoreNoticeType.PAYMENT_CHECKED -> getString(R.string.checkout_checked)
    }

    private fun isErrorNotice(notice: StoreNotice?): Boolean = when (notice?.type) {
        StoreNoticeType.ITEM_BOUGHT,
        StoreNoticeType.PAYMENT_CHECKED,
        StoreNoticeType.PURCHASE_CANCELLED,
        StoreNoticeType.PURCHASE_PENDING,
        StoreNoticeType.RESTORE_SUCCEEDED,
        StoreNoticeType.NOTHING_TO_RESTORE,
        null -> false
        else -> true
    }

    private fun configureConsentAndAds() {
        if (!BuildConfig.BANNER_ADS_ENABLED && !BuildConfig.REWARDS_ENABLED) {
            binding.bannerAdContainer.visibility = View.GONE
            return
        }
        // UMP must be asked for an update in this process before the banner
        // may initialize; gatherConsent() starts that refresh.
        consentManager.gatherConsent(requireActivity()) { error ->
            if (error != null) {
                android.util.Log.w("UMP", "Consent failed: ${error.errorCode} ${error.message}")
            }
            syncBannerWithConsent()
        }
    }

    /**
     * Reacción a un cambio de consentimiento UMP (formulario de privacidad o
     * actualización de consentimiento). Si se revoca, el banner ya cargado se
     * destruye y no se vuelve a pedir; si se permite de nuevo, se descarta el
     * anterior (la personalización pudo cambiar) y se recrea al estar visible.
     */
    private fun onConsentStateChanged(canLoadAds: Boolean) {
        if (bindingReference == null) return
        rewardAds.discard(VideoStep.ACCESS_CHANGED)
        rewardAds.refresh()
        if (!canLoadAds) {
            destroyBanner()
            return
        }
        destroyBanner()
        syncBannerWithConsent()
    }

    /**
     * Sincroniza el banner con el consentimiento actual. Se llama en onResume,
     * en el callback de gatherConsent y en el listener de consentimiento.
     */
    private fun syncBannerWithConsent() {
        if (bindingReference == null) return
        if (suppressBanner() || !BuildConfig.BANNER_ADS_ENABLED || !consentManager.canLoadAds) {
            destroyBanner()
            return
        }
        // No cargar mientras la Tienda está oculta/en pausa: onResume volverá a
        // sincronizar y cargará con el ancho ya medido.
        if (!isResumed) return
        initializeMobileAds()
    }

    private fun destroyBanner() {
        adView?.destroy()
        adView = null
        bannerWidthDp = null
        bindingReference?.bannerAdContainer?.let { container ->
            container.removeAllViews()
            container.visibility = View.GONE
        }
    }

    private fun initializeMobileAds() {
        if (suppressBanner() || !BuildConfig.BANNER_ADS_ENABLED || !consentManager.canLoadAds) return
        // UMP completes on a later main-thread callback. The store can have
        // been hidden or its view destroyed in the meantime, so never start
        // banner work without an attached view/context.
        if (!isAdded || bindingReference == null || !isResumed) return
        if (!isMobileAdsInitialized.compareAndSet(false, true)) {
            configureBannerAd()
            return
        }
        if (BuildConfig.DEBUG && BuildConfig.UMP_TEST_DEVICE_ID.isNotBlank()) {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf(BuildConfig.UMP_TEST_DEVICE_ID))
                    .build(),
            )
        }
        MobileAds.initialize(requireContext()) {
            activity?.runOnUiThread {
                if (isAdded && isResumed && bindingReference != null && consentManager.canLoadAds) {
                    configureBannerAd()
                }
            }
        }
    }

    private fun configureBannerAd() {
        if (suppressBanner() || !BuildConfig.BANNER_ADS_ENABLED || !consentManager.canLoadAds) return
        if (!isAdded || !isResumed) return
        val currentBinding: ActivityStoreBinding = bindingReference ?: return
        val container: FrameLayout = currentBinding.bannerAdContainer
        val currentContext: Context = context ?: return
        container.post {
            if (suppressBanner() || !BuildConfig.BANNER_ADS_ENABLED || !consentManager.canLoadAds) return@post
            if (!isAdded || !isResumed || bindingReference?.bannerAdContainer !== container) return@post
            val widthDp: Int = calculateBannerWidthDp(currentBinding)
            if (adView != null && bannerWidthDp == widthDp) return@post
            adView?.destroy()
            container.removeAllViews()
            bannerWidthDp = widthDp
            val bannerView: AdView = createBannerView(currentContext, container, widthDp)
            container.visibility = View.GONE
            container.addView(
                bannerView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            adView = bannerView
            bannerView.loadAd(AdRequest.Builder().build())
        }
    }

    private fun createBannerView(context: Context, container: FrameLayout, widthDp: Int): AdView {
        val bannerView: AdView = AdView(context)
        bannerView.setAdUnitId(BuildConfig.ADMOB_BANNER_AD_UNIT_ID)
        bannerView.setAdSize(
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp),
        )
        bannerView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                // Un banner destruido por revocación/ocultación no debe volver a
                // mostrarse si su callback llega tarde.
                if (adView !== bannerView || bindingReference == null || !consentManager.canLoadAds) return
                container.visibility = View.VISIBLE
                container.requestLayout()
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {
                android.util.Log.w(
                    "AdMob",
                    "Banner failed: code=${adError.code} msg=${adError.message}",
                )
                if (adView === bannerView && bindingReference != null) {
                    container.visibility = View.GONE
                }
            }
        }
        return bannerView
    }

    private fun calculateBannerWidthDp(storeBinding: ActivityStoreBinding): Int =
        ((storeBinding.storeRoot.width - storeBinding.bannerAdContainer.paddingLeft -
            storeBinding.bannerAdContainer.paddingRight) / resources.displayMetrics.density)
            .roundToInt().coerceAtLeast(1)

    private class StorePagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {
        override fun getItemCount(): Int = StoreSection.entries.size

        override fun createFragment(position: Int): Fragment = when (position) {
            StoreSection.COSMETICS.pageIndex -> CosmeticsTabFragment()
            StoreSection.DECORATIONS.pageIndex -> com.pixelpals.app.feature.home.DecorationsTabFragment()
            else -> CoinsTabFragment()
        }
    }
}
