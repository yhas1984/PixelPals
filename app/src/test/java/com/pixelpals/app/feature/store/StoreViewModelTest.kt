package com.pixelpals.app.feature.store

import android.app.Activity
import android.app.Application
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.PetCatalogItem
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.store.billing.BillingRepository
import com.pixelpals.app.feature.store.billing.ProductCatalogResult
import com.pixelpals.app.feature.store.billing.PurchaseResult
import com.pixelpals.app.feature.store.billing.RestoreResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var application: Application

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        application = Application()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun coinCatalogIsCachedUntilExplicitRetry() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource()
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(dataSource, billing)
        advanceUntilIdle()

        viewModel.loadCoinCatalog()
        viewModel.loadCoinCatalog()
        advanceUntilIdle()
        viewModel.loadCoinCatalog()
        advanceUntilIdle()

        assertEquals(1, billing.prefetchCalls)
        assertTrue(viewModel.uiState.value.coinCatalogState is CoinCatalogState.Available)

        viewModel.loadCoinCatalog(isForced = true)
        advanceUntilIdle()
        assertEquals(2, billing.prefetchCalls)
    }

    @Test
    fun restorationBlocksDuplicateRequestsAndCanRetryAfterFailure() = runTest(dispatcher) {
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(FakeStoreDataSource(), billing)
        advanceUntilIdle()
        billing.restoreResult = RestoreResult.Failure("internal billing detail")
        viewModel.restorePurchases()
        viewModel.restorePurchases()
        assertTrue(!viewModel.beginCoinPurchase("coins"))
        runCurrent()
        assertEquals(ActiveStoreOperation.RestorePurchases, viewModel.uiState.value.activeOperation)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(1, billing.restoreCalls)
        assertEquals(StoreNoticeType.RESTORE_FAILED, viewModel.uiState.value.notice?.type)
        assertNull(viewModel.uiState.value.notice?.detail)
        assertNull(viewModel.uiState.value.activeOperation)
        billing.restoreResult = RestoreResult.Restored(2)
        viewModel.restorePurchases()
        advanceUntilIdle()
        assertEquals(2, billing.restoreCalls)
        assertEquals(StoreNoticeType.RESTORE_SUCCEEDED, viewModel.uiState.value.notice?.type)
        assertEquals(2, viewModel.uiState.value.notice?.count)
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test
    fun automaticReconciliationIsThrottledAndRunsAgainAfterTheInterval() = runTest(dispatcher) {
        var now: Long = 10_000L
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(FakeStoreDataSource(), billing, nowMillis = { now })
        advanceUntilIdle()

        viewModel.reconcilePurchasesOnce()
        advanceUntilIdle()
        viewModel.reconcilePurchasesIfDue()
        advanceUntilIdle()
        assertEquals(1, billing.restoreCalls)
        assertNull(viewModel.uiState.value.notice)
        assertTrue(!viewModel.uiState.value.isInitialLoading)

        now += 31_000L
        viewModel.reconcilePurchasesIfDue()
        advanceUntilIdle()
        assertEquals(2, billing.restoreCalls)

        viewModel.restorePurchases()
        advanceUntilIdle()
        assertEquals(3, billing.restoreCalls)
        assertEquals(StoreNoticeType.NOTHING_TO_RESTORE, viewModel.uiState.value.notice?.type)
    }

    @Test
    fun pendingReconciliationReportsInProcessAndIsClearedWhenItResolves() = runTest(dispatcher) {
        var now: Long = 10_000L
        val billing = FakeBillingRepository(restoreResult = RestoreResult.Pending)
        val viewModel = createViewModel(FakeStoreDataSource(), billing, nowMillis = { now })
        advanceUntilIdle()

        viewModel.reconcilePurchasesIfDue()
        advanceUntilIdle()
        assertEquals(1, billing.restoreCalls)
        assertEquals(StoreNoticeType.PURCHASE_PENDING, viewModel.uiState.value.notice?.type)
        assertNull(viewModel.uiState.value.activeOperation)

        billing.restoreResult = RestoreResult.Restored(1)
        now += 31_000L
        viewModel.reconcilePurchasesIfDue()
        advanceUntilIdle()
        assertEquals(2, billing.restoreCalls)
        assertNull(viewModel.uiState.value.notice)
    }

    @Test
    fun refreshIfStaleRefreshesBalanceEvenWhileANoticeIsVisible() = runTest(dispatcher) {
        var now: Long = 10_000L
        val dataSource = FakeStoreDataSource(balance = 100)
        val viewModel = createViewModel(dataSource, FakeBillingRepository(), nowMillis = { now })
        advanceUntilIdle()

        assertTrue(viewModel.beginCoinPurchase("coins_small"))
        viewModel.handleCoinPurchase(PurchaseResult.Cancelled)
        advanceUntilIdle()
        assertEquals(StoreNoticeType.PURCHASE_CANCELLED, viewModel.uiState.value.notice?.type)

        dataSource.balance = 158
        now += 5_000L
        viewModel.refreshIfStale()
        advanceUntilIdle()

        assertEquals(158, viewModel.uiState.value.balance)
        assertEquals(StoreNoticeType.PURCHASE_CANCELLED, viewModel.uiState.value.notice?.type)
    }

    @Test
    fun pendingPurchaseRefreshesBalanceWithoutClearingThePendingNotice() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource(balance = 100)
        val viewModel = createViewModel(dataSource, FakeBillingRepository())
        advanceUntilIdle()

        assertTrue(viewModel.beginCoinPurchase("coins_small"))
        dataSource.balance = 200
        viewModel.handleCoinPurchase(PurchaseResult.Pending)
        advanceUntilIdle()

        assertEquals(StoreNoticeType.PURCHASE_PENDING, viewModel.uiState.value.notice?.type)
        assertEquals(200, viewModel.uiState.value.balance)
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test
    fun latePurchaseSuccessRefreshesBalanceAndClearsThePendingNotice() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource(balance = 100)
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(dataSource, billing)
        advanceUntilIdle()

        assertTrue(viewModel.beginCoinPurchase("coins_small"))
        viewModel.handleCoinPurchase(PurchaseResult.Pending)
        advanceUntilIdle()
        dataSource.balance = 200

        billing.emitLate(PurchaseResult.Success)
        advanceUntilIdle()

        assertEquals(200, viewModel.uiState.value.balance)
        assertNull(viewModel.uiState.value.notice)
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test
    fun latePurchaseDoesNotReleaseAnotherActiveOperation() = runTest(dispatcher) {
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(FakeStoreDataSource(), billing)
        advanceUntilIdle()

        assertTrue(viewModel.beginCoinPurchase("coins_small"))
        billing.emitLate(PurchaseResult.Success)
        advanceUntilIdle()

        assertEquals(
            ActiveStoreOperation.PurchaseCoins("coins_small"),
            viewModel.uiState.value.activeOperation,
        )
    }

    @Test
    fun latePendingPurchasePublishesPendingNoticeAndRefreshesBalance() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource(balance = 100)
        val billing = FakeBillingRepository()
        val viewModel = createViewModel(dataSource, billing)
        advanceUntilIdle()

        assertTrue(viewModel.beginCoinPurchase("coins_small"))
        viewModel.handleCoinPurchase(PurchaseResult.Cancelled)
        advanceUntilIdle()
        dataSource.balance = 120

        billing.emitLate(PurchaseResult.Pending)
        advanceUntilIdle()

        assertEquals(StoreNoticeType.PURCHASE_PENDING, viewModel.uiState.value.notice?.type)
        assertEquals(120, viewModel.uiState.value.balance)
    }

    @Test
    fun unavailableCoinCatalogDoesNotRepeatUntilExplicitRetry() = runTest(dispatcher) {
        val billing = FakeBillingRepository(
            catalogResult = ProductCatalogResult.Unavailable("Play unavailable"),
        )
        val viewModel = createViewModel(FakeStoreDataSource(), billing)
        advanceUntilIdle()

        viewModel.loadCoinCatalog()
        advanceUntilIdle()
        viewModel.loadCoinCatalog()
        advanceUntilIdle()

        assertEquals(1, billing.prefetchCalls)
        assertTrue(viewModel.uiState.value.coinCatalogState is CoinCatalogState.Unavailable)

        viewModel.loadCoinCatalog(isForced = true)
        advanceUntilIdle()
        assertEquals(2, billing.prefetchCalls)
    }

    @Test
    fun cosmeticPurchaseFailureWhileEquippingReleasesOperationForRetry() = runTest(dispatcher) {
        val dataSource = CosmeticFailureDataSource()
        val cosmetic = dataSource.cosmetic
        val viewModel = createViewModel(dataSource, FakeBillingRepository())
        advanceUntilIdle()

        var completed = true
        viewModel.purchaseCosmetic(cosmetic) { completed = it }
        advanceUntilIdle()

        assertTrue(!completed)
        assertEquals(null, viewModel.uiState.value.activeOperation)
        assertEquals(StoreNoticeType.EQUIP_AFTER_PURCHASE_FAILED, viewModel.uiState.value.notice?.type)
        assertTrue(dataSource.owned)
        assertEquals(90, dataSource.balance)
        viewModel.equipCosmetic(cosmetic)
        advanceUntilIdle()
        assertEquals(cosmetic.id, dataSource.equipped)
        viewModel.unequipCosmetic()
        advanceUntilIdle()
        assertNull(dataSource.equipped)
        assertNull(viewModel.uiState.value.equippedCosmeticId)
        assertTrue(cosmetic.productId in viewModel.uiState.value.ownedCosmeticIds)
        viewModel.equipCosmetic(cosmetic)
        advanceUntilIdle()
        assertEquals(cosmetic.id, viewModel.uiState.value.equippedCosmeticId)
        assertEquals(1, dataSource.purchaseCalls)
        assertEquals(90, dataSource.balance)
        assertEquals(null, viewModel.uiState.value.activeOperation)
    }

    @Test
    fun partialCoinCatalogPreservesMissingProductIds() = runTest(dispatcher) {
        val result: ProductCatalogResult = ProductCatalogResult.Available(
            prices = mapOf("coins_small" to "\$0.99"),
            missingProductIds = setOf("coins_medium"),
        )
        val viewModel = createViewModel(
            dataSource = FakeStoreDataSource(),
            billing = FakeBillingRepository(catalogResult = result),
        )
        advanceUntilIdle()

        viewModel.loadCoinCatalog()
        advanceUntilIdle()

        val state: CoinCatalogState.Available =
            viewModel.uiState.value.coinCatalogState as CoinCatalogState.Available
        assertEquals(setOf("coins_medium"), state.missingProductIds)
        assertEquals("\$0.99", state.prices["coins_small"])
    }

    @Test
    fun simultaneousUnlockRequestsDeductOnlyOnceAndPublishFinalSnapshot() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource(balance = 1_000)
        val viewModel = createViewModel(dataSource, FakeBillingRepository())
        advanceUntilIdle()
        val item: PetCatalogItem = requireNotNull(viewModel.uiState.value.lockedPremiumPets.firstOrNull())

        viewModel.unlockPremiumPet(item)
        viewModel.unlockPremiumPet(item)
        advanceUntilIdle()

        assertEquals(1, dataSource.petPurchaseCalls)
        assertEquals(550, viewModel.uiState.value.balance)
        assertTrue(viewModel.uiState.value.lockedPremiumPets.isEmpty())
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test
    fun insufficientBalanceDoesNotMutateCatalogOrBalance() = runTest(dispatcher) {
        val dataSource = FakeStoreDataSource(balance = 100)
        val viewModel = createViewModel(dataSource, FakeBillingRepository())
        advanceUntilIdle()
        val item: PetCatalogItem = viewModel.uiState.value.lockedPremiumPets.first()

        viewModel.unlockPremiumPet(item)
        advanceUntilIdle()

        assertEquals(100, viewModel.uiState.value.balance)
        assertEquals(1, viewModel.uiState.value.lockedPremiumPets.size)
        assertEquals(StoreNoticeType.INSUFFICIENT_COINS, viewModel.uiState.value.notice?.type)
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test
    fun newerRefreshDiscardsTheOlderPetSnapshot() = runTest(dispatcher) {
        var selectedPet: PetType = PetType.CORGI
        val dataSource = FakeStoreDataSource(slowCatalogPet = PetType.CORGI)
        val viewModel = createViewModel(
            dataSource = dataSource,
            billing = FakeBillingRepository(),
            selectedPetProvider = { selectedPet },
        )
        runCurrent()

        selectedPet = PetType.TELA
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(PetType.TELA, viewModel.uiState.value.selectedPet)
        assertTrue(!viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun billingOutcomesPublishDistinctNoticesAndSuccessUnlocksTheOperation() = runTest(dispatcher) {
        val viewModel = createViewModel(FakeStoreDataSource(), FakeBillingRepository())
        advanceUntilIdle()
        val outcomes = listOf(
            PurchaseResult.Cancelled to StoreNoticeType.PURCHASE_CANCELLED,
            PurchaseResult.Pending to StoreNoticeType.PURCHASE_PENDING,
            PurchaseResult.Unavailable to StoreNoticeType.BILLING_UNAVAILABLE,
            PurchaseResult.Failure("declined") to StoreNoticeType.PURCHASE_FAILED,
        )

        outcomes.forEachIndexed { index, (result, noticeType) ->
            assertTrue(viewModel.beginCoinPurchase("pack_$index"))
            viewModel.handleCoinPurchase(result)
            assertEquals(noticeType, viewModel.uiState.value.notice?.type)
            assertNull(viewModel.uiState.value.activeOperation)
        }

        assertTrue(viewModel.beginCoinPurchase("pack_success"))
        viewModel.handleCoinPurchase(PurchaseResult.Success)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.notice)
        assertNull(viewModel.uiState.value.activeOperation)
    }

    @Test fun wardrobeIgnoresDoubleTapStaleConfirmationAndWrongSpecies() = runTest(dispatcher) {
        val source = FakeStoreDataSource(balance = 200)
        var pet = PetType.CORGI
        val model = createViewModel(source, FakeBillingRepository(), selectedPetProvider = { pet })
        advanceUntilIdle()
        model.changeLook(PetLook.EXPLORER, CosmeticAction.EQUIP)
        pet = PetType.GINGER
        model.changeLook(PetLook.EXPLORER, CosmeticAction.BUY)
        assertNull(model.uiState.value.activeOperation)
        pet = PetType.CORGI
        model.changeLook(PetLook.EXPLORER, CosmeticAction.BUY)
        model.changeLook(PetLook.EXPLORER, CosmeticAction.BUY)
        advanceUntilIdle()
        assertEquals(1, source.lookRequests)
        assertTrue(model.uiState.value.lookOwned)
        assertEquals(0, model.uiState.value.balance)
        model.changeLook(PetLook.EXPLORER, CosmeticAction.BUY)
        advanceUntilIdle()
        assertEquals(1, source.lookRequests)
    }

    @Test fun coquetteBelongsOnlyToGingerWhenChangingPets() = runTest(dispatcher) {
        val source = FakeStoreDataSource(balance = 237)
        var pet = PetType.GINGER
        val model = createViewModel(source, FakeBillingRepository(), selectedPetProvider = { pet })
        advanceUntilIdle()
        model.changeLook(PetLook.EXPLORER, CosmeticAction.BUY)
        assertNull(model.uiState.value.activeOperation)
        model.changeLook(PetLook.COQUETTE, CosmeticAction.BUY)
        assertEquals(PetLook.COQUETTE.product, model.uiState.value.activeOperation?.id)
        model.changeLook(PetLook.COQUETTE, CosmeticAction.BUY)
        advanceUntilIdle()
        assertTrue(model.uiState.value.lookOwned)
        assertEquals(37, model.uiState.value.balance)
        pet = PetType.CORGI
        model.refreshIfPetChanged()
        advanceUntilIdle()
        assertFalse(model.uiState.value.lookOwned)
        model.changeLook(PetLook.COQUETTE, CosmeticAction.BUY)
        advanceUntilIdle()
        assertEquals(1, source.lookRequests)
    }

    @Test fun astralCosts250AndCannotBeConfirmedForAnotherPet() = runTest(dispatcher) {
        val source = FakeStoreDataSource(balance = 250)
        var pet = PetType.LUMI
        val model = createViewModel(source, FakeBillingRepository(), selectedPetProvider = { pet })
        advanceUntilIdle()
        pet = PetType.GINGER
        model.changeLook(PetLook.ASTRAL, CosmeticAction.BUY)
        assertNull(model.uiState.value.activeOperation)
        pet = PetType.LUMI
        repeat(2) { model.changeLook(PetLook.ASTRAL, CosmeticAction.BUY) }
        assertEquals("look_lumi_guardian_astral", model.uiState.value.activeOperation?.id)
        advanceUntilIdle()
        assertTrue(model.uiState.value.lookOwned)
        assertFalse(model.uiState.value.lookEquipped)
        assertEquals(0, model.uiState.value.balance)
        assertEquals(1, source.lookRequests)
    }

    @Test fun ninjaCosts250AndCannotBeConfirmedForAnotherPet() = runTest(dispatcher) {
        val source = FakeStoreDataSource(balance = 250)
        var pet = PetType.MOKI
        val model = createViewModel(source, FakeBillingRepository(), selectedPetProvider = { pet })
        advanceUntilIdle()
        pet = PetType.GINGER
        model.changeLook(PetLook.NINJA, CosmeticAction.BUY)
        assertNull(model.uiState.value.activeOperation)
        pet = PetType.MOKI
        repeat(2) { model.changeLook(PetLook.NINJA, CosmeticAction.BUY) }
        assertEquals("look_moki_ninja_bambu", model.uiState.value.activeOperation?.id)
        advanceUntilIdle()
        assertTrue(model.uiState.value.lookOwned)
        assertFalse(model.uiState.value.lookEquipped)
        assertEquals(0, model.uiState.value.balance)
        assertEquals(1, source.lookRequests)
    }

    @Test fun gardenerCosts250AndCannotBeConfirmedForAnotherPet() = runTest(dispatcher) {
        val source = FakeStoreDataSource(balance = 250)
        var pet = PetType.TARO
        val model = createViewModel(source, FakeBillingRepository(), selectedPetProvider = { pet })
        advanceUntilIdle()
        pet = PetType.GINGER
        model.changeLook(PetLook.GARDENER, CosmeticAction.BUY)
        assertNull(model.uiState.value.activeOperation)
        pet = PetType.TARO
        repeat(2) { model.changeLook(PetLook.GARDENER, CosmeticAction.BUY) }
        assertEquals("look_taro_jardinero", model.uiState.value.activeOperation?.id)
        advanceUntilIdle()
        assertTrue(model.uiState.value.lookOwned)
        assertFalse(model.uiState.value.lookEquipped)
        assertEquals(0, model.uiState.value.balance)
        assertEquals(1, source.lookRequests)
    }

    private fun createViewModel(
        dataSource: StoreDataSource,
        billing: BillingRepository,
        selectedPetProvider: () -> PetType = { PetType.CORGI },
        nowMillis: () -> Long = { 10_000L },
    ): StoreViewModel = StoreViewModel(
        application = application,
        dataSource = dataSource,
        billing = billing,
        selectedPetProvider = selectedPetProvider,
        petRefreshRequester = {},
        nowMillis = nowMillis,
    )

    private class FakeBillingRepository(
        private val catalogResult: ProductCatalogResult? = null,
        var restoreResult: RestoreResult = RestoreResult.NothingToRestore,
    ) : BillingRepository {
        var prefetchCalls: Int = 0
        var restoreCalls: Int = 0
        private var lateListener: ((PurchaseResult) -> Unit)? = null

        fun emitLate(result: PurchaseResult) {
            lateListener?.invoke(result)
        }

        override suspend fun prefetch(productIds: List<String>): ProductCatalogResult {
            prefetchCalls += 1
            return catalogResult
                ?: ProductCatalogResult.Available(productIds.associateWith { "\$1.99" })
        }

        override fun launchPurchase(
            activity: Activity,
            productId: String,
            onFinished: (PurchaseResult) -> Unit,
        ) {
            onFinished(PurchaseResult.Success)
        }

        override suspend fun reconcilePurchases(): RestoreResult {
            restoreCalls++
            delay(100)
            return restoreResult
        }

        override fun setLatePurchaseListener(listener: ((PurchaseResult) -> Unit)?) {
            lateListener = listener
        }
    }

    private class FakeStoreDataSource(
        var balance: Int = 1_000,
        private val slowCatalogPet: PetType? = null,
    ) : StoreDataSource {
        private var isPetOwned: Boolean = false
        var petPurchaseCalls: Int = 0
        private val item: PetCatalogItem = PetCatalogItem(
            id = "taro",
            displayName = "Taro",
            description = "Test pet",
            previewResId = 0,
            petType = PetType.TARO,
            productId = "pet_taro_premium",
            isPremium = true,
            state = CatalogItemState.LOCKED,
            coinPrice = 450,
        )

        override suspend fun getCatalog(selectedPet: PetType): List<PetCatalogItem> {
            if (selectedPet == slowCatalogPet) delay(1_000)
            return if (isPetOwned) {
                listOf(item.copy(state = CatalogItemState.OWNED))
            } else {
                listOf(item)
            }
        }

        override suspend fun getBalance(): Int = balance

        override fun getCosmetics(): List<Cosmetic> = emptyList()

        private val ownedLooks = mutableSetOf<String>()
        var lookRequests = 0
        override suspend fun isCosmeticOwned(productId: String): Boolean =
            productId in ownedLooks

        override fun getEquippedCosmetic(petId: String): String? = null

        override suspend fun setEquippedCosmetic(petId: String, cosmeticId: String?) = Unit

        override suspend fun changeLook(pet: PetType, action: CosmeticAction): CoinSpendResult {
            lookRequests++
            delay(100)
            val look = requireNotNull(PetLook.forPet(pet))
            ownedLooks.add(look.product)
            balance -= look.price
            return CoinSpendResult.Purchased
        }
        override suspend fun purchasePet(petType: PetType): CoinSpendResult {
            petPurchaseCalls += 1
            delay(100)
            if (isPetOwned) return CoinSpendResult.AlreadyOwned
            if (balance < 450) return CoinSpendResult.InsufficientFunds
            balance -= 450
            isPetOwned = true
            return CoinSpendResult.Purchased
        }

        override suspend fun purchaseCosmetic(
            petId: String,
            cosmeticId: String,
        ): CoinSpendResult = CoinSpendResult.Failure("Not used")
    }

    private class CosmeticFailureDataSource : StoreDataSource {
        val cosmetic = Cosmetic("test_cosmetic", "Test", "", "test_product",
            com.pixelpals.app.data.catalog.CosmeticEffect.AuraEffect("✨", 1, 1f, 1.0f, .2f), 10)
        var equipped: String? = null
        var owned = false
        var balance = 100
        var purchaseCalls = 0
        private var failEquip = true
        override suspend fun getCatalog(selectedPet: PetType) = emptyList<PetCatalogItem>()
        override suspend fun getBalance() = balance
        override fun getCosmetics() = listOf(cosmetic)
        override suspend fun isCosmeticOwned(productId: String) = owned
        override fun getEquippedCosmetic(petId: String) = equipped
        override suspend fun setEquippedCosmetic(petId: String, cosmeticId: String?) {
            if (failEquip) { failEquip = false; error("equip failed") }
            equipped = cosmeticId
        }
        override suspend fun changeLook(pet: PetType, action: CosmeticAction) = CoinSpendResult.Failure("unused")
        override suspend fun purchasePet(petType: PetType) = CoinSpendResult.Failure("unused")
        override suspend fun purchaseCosmetic(petId: String, cosmeticId: String): CoinSpendResult {
            purchaseCalls++
            if (owned) return CoinSpendResult.AlreadyOwned
            balance -= 10
            owned = true
            return CoinSpendResult.Purchased
        }
    }
}
