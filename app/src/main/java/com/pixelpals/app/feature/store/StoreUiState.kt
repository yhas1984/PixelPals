package com.pixelpals.app.feature.store

import com.pixelpals.app.data.catalog.CosmeticEquipment
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pixelpals.app.PetService
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.feature.home.Decoration
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.PetCatalogItem
import com.pixelpals.app.data.catalog.StoreCatalogSnapshot
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.feature.store.billing.BillingRepository
import com.pixelpals.app.feature.store.billing.ProductCatalogResult
import com.pixelpals.app.feature.store.billing.PurchaseResult
import com.pixelpals.app.feature.store.billing.RestoreResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CoinCatalogState {
    data object NotRequested : CoinCatalogState
    data object Loading : CoinCatalogState
    data class Available(
        val prices: Map<String, String>,
        val missingProductIds: Set<String> = emptySet(),
    ) : CoinCatalogState
    data class Unavailable(val reason: String) : CoinCatalogState
}

enum class StoreNoticeType {
    INSUFFICIENT_COINS,
    PURCHASE_CANCELLED,
    PURCHASE_PENDING,
    BILLING_UNAVAILABLE,
    PURCHASE_FAILED,
    STORE_FAILURE,
    EQUIP_AFTER_PURCHASE_FAILED,
    RESTORE_SUCCEEDED,
    NOTHING_TO_RESTORE,
    RESTORE_FAILED,
    ITEM_BOUGHT,
    RECHECK_ITEM,
    PAYMENT_CHECKED,
}

data class StoreNotice(
    val type: StoreNoticeType,
    val detail: String? = null,
    val count: Int = 0,
)

sealed interface ActiveStoreOperation {
    val id: String

    data class UnlockPet(override val id: String) : ActiveStoreOperation
    data class Wardrobe(override val id: String) : ActiveStoreOperation
    data class PurchaseCosmetic(override val id: String) : ActiveStoreOperation
    data class PurchaseDecoration(override val id: String) : ActiveStoreOperation
    data class EquipCosmetic(override val id: String) : ActiveStoreOperation
    data class PurchaseCoins(override val id: String) : ActiveStoreOperation
    data object RestorePurchases : ActiveStoreOperation { override val id: String = "restore" }
}

data class StoreUiState(
    val selectedPet: PetType = PetType.CORGI,
    val balance: Int = 0,
    val lockedPremiumPets: List<PetCatalogItem> = emptyList(),
    val cosmetics: List<Cosmetic> = emptyList(),
    val ownedCosmeticIds: Set<String> = emptySet(),
    val equipment: CosmeticEquipment = CosmeticEquipment(),
    val lookOwned: Boolean = false,
    val lookEquipped: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val activeOperation: ActiveStoreOperation? = null,
    val notice: StoreNotice? = null,
    val coinCatalogState: CoinCatalogState = CoinCatalogState.NotRequested,
    val hasLoadedBalance: Boolean = false,
    val savingReward: Boolean = false,
    val pendingPackIds: Set<String> = emptySet(),
    val confirmedPackId: String? = null,
    val ownedDecorations: Set<String> = emptySet(),
)

internal val StoreUiState.lookAction: CosmeticAction
    get() = StoreCatalogPolicy.cosmeticAction(lookOwned, lookEquipped)

interface StoreDataSource {
    suspend fun getCatalog(selectedPet: PetType): StoreCatalogSnapshot
    suspend fun getBalance(): Int
    fun getCosmetics(): List<Cosmetic>
    fun getCosmeticEquipment(petId: String): CosmeticEquipment
    suspend fun setEquippedCosmetic(petId: String, cosmeticId: String, equipped: Boolean)
    suspend fun changeLook(pet: PetType, action: CosmeticAction, quote: CoinQuote? = null): CoinSpendResult
    suspend fun purchasePet(petType: PetType): CoinSpendResult
    suspend fun purchaseCosmetic(petId: String, cosmeticId: String, quote: CoinQuote): CoinSpendResult
    suspend fun getOwnedDecorations(): Set<String>
    suspend fun purchaseDecoration(id: String, quote: CoinQuote): CoinSpendResult
}

