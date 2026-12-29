package com.pixelpals.app.feature.store

import android.os.Bundle
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.feature.rewards.RewardAds
import com.pixelpals.app.feature.rewards.RewardCenter
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.material.tabs.TabLayoutMediator
import androidx.viewpager2.widget.ViewPager2
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.ConsentStateListener
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.databinding.ActivityStoreBinding
import com.pixelpals.app.feature.store.billing.BillingRepository
import com.pixelpals.app.feature.store.billing.PurchaseResult
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

class StoreFragment : Fragment() {
    private var bindingReference: ActivityStoreBinding? = null
    private val binding: ActivityStoreBinding
        get() = requireNotNull(bindingReference)
    private val analytics: AnalyticsTracker by lazy { AppServices.analytics(requireContext()) }
    private val billing: BillingRepository by lazy { AppServices.billingRepository(requireContext()) }
    private val consentManager: GoogleMobileAdsConsentManager by lazy {
        GoogleMobileAdsConsentManager.getInstance(requireContext().applicationContext)
    }
    private lateinit var selectedPetStore: SelectedPetStore
    private lateinit var selectedPet: PetType
    private lateinit var storeViewModel: StoreViewModel
    internal lateinit var rewardAds: RewardAds
        private set
    internal var goal: Pair<PetLook, PetStage>? = null
    private var fittingOpen = false
    private var adView: AdView? = null
    private var tabMediator: TabLayoutMediator? = null
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private var isPurchaseInProgress: Boolean = false
    private var bannerWidthDp: Int? = null
    private var pendingSection: StoreSection? = null
    // El listener se ata al ciclo de vida de la vista (alta en onViewCreated,
    // baja en onDestroyView) para retirar/recrear el banner si cambia el
    // consentimiento UMP, por ejemplo al volver de Ajustes.
    private val consentListener: ConsentStateListener = ConsentStateListener { canLoadAds ->
        onConsentStateChanged(canLoadAds)
    }
    private val pageChangeCallback: ViewPager2.OnPageChangeCallback =
        object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                rewardAds.discard()
                rewardAds.refresh()
                syncBannerWithConsent()
                if (position == StoreSection.COINS.pageIndex) storeViewModel.loadCoinCatalog()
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
        val savedLook = PetLook.entries.find { it.product == savedInstanceState?.getString("goalLook") }
        val savedAge = PetStage.entries.find { it.name == savedInstanceState?.getString("goalStage") }
        if (savedLook != null && savedAge != null) goal = savedLook to savedAge
        storeViewModel = ViewModelProvider(
            this,
            StoreViewModel.Factory(requireActivity().application),
        )[StoreViewModel::class.java]
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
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
        rewardAds = RewardAds(this)
        selectedPetStore = SelectedPetStore(requireContext())
        selectedPet = selectedPetStore.load()
        binding.btnRestorePurchases.setOnClickListener { storeViewModel.restorePurchases() }
        binding.btnStoreEconomyInfo.setOnClickListener {
            val show: Boolean = binding.txtStoreEconomyDetail.visibility != View.VISIBLE
            binding.txtStoreEconomyDetail.visibility = if (show) View.VISIBLE else View.GONE
            binding.btnStoreEconomyInfo.setText(
                if (show) R.string.store_economy_info_hide else R.string.store_economy_info,
            )
        }
        configurePager()
        binding.storePager.registerOnPageChangeCallback(pageChangeCallback)
        if (binding.storePager.currentItem == StoreSection.COINS.pageIndex) {
            storeViewModel.loadCoinCatalog()
        }
        refreshHeader()
        collectStoreState()
        if (BuildConfig.BANNER_ADS_ENABLED || BuildConfig.REWARDS_ENABLED) {
            consentManager.addListener(consentListener)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    RewardCenter.revision.collect { revision ->
                        if (revision > 0) storeViewModel.refresh()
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
        storeViewModel.reconcilePurchasesIfDue()
        analytics.track("store_opened_v16")
    }

    override fun onResume() {
        super.onResume()
        if (bindingReference == null) return
        refreshHeader()
        // Reconciliación con throttle en cada primer plano de la Tienda: reintenta
        // PENDING/consume/ack y refresca el saldo aunque haya un aviso visible.
        storeViewModel.reconcilePurchasesIfDue()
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
        fittingOpen = false
        rewardAds.discard()
        tabMediator?.detach()
        tabMediator = null
        binding.storePager.unregisterOnPageChangeCallback(pageChangeCallback)
        binding.storeRoot.removeOnLayoutChangeListener(bannerLayoutChangeListener)
        if (BuildConfig.BANNER_ADS_ENABLED || BuildConfig.REWARDS_ENABLED) {
            consentManager.removeListener(consentListener)
        }
        destroyBanner()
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

    internal fun fittingVisibility(opened: Boolean) {
        fittingOpen = opened
        if (!opened) rewardAds.discard()
        if (bindingReference != null) {
            syncBannerWithConsent()
            rewardAds.refresh()
        }
    }

    internal fun suppressBanner(): Boolean = fittingOpen || bindingReference?.storePager?.currentItem == StoreSection.COINS.pageIndex

    internal fun returnToFitting() {
        val (look, stage) = goal ?: return
        selectSection(StoreSection.COSMETICS)
        binding.storePager.post {
            if (isResumed && getCurrentSection() == StoreSection.COSMETICS) {
                childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>()
                    .firstOrNull { it.view != null }?.openLook(look, stage)
            }
        }
    }

    fun openCoinsTab() {
        selectSection(StoreSection.COINS)
    }

    fun purchaseCoinPack(
        coinProduct: CoinProduct,
        onFinished: (PurchaseResult) -> Unit = {},
    ) {
        if (isPurchaseInProgress || rewardAds.offers.value.presenting || com.pixelpals.app.PetService.isRewardAdActive) {
            onFinished(PurchaseResult.Unavailable)
            return
        }
        if (!storeViewModel.beginCoinPurchase(coinProduct.productId)) {
            onFinished(PurchaseResult.Unavailable)
            return
        }
        isPurchaseInProgress = true
        val hostActivity = requireActivity()
        billing.launchPurchase(hostActivity, coinProduct.productId) { result ->
            hostActivity.runOnUiThread {
                isPurchaseInProgress = false
                if (result == PurchaseResult.Success) {
                    analytics.track("coins_purchased", mapOf("product_id" to coinProduct.productId))
                    Toast.makeText(
                        hostActivity.applicationContext,
                        hostActivity.getString(R.string.coins_purchase_success, coinProduct.coinAmount),
                        Toast.LENGTH_SHORT,
                    ).show()
                    if (bindingReference != null) refreshHeader()
                }
                storeViewModel.handleCoinPurchase(result)
                onFinished(result)
            }
        }
    }

    private fun configurePager() {
        binding.storePager.adapter = StorePagerAdapter(this)
        binding.storePager.offscreenPageLimit = StoreSection.entries.size - 1
        tabMediator = TabLayoutMediator(binding.storeTabs, binding.storePager) { tab, position ->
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
                storeViewModel.uiState.collect { state ->
                    if (bindingReference == null) return@collect
                    binding.txtStoreWallet.text = getString(
                        R.string.store_wallet_compact_format,
                        state.balance,
                        com.pixelpals.app.core.economy.EconomyTransparency.DAILY_CARE_COINS,
                    )
                    binding.txtStoreEconomyDetail.text = com.pixelpals.app.core.economy.economySummaryText(
                        requireContext(),
                        state.balance,
                        state.lockedPremiumPets.mapNotNull { item ->
                            item.coinPrice?.let { item.displayName to it }
                        },
                    )
                    if (!state.isInitialLoading && (state.lookOwned || goal?.first?.pet != state.selectedPet)) goal = null
                    renderStoreState(state)
                    if (state.activeOperation == null && !state.isRefreshing) rewardAds.refresh()
                }
            }
        }
    }

    private fun renderStoreState(state: StoreUiState) {
        val notice: StoreNotice? = state.notice
        val restoring: Boolean = state.activeOperation is ActiveStoreOperation.RestorePurchases
        binding.cardStoreState.visibility = if (state.isInitialLoading || restoring || notice != null) {
            View.VISIBLE
        } else {
            View.GONE
        }
        binding.progressStoreLoading.visibility = if (state.isInitialLoading || restoring) View.VISIBLE else View.GONE
        binding.txtStoreStatus.text = if (restoring) getString(R.string.store_restore_in_progress)
            else notice?.let(::getNoticeText).orEmpty()
        binding.txtStoreStatus.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (isErrorNotice(notice)) R.color.red_error else R.color.status_info_fg,
            ),
        )
        val canOpenCoins: Boolean = notice?.type == StoreNoticeType.INSUFFICIENT_COINS
        val canRetry: Boolean = notice?.type == StoreNoticeType.STORE_FAILURE ||
            notice?.type == StoreNoticeType.RESTORE_FAILED
        binding.btnStoreRetry.visibility = if (canRetry || canOpenCoins) {
            View.VISIBLE
        } else {
            View.GONE
        }
        binding.btnStoreRetry.setText(
            if (canOpenCoins) R.string.store_open_coins else R.string.selection_retry,
        )
        binding.btnStoreRetry.setOnClickListener {
            if (canOpenCoins) {
                storeViewModel.clearNotice()
                openCoinsTab()
            } else if (notice?.type == StoreNoticeType.RESTORE_FAILED) {
                storeViewModel.restorePurchases()
            } else {
                storeViewModel.refresh()
            }
        }
        binding.btnRestorePurchases.isEnabled = !state.isInitialLoading && !state.isRefreshing &&
            state.activeOperation == null
        binding.btnRestorePurchases.setText(if (restoring) {
            R.string.store_restore_in_progress
        } else {
            R.string.store_restore
        })
    }

    private fun refreshHeader() {
        selectedPet = selectedPetStore.load()
        binding.txtStoreSubtitle.text = getString(
            R.string.store_subtitle_format,
            getString(selectedPet.displayNameResId),
        )
    }

    private fun getNoticeText(notice: StoreNotice): String = when (notice.type) {
        StoreNoticeType.INSUFFICIENT_COINS -> getString(R.string.store_insufficient_coins)
        StoreNoticeType.PURCHASE_CANCELLED -> getString(R.string.store_purchase_cancelled)
        StoreNoticeType.PURCHASE_PENDING -> getString(R.string.store_purchase_pending)
        StoreNoticeType.BILLING_UNAVAILABLE -> getString(R.string.store_billing_unavailable)
        StoreNoticeType.PURCHASE_FAILED -> getString(R.string.store_purchase_failed)
        StoreNoticeType.STORE_FAILURE -> notice.detail ?: getString(R.string.store_error)
        StoreNoticeType.EQUIP_AFTER_PURCHASE_FAILED -> getString(R.string.store_equip_after_purchase_failed)
        StoreNoticeType.RESTORE_SUCCEEDED -> resources.getQuantityString(
            R.plurals.store_restored_count, notice.count, notice.count,
        )
        StoreNoticeType.NOTHING_TO_RESTORE -> getString(R.string.store_restore_nothing)
        StoreNoticeType.RESTORE_FAILED -> getString(R.string.store_restore_failed)
    }

    private fun isErrorNotice(notice: StoreNotice?): Boolean = when (notice?.type) {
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
        rewardAds.discard()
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
