package com.pixelpals.app.feature.rewards

import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.store.*
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RewardStoreUiTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var screen: ActivityScenario<MainActivity>

    private suspend fun await(label: String, condition: (StoreFragment) -> Boolean) {
        repeat(150) {
            var ready = false
            screen.onActivity { activity ->
                val store = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag)
                if (store is StoreFragment && store.isResumed) ready = condition(store)
            }
            if (ready) return
            delay(65)
        }
        fail("Timeout waiting for $label")
    }

    private fun View.findButton(text: String): Button? {
        if (this is Button && isShown && isEnabled && this.text.toString() == text) return this
        if (this is ViewGroup) for (index in 0 until childCount) {
            getChildAt(index).findButton(text)?.let { return it }
        }
        return null
    }

    private fun StoreFragment.currentDialog(): Dialog? {
        val tab = childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().firstOrNull() ?: return null
        return tab.javaClass.getDeclaredField("previewDialog").apply { isAccessible = true }.get(tab) as? Dialog
    }

    @Test fun fittingSurvivesRecreationReturnAndAwardWithoutAutoPurchase(): Unit = runBlocking {
        assumeTrue(context.packageName.endsWith(".backupqarewards"))
        val wallet = AppServices.repository(context)
        val look = PetLook.EXPLORER
        assumeTrue(!wallet.isCosmeticOwned(look.product))
        val before = wallet.getCoinBalance(null)
        val amount = look.price - 6
        SelectedPetStore(context).save(PetType.CORGI)
        CompanionPreferences(context).hasSeenIntroduction = true
        wallet.grantCoins(null, amount - before)
        screen = ActivityScenario.launch(MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS))
        try {
            await("open room") { store ->
                val tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().firstOrNull()
                val state = store.getStoreViewModel().uiState.value
                if (tab?.isResumed != true || state.balance != amount || state.isRefreshing) false
                else { tab.openLook(look, PetStage.ADULT); true }
            }
            val coins = context.getString(R.string.store_open_coins)
            await("coins shortcut") { it.currentDialog()?.window?.decorView?.findButton(coins) != null }
            screen.recreate()
            await("recreated dialog") { it.currentDialog()?.window?.decorView?.findButton(coins)?.performClick() == true }
            val back = context.getString(R.string.reward_return)
            await("return") { store ->
                store.goal == look to PetStage.ADULT && store.getCurrentSection() == StoreSection.COINS &&
                    store.view?.findButton(back)?.performClick() == true
            }
            await("reopened fitting") { it.currentDialog()?.window?.decorView?.findButton(coins) != null }
            // A confirmed award must update a retained dialog without buying the item.
            val token = requireNotNull(RewardCenter.reserve(RewardKind.COINS)) { "Use a fresh QA wallet" }
            RewardCenter.deliver(token, RewardKind.COINS)
            val buy = context.getString(R.string.explorer_buy, look.price)
            await("affordable") { it.currentDialog()?.window?.decorView?.findButton(buy) != null }
            assertFalse(wallet.isCosmeticOwned(look.product))
            assertEquals(look.price, wallet.getCoinBalance(null))
        } finally {
            screen.close()
            wallet.grantCoins(null, before - wallet.getCoinBalance(null))
        }
    }
}