class RepositoryStoreDataSource(context: Context) : StoreDataSource {
    private val applicationContext: Context = context.applicationContext
    private val repository: PixelPalsRepository = AppServices.repository(applicationContext)

    override suspend fun getCatalog(selectedPet: PetType): StoreCatalogSnapshot =
        repository.getStoreCatalog(selectedPet)

    override suspend fun getBalance(): Int = repository.getCoinBalance(null)

    override suspend fun getOwnedDecorations(): Set<String> =
        AppServices.companions(applicationContext).dao.getAllInventory().mapTo(mutableSetOf()) { it.decorationId }

    override suspend fun purchaseDecoration(id: String, quote: CoinQuote): CoinSpendResult = repository.purchaseDecorationWithCoins(id, quote)

    override fun getCosmetics(): List<Cosmetic> = CosmeticCatalog.all(applicationContext)

    override fun getCosmeticEquipment(petId: String): CosmeticEquipment =
        repository.getCosmeticEquipment(petId)

    override suspend fun setEquippedCosmetic(petId: String, cosmeticId: String, equipped: Boolean) {
        repository.setEquippedCosmetic(petId, cosmeticId, equipped)
    }

    override suspend fun changeLook(pet: PetType, action: CosmeticAction, quote: CoinQuote?): CoinSpendResult {
        val look = PetLook.forPet(pet) ?: return CoinSpendResult.Failure("species")
        if (action == CosmeticAction.BUY) return repository.purchaseLook(pet, look, quote)
        // Closing the tab during a disk write must not leave the desktop on the previous look.
        withContext(NonCancellable) {
            repository.equipLook(pet, look, action == CosmeticAction.EQUIP)
            PetService.requestOverlayReload(applicationContext)
        }
        return CoinSpendResult.AlreadyOwned
    }

    override suspend fun purchasePet(petType: PetType): CoinSpendResult =
        repository.purchasePetWithCoins(petType)

    override suspend fun purchaseCosmetic(
        petId: String,
        cosmeticId: String,
        quote: CoinQuote,
    ): CoinSpendResult = repository.purchaseCosmeticWithCoins(petId, cosmeticId, quote)
}

