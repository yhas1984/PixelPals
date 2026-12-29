package com.pixelpals.app.feature.store

import android.content.Context
import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.databinding.ActivityStoreBinding
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoreHeaderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @Test
    fun walletOpensCoinsAndStaysVisibleAcrossScrollAndTabs(): Unit = runBlocking {
        assumeTrue(context.packageName.endsWith(".backupqarewards"))
        val wallet = AppServices.repository(context)
        val before: Int = wallet.getCoinBalance(null)
        SelectedPetStore(context).save(PetType.CORGI)
        CompanionPreferences(context).hasSeenIntroduction = true
        wallet.grantCoins(null, 194 - before)
        try {
            val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
            ActivityScenario.launch<MainActivity>(intent).use { screen ->
                awaitReady(screen)
                val first: IntArray = IntArray(2)
                screen.onActivity { activity ->
                    val balance = activity.findViewById<TextView>(R.id.txtStoreWallet)
                    assertEquals("194", balance.text.toString())
                    balance.getLocationOnScreen(first)
                    val pager: View = activity.findViewById(R.id.storePager)
                    val root: View = activity.findViewById(R.id.storeRoot)
                    if (activity.resources.configuration.fontScale <= 1f && root.height > 600 * activity.resources.displayMetrics.density) {
                        assertTrue("Header ${pager.top} of ${root.height}", pager.top * 5 < root.height)
                    }
                    if (InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") {
                        instrumentation.sendStatus(2, android.os.Bundle().apply {
                            putString("header", "contentTop=${pager.top} rootHeight=${root.height}")
                        })
                    }
                }
                capture("extras")
                onView(withId(R.id.storeWalletCard)).perform(click())
                awaitReady(screen, coins = true)
                capture("coins")
                onView(withId(R.id.buyCoins)).perform(click())
                awaitReady(screen, coins = true, buying = true)
                screen.onActivity { activity ->
                    val scroll: NestedScrollView = activity.findViewById(R.id.coinScroll)
                    scroll.scrollTo(0, scroll.getChildAt(0).height)
                    if (scroll.getChildAt(0).height > scroll.height) assertTrue(scroll.scrollY > 0)
                    assertTrue(activity.findViewById<View>(R.id.coinList).isShown)
                    val after: IntArray = IntArray(2)
                    activity.findViewById<View>(R.id.txtStoreWallet).getLocationOnScreen(after)
                    assertArrayEquals(first, after)
                }
                capture("packs")
                onView(withId(R.id.storeWalletCard)).perform(click())
                screen.onActivity { activity ->
                    assertEquals(0, activity.findViewById<NestedScrollView>(R.id.coinScroll).scrollY)
                }
                onView(withId(R.id.btnStoreOptions)).perform(click())
                capture("options")
                onView(withText(R.string.store_economy_info)).perform(click())
                capture("help")
                pressBack()
                onView(withText(R.string.store_tab_home)).perform(click())
                capture("home")
                screen.onActivity { activity ->
                    val store = activity.supportFragmentManager
                        .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment
                    assertEquals(StoreSection.DECORATIONS, store.getCurrentSection())
                    assertEquals("194", activity.findViewById<TextView>(R.id.txtStoreWallet).text.toString())
                }
                onView(withId(R.id.storeWalletCard)).perform(click())
                awaitReady(screen, coins = true)
            }
            assertEquals(194, wallet.getCoinBalance(null))
        } finally {
            wallet.grantCoins(null, before - wallet.getCoinBalance(null))
        }
    }

    private fun awaitReady(screen: ActivityScenario<MainActivity>, coins: Boolean = false, buying: Boolean = false) {
        repeat(150) {
            var ready: Boolean = false
            screen.onActivity { activity ->
                val store = activity.supportFragmentManager
                    .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as? StoreFragment ?: return@onActivity
                val state = store.getStoreViewModel().uiState.value
                ready = !state.isInitialLoading && !state.isRefreshing &&
                    activity.findViewById<TextView>(R.id.txtStoreWallet)?.text?.toString() == "194" &&
                    (!coins || (store.getCurrentSection() == StoreSection.COINS &&
                        if (buying) state.coinCatalogState is CoinCatalogState.Available
                        else activity.findViewById<View>(R.id.dailyCare)?.isShown == true))
            }
            if (ready) {
                instrumentation.waitForIdleSync()
                return
            }
            Thread.sleep(80)
        }
        fail("Store did not finish loading")
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("storeScreenshots") != "true") return
        val device: UiDevice = UiDevice.getInstance(instrumentation)
        Thread.sleep(650)
        assertEquals(context.packageName, device.currentPackageName)
        val file = File(context.getExternalFilesDir(null), "store-$name.png")
        assertTrue(device.takeScreenshot(file))
    }

    @Test
    fun walletIsReadableWithLargeBalancesAndTextWithoutShowingAnUnconfirmedZero() {
        instrumentation.runOnMainSync {
            for (scale in listOf(1f, 1.3f, 2f)) {
                for (locale in listOf(Locale.US, Locale.forLanguageTag("es-ES"))) {
                    val configuration = Configuration(context.resources.configuration).apply {
                        fontScale = scale
                        setLocale(locale)
                    }
                    val ui = ContextThemeWrapper(context.createConfigurationContext(configuration), R.style.Theme_PixelPals)
                    val binding = ActivityStoreBinding.inflate(LayoutInflater.from(ui))
                    binding.configureStoreHeader()
                    binding.renderWallet(StoreUiState())
                    assertEquals("…", binding.txtStoreWallet.text.toString())
                    binding.renderWallet(StoreUiState(isInitialLoading = false))
                    assertEquals("—", binding.txtStoreWallet.text.toString())
                    for (balance in listOf(0, 1, 194, 2625, 123456, 1234567)) {
                        binding.renderWallet(StoreUiState(balance = balance, isInitialLoading = false, hasLoadedBalance = true))
                        val width: Int = (320 * ui.resources.displayMetrics.density).roundToInt()
                        val height: Int = width * 2
                        binding.root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                        binding.root.layout(0, 0, width, height)
                        val info = "scale=$scale locale=$locale balance=$balance"
                        assertEquals(info, ui.coinNumber(balance), binding.txtStoreWallet.text.toString())
                        assertTrue(info, binding.storeWalletCard.contentDescription.contains(ui.coinQuantity(balance)))
                        assertEquals(info, 1, binding.txtStoreWallet.lineCount)
                        assertTrue(info, binding.storeActions.left >= 0 && binding.storeActions.right <= width)
                        assertTrue(info, binding.btnStoreOptions.right <= binding.storeActions.width)
                        assertTrue(info, binding.txtStoreTitle.right <= binding.storeActions.left ||
                            binding.txtStoreTitle.bottom <= binding.storeActions.top)
                    }
                }
            }
        }
    }

    @Test
    fun packsUseThePlayPriceOnlyInTheButtonAndFitLargeText() {
        instrumentation.runOnMainSync {
            for (scale in listOf(1f, 2f)) {
                val configuration = Configuration(context.resources.configuration).apply {
                    fontScale = scale
                    setLocale(Locale.US)
                }
                val ui = ContextThemeWrapper(context.createConfigurationContext(configuration), R.style.Theme_PixelPals)
                val item = LayoutInflater.from(ui).inflate(R.layout.item_coin_pack, null)
                val holder = CoinPackAdapter.CoinPackViewHolder(item)
                val product = CoinProduct.CATALOG.last()
                val price = "Rp 1.234.567,00"
                holder.bind(CoinPackRow(product, price, true, false)) { fail("Unexpected purchase") }
                val amount: TextView = item.findViewById(R.id.txtCoinPackAmount)
                val buy: Button = item.findViewById(R.id.btnCoinPackBuy)
                val bonus: TextView = item.findViewById(R.id.txtCoinPackBonus)
                assertEquals("2,625", amount.text.toString())
                assertNotNull(amount.compoundDrawablesRelative[0])
                assertTrue(buy.text.contains(price))
                assertNull(buy.compoundDrawablesRelative[0])
                assertTrue(bonus.text.contains("2,500 + 125"))
                val width = (288 * ui.resources.displayMetrics.density).roundToInt()
                item.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
                item.layout(0, 0, width, item.measuredHeight)
                val details: View = item.findViewById(R.id.packDetails)
                assertTrue("Overlapping price at $scale", details.right <= buy.left || details.bottom <= buy.top)
                assertTrue(buy.left >= 0 && buy.right <= width && buy.bottom <= bonus.top)
                assertTrue(buy.layout.getEllipsisCount(buy.lineCount - 1) == 0)
                holder.bind(CoinPackRow(CoinProduct.CATALOG.first(), null, false, false)) { fail() }
                assertFalse(buy.isEnabled)
                assertFalse(buy.text.contains(price))
                assertEquals(View.GONE, bonus.visibility)
            }
        }
    }
}
