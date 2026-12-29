package com.pixelpals.app

import com.pixelpals.app.data.catalog.CosmeticEquipment
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.feature.store.CosmeticsTabFragment
import com.pixelpals.app.feature.store.CosmeticCatalogAdapter
import com.pixelpals.app.feature.store.CosmeticCatalogRow
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CosmeticsPurchaseKeepsSelectedPetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var repository: PixelPalsRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        AppDatabase.getDatabase(context).clearAllTables()
        context.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE).edit().clear().commit()
        repository = PixelPalsRepository(context)
        SelectedPetStore(context).save(PetType.TELA)
        runBlocking {
            // Tela is a premium pet; grant the entitlement so selection validation keeps it.
            repository.grantOwnedProduct("pet_tela_premium", "test")
            repository.grantCoins(petType = null, amount = 2_000)
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        context.stopService(Intent(context, PetService::class.java))
        PetService.isRunning = false
    }

    @Test
    fun buyingAnAuraEquipsItOnTheSelectedPetNotCorgi() {
        val cosmetic: Cosmetic = CosmeticCatalog.all(context)
            .first { it.effect is CosmeticEffect.AuraEffect }
        val price: Int = requireNotNull(cosmetic.coinPrice)
        val startingBalance: Int = runBlocking { repository.getCoinBalance(null) }
        scenario = ActivityScenario.launch(
            MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS),
        )
        val preview: Button = awaitCosmeticPreviewButton(cosmetic)
        instrumentation.runOnMainSync { preview.performClick() }
        onView(withId(android.R.id.button1))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
            .perform(click())
        assertEquals("Preview cancellation must not spend coins", startingBalance,
            runBlocking { repository.getCoinBalance(null) })
        val button: Button = awaitCosmeticButton(cosmetic)
        instrumentation.runOnMainSync { button.performClick() }
        onView(withId(android.R.id.button1))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
            .perform(click())
        awaitEquipped(petId = "tela", cosmeticId = cosmetic.id)
        assertEquals(cosmetic.id, repository.getCosmeticEquipment("tela").selectedFor(cosmetic)?.id)
        assertEquals(CosmeticEquipment(), repository.getCosmeticEquipment("corgi"))
        assertEquals(startingBalance - price, runBlocking { repository.getCoinBalance(null) })
        assertTrue(runBlocking { repository.isCosmeticOwned(cosmetic.productId) })

        scenario!!.recreate()
        assertEquals(PetType.TELA, SelectedPetStore(context).load())
        val equippedButton: Button = awaitCosmeticButton(cosmetic)
        instrumentation.runOnMainSync { equippedButton.performClick() }
        awaitUnequipped(petId = "tela")
        assertEquals(CosmeticEquipment(), repository.getCosmeticEquipment("tela"))
        assertEquals(startingBalance - price, runBlocking { repository.getCoinBalance(null) })

        val equipButton: Button = awaitCosmeticButton(cosmetic)
        instrumentation.runOnMainSync { equipButton.performClick() }
        onView(withId(android.R.id.button1))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
            .perform(click())
        awaitEquipped(petId = "tela", cosmeticId = cosmetic.id)
        assertEquals(startingBalance - price, runBlocking { repository.getCoinBalance(null) })
    }

    private fun awaitCosmeticButton(cosmetic: Cosmetic): Button {
        return awaitCosmeticControl(cosmetic, R.id.btnCosmeticAction)
    }

    private fun awaitCosmeticPreviewButton(cosmetic: Cosmetic): Button {
        return awaitCosmeticControl(cosmetic, R.id.btnCosmeticPreview)
    }

    private fun awaitCosmeticControl(cosmetic: Cosmetic, controlId: Int): Button {
        val deadline: Long = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            var found: Button? = null
            scenario!!.onActivity { activity ->
                val store: StoreFragment = activity.supportFragmentManager
                    .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment
                val cosmetics: CosmeticsTabFragment = store.childFragmentManager.fragments
                    .filterIsInstance<CosmeticsTabFragment>()
                    .first()
                val list: RecyclerView = cosmetics.requireView().findViewById(R.id.storeList)
                val catalogAdapter: CosmeticCatalogAdapter = list.adapter as CosmeticCatalogAdapter
                val targetPosition: Int = catalogAdapter.currentList.indexOfFirst { row ->
                    row is CosmeticCatalogRow.Item && row.cosmetic.id == cosmetic.id
                }
                if (targetPosition >= 0) list.scrollToPosition(targetPosition)
                found = findCosmeticButton(list, cosmetic, controlId)?.takeIf { it.isEnabled }
            }
            found?.let { return it }
            Thread.sleep(150)
        }
        throw AssertionError("Cosmetic action was not rendered for ${cosmetic.id}")
    }

    private fun findCosmeticButton(root: View, cosmetic: Cosmetic, controlId: Int): Button? {
        if (root is Button && root.id == controlId) {
            val card: ViewGroup? = root.parent as? ViewGroup
            val title: TextView? = card?.findViewById(R.id.txtCosmeticTitle)
            if (title?.text.toString() == cosmetic.displayName) return root
        }
        if (root is ViewGroup) {
            for (index: Int in 0 until root.childCount) {
                findCosmeticButton(root.getChildAt(index), cosmetic, controlId)?.let { return it }
            }
        }
        return null
    }

    private fun awaitEquipped(petId: String, cosmeticId: String) {
        val deadline: Long = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (cosmeticId in repository.getCosmeticEquipment(petId)) return
            Thread.sleep(150)
        }
        throw AssertionError("Cosmetic $cosmeticId was not equipped on $petId")
    }

    private fun awaitUnequipped(petId: String) {
        val deadline: Long = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (repository.getCosmeticEquipment(petId) == CosmeticEquipment()) return
            Thread.sleep(150)
        }
        throw AssertionError("Cosmetic remained equipped on $petId")
    }
}