class StoreViewModel(
    application: Application,
    private val dataSource: StoreDataSource = RepositoryStoreDataSource(application),
    private val billing: BillingRepository = AppServices.billingRepository(application),
    private val selectedPetProvider: () -> PetType = { SelectedPetStore(application).load() },
    private val petRefreshRequester: () -> Unit = { PetService.requestPetRefresh(application) },
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val reconcileThrottleMs: Long = DEFAULT_RECONCILE_THROTTLE_MS,
) : AndroidViewModel(application) {
    private data class StoreSnapshot(
        val selectedPet: PetType,
        val lockedPremiumPets: List<PetCatalogItem>,
        val cosmetics: List<Cosmetic>,
        val balance: Int,
        val ownedCosmeticIds: Set<String>,
        val equipment: CosmeticEquipment,
        val lookOwned: Boolean,
        val ownedDecorations: Set<String>,
    )

    private fun pendingPacks(): Set<String> = billing.pendingProductIds().intersect(
        CoinProduct.CATALOG.map { it.productId }.toSet(),
    )

    private val mutableUiState = MutableStateFlow(StoreUiState(pendingPackIds = pendingPacks()))
    val uiState: StateFlow<StoreUiState> = mutableUiState.asStateFlow()
    private var refreshJob: Job? = null
    private var coinCatalogJob: Job? = null
    private var refreshGeneration: Long = 0
    private var lastSnapshotAt: Long = 0L
    private var lastReconcileAttemptAt: Long? = null
    private var refreshQueued = false

    init {
        billing.setLatePurchaseListener(::handleLatePurchaseResult)
        refresh()
    }

    fun refresh() {
        refresh(preserveNotice = false)
    }

    fun refreshWallet() = refresh(preserveNotice = true)

    internal fun setSavingReward(saving: Boolean) {
        mutableUiState.update { it.copy(savingReward = saving) }
    }

    private fun refresh(preserveNotice: Boolean) {
        val active = mutableUiState.value.activeOperation
        if (active != null) {
            refreshQueued = true
            return
        }
        val selectedPet: PetType = selectedPetProvider()
        val isBlocking: Boolean = mutableUiState.value.lockedPremiumPets.isEmpty() &&
            mutableUiState.value.cosmetics.isEmpty()
        refreshQueued = false
        val generation: Long = beginRefresh()
        refreshJob = viewModelScope.launch {
            mutableUiState.update { state ->
                state.copy(
                    isInitialLoading = isBlocking,
                    isRefreshing = !isBlocking,
                    notice = if (preserveNotice) state.notice else null,
                )
            }
            publishSnapshot(selectedPet, generation, preserveNotice = preserveNotice, clearActiveOperation = false)
        }
    }

    fun refreshIfPetChanged() {
        val state: StoreUiState = mutableUiState.value
        if (state.isInitialLoading || state.activeOperation != null) return
        if (selectedPetProvider() != state.selectedPet) refresh()
    }

    fun refreshIfStale(maxAgeMs: Long = DEFAULT_REFRESH_AGE_MS) {
        val state: StoreUiState = mutableUiState.value
        if (state.isInitialLoading || state.activeOperation != null || state.isRefreshing) {
            return
        }
        val selectedPet: PetType = selectedPetProvider()
        // Un aviso visible (compra cancelada, pendiente o saldo insuficiente) no
        // debe bloquear el refresco del saldo; se conserva mientras se actualiza.
        if (selectedPet != state.selectedPet || nowMillis() - lastSnapshotAt > maxAgeMs) {
            refresh(preserveNotice = true)
        }
    }

    fun unlockPremiumPet(item: PetCatalogItem) {
        val petType: PetType = item.petType ?: return
        val operationId: String = item.productId ?: item.id
        if (!startOperation(ActiveStoreOperation.UnlockPet(operationId))) return
        viewModelScope.launch {
            val result: CoinSpendResult = runCatching { dataSource.purchasePet(petType) }
                .getOrElse { CoinSpendResult.Failure(it.message ?: "Purchase failed") }
            completeCoinSpend(result)
        }
    }

    fun changeLook(look: PetLook, action: CosmeticAction) {
        val state = uiState.value
        if (selectedPetProvider() != look.pet || state.selectedPet != look.pet ||
            state.isInitialLoading || state.isRefreshing || state.lookAction != action ||
            (action == CosmeticAction.BUY && state.balance < look.price) ||
            !startOperation(ActiveStoreOperation.Wardrobe(look.product))) return
        viewModelScope.launch {
            val result = try {
                dataSource.changeLook(look.pet, action, CoinQuote(state.balance, look.price))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CoinSpendResult.Failure("wardrobe")
            }
            if (result is CoinSpendResult.Failure) {
                completeCoinSpend(CoinSpendResult.Failure(
                    getApplication<Application>().getString(com.pixelpals.app.R.string.explorer_error)
                ))
            } else {
                completeCoinSpend(result)
            }
        }
    }

    internal fun purchaseDecoration(item: Decoration, pet: PetType, balance: Int, title: String) {
        val state = uiState.value
        if (state.activeOperation != null) return
        if (item != DecorationCatalog.find(item.id) || item.price <= 0 || item.expedition != null ||
            item.id in state.ownedDecorations || !canSpend(pet, balance, item.price)) {
            requestReview()
            return
        }
        if (!startOperation(ActiveStoreOperation.PurchaseDecoration(item.id))) return
        viewModelScope.launch {
            val result = try {
                dataSource.purchaseDecoration(item.id, CoinQuote(balance, item.price))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CoinSpendResult.Failure("")
            }
            completeCoinSpend(result, title)
        }
    }

    private fun canSpend(pet: PetType, balance: Int, price: Int): Boolean {
        val state = uiState.value
        return state.hasLoadedBalance && !state.isInitialLoading && !state.isRefreshing &&
            selectedPetProvider() == pet && state.selectedPet == pet && state.balance == balance && balance >= price
    }

    internal fun requestReview() {
        mutableUiState.update { it.copy(notice = StoreNotice(StoreNoticeType.RECHECK_ITEM)) }
        refreshWallet()
    }

    fun purchaseCosmetic(
        cosmetic: Cosmetic,
        quote: StoreUiState = uiState.value,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        if (uiState.value.activeOperation != null) return
        if (cosmetic.retired || cosmetic.coinPrice == null || cosmetic !in uiState.value.cosmetics ||
            cosmetic.productId in uiState.value.ownedCosmeticIds ||
            !canSpend(quote.selectedPet, quote.balance, cosmetic.coinPrice)) {
            requestReview()
            onCompleted(false)
            return
        }
        if (!startOperation(ActiveStoreOperation.PurchaseCosmetic(cosmetic.id))) return
        viewModelScope.launch {
            val selectedPet: PetType = selectedPetProvider()
            val petId: String = selectedPet.name.lowercase()
            val result: CoinSpendResult = runCatching {
                dataSource.purchaseCosmetic(petId, cosmetic.id, CoinQuote(quote.balance, cosmetic.coinPrice))
            }.getOrElse { CoinSpendResult.Failure(it.message ?: "Purchase failed") }
            val isOwned: Boolean = result == CoinSpendResult.Purchased ||
                result == CoinSpendResult.AlreadyOwned
            var equipFailure: Throwable? = null
            if (isOwned) {
                runCatching {
                    dataSource.setEquippedCosmetic(petId, cosmetic.id, true)
                    petRefreshRequester()
                }.onFailure { equipFailure = it }
            }
            completeCoinSpend(result, cosmetic.displayName)
            if (equipFailure != null) mutableUiState.update { state ->
                state.copy(notice = StoreNotice(StoreNoticeType.EQUIP_AFTER_PURCHASE_FAILED))
            }
            onCompleted(isOwned && equipFailure == null)
        }
    }

    fun equipCosmetic(cosmetic: Cosmetic, onCompleted: () -> Unit = {}) {
        updateEquippedCosmetic(cosmetic.id, true, onCompleted)
    }

    fun unequipCosmetic(cosmetic: Cosmetic) {
        updateEquippedCosmetic(cosmetic.id, false)
    }

    private fun updateEquippedCosmetic(cosmeticId: String, equipped: Boolean, onCompleted: () -> Unit = {}) {
        if (!startOperation(ActiveStoreOperation.EquipCosmetic(cosmeticId))) return
        viewModelScope.launch {
            val selectedPet: PetType = selectedPetProvider()
            runCatching {
                dataSource.setEquippedCosmetic(selectedPet.name.lowercase(), cosmeticId, equipped)
                petRefreshRequester()
                refreshAfterOperation(selectedPet)
            }.onFailure { error ->
                mutableUiState.update { state ->
                    state.copy(
                        activeOperation = null,
                        notice = StoreNotice(StoreNoticeType.STORE_FAILURE, error.message),
                    )
                }
            }
            onCompleted()
        }
    }

    fun loadCoinCatalog(isForced: Boolean = false) {
        val currentState: CoinCatalogState = mutableUiState.value.coinCatalogState
        if (!isForced && currentState != CoinCatalogState.NotRequested) {
            return
        }
        coinCatalogJob?.cancel()
        coinCatalogJob = viewModelScope.launch {
            mutableUiState.update { it.copy(coinCatalogState = CoinCatalogState.Loading) }
            val productIds: List<String> = com.pixelpals.app.data.catalog.CoinProduct.CATALOG
                .map { it.productId }
            val result: ProductCatalogResult = try {
                billing.prefetch(productIds)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ProductCatalogResult.Unavailable("")
            }
            mutableUiState.update { state ->
                state.copy(
                    coinCatalogState = when (result) {
                        is ProductCatalogResult.Available -> CoinCatalogState.Available(
                            prices = result.prices,
                            missingProductIds = result.missingProductIds,
                        )
                        is ProductCatalogResult.Unavailable -> CoinCatalogState.Unavailable(result.reason)
                        is ProductCatalogResult.Failure -> CoinCatalogState.Unavailable(result.reason)
                    },
                )
            }
        }
    }

    fun beginCoinPurchase(productId: String): Boolean {
        val state = uiState.value
        if (productId in state.pendingPackIds || state.isInitialLoading || state.isRefreshing) return false
        return startOperation(ActiveStoreOperation.PurchaseCoins(productId))
    }

    /** The callback owns only the retained model. It must not depend on the launching Fragment. */
    internal fun checkout(activity: android.app.Activity, productId: String, price: String) {
        if (uiState.value.priceFor(productId) != price || !beginCoinPurchase(productId)) return
        val request = uiState.value.activeOperation
        val delivered = java.util.concurrent.atomic.AtomicBoolean()
        val finish: (PurchaseResult) -> Unit = { result ->
            viewModelScope.launch {
                if (uiState.value.activeOperation === request && delivered.compareAndSet(false, true)) {
                    handleCoinPurchase(result)
                    if (result == PurchaseResult.Success) {
                        AppServices.analytics(getApplication<Application>()).track("coins_purchased", mapOf("product_id" to productId))
                    }
                }
            }
        }
        try {
            billing.launchPurchase(activity, productId, finish)
        } catch (_: Exception) {
            finish(PurchaseResult.Unavailable)
        }
    }

    /**
     * Reconcilia compras al entrar en la Tienda. La primera llamada siempre se
     * ejecuta; las siguientes se limitan por [reconcileThrottleMs] para no
     * consultar Play en cada cambio de pestaña o reanudación, reintentando
     * compras PENDING/liquidadas en el siguiente primer plano tras el throttle.
     */
    fun reconcilePurchasesIfDue() {
        if (mutableUiState.value.activeOperation != null) return
        val now: Long = nowMillis()
        val lastAttempt: Long? = lastReconcileAttemptAt
        if (lastAttempt != null && now - lastAttempt < reconcileThrottleMs) return
        lastReconcileAttemptAt = now
        restorePurchases(manual = false)
    }

    /** Alias histórico: la primera llamada de [reconcilePurchasesIfDue] siempre concilia. */
    fun reconcilePurchasesOnce() = reconcilePurchasesIfDue()

    fun restorePurchases(manual: Boolean = true) {
        val previous = uiState.value.pendingPackIds
        if (!startOperation(ActiveStoreOperation.RestorePurchases)) return
        // A catalog load started before reconciliation must not clear its operation lock.
        beginRefresh()
        mutableUiState.update { it.copy(isRefreshing = false) }
        viewModelScope.launch {
            val result: RestoreResult = try {
                billing.reconcilePurchases()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                RestoreResult.Failure("")
            }
            val unresolved = when (result) {
                is RestoreResult.Failure, RestoreResult.Unavailable -> previous + pendingPacks()
                RestoreResult.Pending -> pendingPacks().ifEmpty { previous }
                else -> pendingPacks()
            }
            mutableUiState.update { it.copy(pendingPackIds = unresolved) }
            refreshAfterOperation(selectedPetProvider())
            // Preserve a catalog error if refreshing local ownership failed.
            if (mutableUiState.value.notice != null) return@launch
            val notice: StoreNotice? = when (result) {
                is RestoreResult.Restored -> if (manual || previous.isNotEmpty())
                    StoreNotice(StoreNoticeType.RESTORE_SUCCEEDED, count = result.count) else null
                RestoreResult.NothingToRestore -> when {
                    previous.isNotEmpty() -> StoreNotice(StoreNoticeType.PAYMENT_CHECKED)
                    manual -> StoreNotice(StoreNoticeType.NOTHING_TO_RESTORE)
                    else -> null
                }
                RestoreResult.Pending -> StoreNotice(StoreNoticeType.PURCHASE_PENDING)
                RestoreResult.Unavailable -> if (manual || unresolved.isNotEmpty()) StoreNotice(StoreNoticeType.RESTORE_FAILED) else null
                is RestoreResult.Failure -> StoreNotice(StoreNoticeType.RESTORE_FAILED)
            }
            mutableUiState.update { it.copy(notice = notice) }
        }
    }

    fun handleCoinPurchase(result: PurchaseResult) {
        val active = uiState.value.activeOperation as? ActiveStoreOperation.PurchaseCoins ?: return
        if (result == PurchaseResult.Success) {
            viewModelScope.launch {
                refreshAfterOperation(selectedPetProvider())
                if (uiState.value.notice == null) mutableUiState.update { it.copy(confirmedPackId = active.id) }
            }
            return
        }
        val noticeType: StoreNoticeType = when (result) {
            PurchaseResult.Cancelled -> StoreNoticeType.PURCHASE_CANCELLED
            PurchaseResult.Pending -> StoreNoticeType.PURCHASE_PENDING
            PurchaseResult.Unavailable -> StoreNoticeType.BILLING_UNAVAILABLE
            is PurchaseResult.Failure -> StoreNoticeType.PURCHASE_FAILED
            PurchaseResult.Success -> return
        }
        mutableUiState.update { state ->
            state.copy(
                activeOperation = null,
                pendingPackIds = if (result == PurchaseResult.Pending) state.pendingPackIds + active.id else state.pendingPackIds,
                notice = StoreNotice(
                    noticeType,
                    (result as? PurchaseResult.Failure)?.reason,
                ),
            )
        }
        if (result == PurchaseResult.Pending) {
            // El watchdog puede informar Pending cuando Play ya acreditó la
            // compra; refrescamos el saldo sin borrar el aviso de "en proceso".
            refreshWallet()
        } else drainQueuedRefresh()
    }

    override fun onCleared() {
        billing.setLatePurchaseListener(null)
        super.onCleared()
    }

    /**
     * Compra tardía (PENDING que se completa o actualización fuera de la
     * petición): refresca el saldo o actualiza el aviso sin volver a invocar el
     * callback de compra ni liberar una operación ajena en curso.
     */
    private fun handleLatePurchaseResult(result: PurchaseResult) {
        viewModelScope.launch {
            if (result == PurchaseResult.Success || result == PurchaseResult.Pending) {
                val known = pendingPacks()
                mutableUiState.update { state ->
                    state.copy(pendingPackIds = if (result == PurchaseResult.Pending) state.pendingPackIds + known else known)
                }
            }
            val hasActiveOperation: Boolean = mutableUiState.value.activeOperation != null
            if (hasActiveOperation) refreshQueued = true
            when (result) {
                PurchaseResult.Success -> {
                    if (hasActiveOperation) {
                        // La operación en curso publicará su propio snapshot.
                        mutableUiState.update { state ->
                            if (state.notice?.type == StoreNoticeType.PURCHASE_PENDING) {
                                state.copy(notice = null)
                            } else {
                                state
                            }
                        }
                    } else {
                        refresh(preserveNotice = uiState.value.pendingPackIds.isNotEmpty())
                    }
                }
                PurchaseResult.Pending -> if (!hasActiveOperation) {
                    mutableUiState.update { state ->
                        state.copy(notice = StoreNotice(StoreNoticeType.PURCHASE_PENDING))
                    }
                    refreshWallet()
                }
                PurchaseResult.Cancelled -> if (!hasActiveOperation) {
                    mutableUiState.update { state ->
                        state.copy(notice = StoreNotice(StoreNoticeType.PURCHASE_CANCELLED))
                    }
                }
                PurchaseResult.Unavailable -> if (!hasActiveOperation) {
                    mutableUiState.update { state ->
                        state.copy(notice = StoreNotice(StoreNoticeType.BILLING_UNAVAILABLE))
                    }
                }
                is PurchaseResult.Failure -> if (!hasActiveOperation) {
                    val failure: PurchaseResult.Failure = result
                    mutableUiState.update { state ->
                        state.copy(
                            notice = StoreNotice(StoreNoticeType.PURCHASE_FAILED, failure.reason),
                        )
                    }
                }
            }
        }
    }

    fun clearNotice() {
        mutableUiState.update { it.copy(notice = null) }
    }

    fun reportFailure(detail: String?) {
        mutableUiState.update { state ->
            state.copy(notice = StoreNotice(StoreNoticeType.STORE_FAILURE, detail))
        }
    }

    private fun startOperation(operation: ActiveStoreOperation): Boolean {
        val state = mutableUiState.value
        if (state.activeOperation != null || state.savingReward) return false
        return mutableUiState.compareAndSet(state, state.copy(activeOperation = operation, notice = null, confirmedPackId = null))
    }

    private suspend fun completeCoinSpend(result: CoinSpendResult, title: String? = null) {
        when (result) {
            CoinSpendResult.Purchased,
            CoinSpendResult.AlreadyOwned -> {
                refreshAfterOperation(selectedPetProvider())
                if (title != null && result == CoinSpendResult.Purchased && uiState.value.notice == null) {
                    mutableUiState.update { it.copy(notice = StoreNotice(StoreNoticeType.ITEM_BOUGHT, title)) }
                }
            }
            CoinSpendResult.QuoteChanged, CoinSpendResult.InsufficientFunds -> {
                val type = if (result == CoinSpendResult.QuoteChanged) StoreNoticeType.RECHECK_ITEM
                    else StoreNoticeType.INSUFFICIENT_COINS
                mutableUiState.update { it.copy(notice = StoreNotice(type)) }
                refreshAfterOperation(selectedPetProvider(), preserveNotice = true)
            }
            is CoinSpendResult.Failure -> mutableUiState.update { state ->
                state.copy(
                    activeOperation = null,
                    notice = StoreNotice(StoreNoticeType.STORE_FAILURE, result.reason),
                )
            }
        }
        drainQueuedRefresh()
    }

    private suspend fun refreshAfterOperation(
        selectedPet: PetType,
        preserveNotice: Boolean = false,
    ) {
        val generation: Long = beginRefresh()
        mutableUiState.update { it.copy(isRefreshing = true) }
        publishSnapshot(selectedPet, generation, preserveNotice = preserveNotice)
        drainQueuedRefresh()
    }

    private fun drainQueuedRefresh() {
        if (!refreshQueued || uiState.value.activeOperation != null) return
        refreshQueued = false
        refreshWallet()
    }

    private fun beginRefresh(): Long {
        refreshGeneration += 1
        refreshJob?.cancel()
        return refreshGeneration
    }

    private suspend fun publishSnapshot(
        selectedPet: PetType,
        generation: Long,
        preserveNotice: Boolean = false,
        clearActiveOperation: Boolean = true,
    ) {
        runCatching { loadSnapshot(selectedPet) }
            .onSuccess { snapshot ->
                if (generation != refreshGeneration) return@onSuccess
                lastSnapshotAt = nowMillis()
                mutableUiState.update { state ->
                    state.copy(
                        selectedPet = snapshot.selectedPet,
                        balance = snapshot.balance,
                        hasLoadedBalance = true,
                        lockedPremiumPets = snapshot.lockedPremiumPets,
                        cosmetics = snapshot.cosmetics,
                        ownedCosmeticIds = snapshot.ownedCosmeticIds,
                        ownedDecorations = snapshot.ownedDecorations,
                        equipment = snapshot.equipment,
                        lookOwned = snapshot.lookOwned,
                        lookEquipped = snapshot.lookOwned && PetLook.forPet(snapshot.selectedPet)?.equipped() == true,
                        isInitialLoading = false,
                        isRefreshing = false,
                        activeOperation = if (clearActiveOperation) null else state.activeOperation,
                        notice = if (preserveNotice) state.notice else null,
                    )
                }
            }
            .onFailure { error ->
                if (generation != refreshGeneration) return@onFailure
                mutableUiState.update { state ->
                    state.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        activeOperation = if (clearActiveOperation) null else state.activeOperation,
                        notice = StoreNotice(StoreNoticeType.STORE_FAILURE, error.message),
                    )
                }
            }
    }

    private suspend fun loadSnapshot(selectedPet: PetType): StoreSnapshot {
        val catalog = dataSource.getCatalog(selectedPet)
        val cosmetics: List<Cosmetic> = dataSource.getCosmetics()
        val ownedCosmeticIds: Set<String> = cosmetics
            .mapNotNullTo(linkedSetOf()) { it.productId.takeIf(catalog.ownedProductIds::contains) }
        return StoreSnapshot(
            selectedPet = selectedPet,
            lockedPremiumPets = StoreCatalogPolicy.lockedPremium(catalog.pets),
            cosmetics = cosmetics,
            balance = dataSource.getBalance(),
            ownedDecorations = dataSource.getOwnedDecorations(),
            ownedCosmeticIds = ownedCosmeticIds,
            lookOwned = PetLook.forPet(selectedPet)?.let { it.product in catalog.ownedProductIds } == true,
            equipment = dataSource.getCosmeticEquipment(selectedPet.name.lowercase()),
        )
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            StoreViewModel(application) as T
    }

    companion object {
        private const val DEFAULT_REFRESH_AGE_MS: Long = 2_000L
        private const val DEFAULT_RECONCILE_THROTTLE_MS: Long = 30_000L
    }
}
