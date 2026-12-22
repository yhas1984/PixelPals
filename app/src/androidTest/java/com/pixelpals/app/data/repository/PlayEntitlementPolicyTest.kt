package com.pixelpals.app.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.OwnedProductEntity
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Dedicated in-memory DB + namespaced prefs; Play/coin entitlement reconciliation policy. */
@RunWith(AndroidJUnit4::class)
class PlayEntitlementPolicyTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: PixelPalsRepository
    private lateinit var isolated: Context
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        val prefix: String = "entitlement-test-${UUID.randomUUID()}-"
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        repository = PixelPalsRepository(isolated, database)
    }

    @After
    fun tearDown() {
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    private fun grant(productId: String, source: String) {
        OwnedProductEntity(productId, "pet", source, 1L).also { runBlocking { database.ownedProductDao().upsert(it) } }
    }

    @Test
    fun emptyReconciliationNeverRevokesPaidEntitlements(): Unit = runBlocking {
        grant("pet_lumi_premium", "billing")
        grant("pet_taro_premium", "reconcile")
        repository.reconcilePlayEntitlements(emptySet())
        assertTrue(repository.isProductOwned("pet_lumi_premium"))
        assertTrue(repository.isProductOwned("pet_taro_premium"))
    }

    @Test
    fun conclusiveReconciliationOnlyRemovesPlayRowsNotCoinPurchases(): Unit = runBlocking {
        grant("pet_lumi_premium", "billing")
        grant("pet_taro_premium", "soft_currency")
        grant("pet_menta_premium", "reconcile")
        repository.reconcilePlayEntitlements(setOf("pet_lumi_premium"))
        assertTrue(repository.isProductOwned("pet_lumi_premium"))
        assertTrue("Coin-bought entitlement must survive Play reconciliation", repository.isProductOwned("pet_taro_premium"))
        assertFalse(repository.isProductOwned("pet_menta_premium"))
    }

    @Test
    fun freshPlayQueryRepairsMissingEntitlementWithoutReplayingThePurchase(): Unit = runBlocking {
        val product = "pet_lumi_premium"
        suspend fun grantFrom(source: String) = repository.grantPlayPurchaseOnce("lumi-token", product, 1, 1L, source)
        assertTrue(grantFrom("watchdog"))
        repository.reconcilePlayEntitlements(setOf("pet_taro_premium"))
        assertFalse(repository.isPetUnlocked(PetType.LUMI))
        assertFalse(grantFrom("billing"))
        assertFalse(repository.isPetUnlocked(PetType.LUMI))
        assertTrue(grantFrom("reconcile"))
        assertTrue(repository.isPetUnlocked(PetType.LUMI))
        assertFalse(grantFrom("reconcile"))
        repository.reconcilePlayEntitlements(setOf("pet_taro_premium"))
        assertTrue(grantFrom("watchdog"))
        assertEquals("watchdog", database.processedPurchaseDao().get("lumi-token", product)?.source)
    }

    @Test
    fun repeatedQueriesNeverRepeatCoinGrantsOrReplaceCoinOwnership(): Unit = runBlocking {
        val product = "pet_lumi_premium"
        assertTrue(repository.grantPlayPurchaseOnce("coins", "coins_small", 1, 1L, "billing"))
        assertTrue(repository.grantPlayPurchaseOnce("lumi", product, 1, 1L, "billing"))
        grant(product, "soft_currency")
        for (source in listOf("watchdog", "reconcile")) {
            assertFalse(repository.grantPlayPurchaseOnce("coins", "coins_small", 1, 1L, source))
            assertFalse(repository.grantPlayPurchaseOnce("lumi", product, 1, 1L, source))
        }
        assertEquals(100, repository.getCoinBalance(null))
        assertEquals("soft_currency", database.ownedProductDao().getByProductId(product)?.source)
    }

    @Test
    fun playGrantDoesNotOverwriteCoinPurchase(): Unit = runBlocking {
        grant("pet_taro_premium", "soft_currency")
        assertTrue(
            repository.grantPlayPurchaseOnce(
                purchaseToken = "token-1",
                productId = "pet_taro_premium",
                quantity = 1,
                purchaseTime = 1L,
                source = "billing",
            ),
        )
        assertEquals(
            "soft_currency",
            database.ownedProductDao().getByProductId("pet_taro_premium")?.source,
        )
        repository.reconcilePlayEntitlements(emptySet())
        assertTrue(repository.isProductOwned("pet_taro_premium"))
    }

    @Test
    fun revokedSelectedPremiumFallsBackToBasePet(): Unit = runBlocking {
        SelectedPetStore(isolated).save(PetType.TARO)
        val catalogBefore = repository.getCatalog(PetType.TARO)
        assertEquals(CatalogItemState.LOCKED, catalogBefore.first { it.petType == PetType.TARO }.state)
        assertEquals(PetType.CORGI, repository.ensureSelectedPetOwned())
        assertEquals(PetType.CORGI, SelectedPetStore(isolated).load())
        val catalogAfter = repository.getCatalog(PetType.CORGI)
        assertEquals(CatalogItemState.SELECTED, catalogAfter.first { it.petType == PetType.CORGI }.state)
    }
}
