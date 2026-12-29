package com.pixelpals.app.feature.store

import com.pixelpals.app.feature.rewards.RewardCenter
import com.pixelpals.app.feature.rewards.RewardKind
import android.app.Activity
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.store.billing.*
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Only the disposable application may use the controlled Play boundary and seeded database. */
@SdkSuppress(minSdkVersion = 29)
class StoreCheckoutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val wallet by lazy { AppServices.repository(context) }
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private val pack = CoinProduct.CATALOG.first()
    private val look = PetLook.EXPLORER
    private lateinit var screen: ActivityScenario<MainActivity>

    private fun visit(coins: Int, play: ControlledPlay? = null, block: () -> Unit) {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.debug.backupqarewards")
        AppDatabase.getDatabase(context).clearAllTables()
        SelectedPetStore(context).save(PetType.CORGI)
        CompanionPreferences(context).hasSeenIntroduction = true
        runBlocking {
            wallet.setEquippedCosmetic("corgi", null)
            wallet.grantCoins(null, coins - wallet.getCoinBalance(null))
        }
        val field = AppServices::class.java.getDeclaredField("billingRepository").apply { isAccessible = true }
        val original = AppServices.billingRepository(context)
        if (play != null) field.set(AppServices, play)
        try {
            val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
            ActivityScenario.launch<MainActivity>(intent).use {
                screen = it
                balance(coins)
                block()
            }
        } finally {
            field.set(AppServices, original)
            AppDatabase.getDatabase(context).clearAllTables()
            runBlocking { wallet.setEquippedCosmetic("corgi", null) }
        }
    }

    private fun MainActivity.store() = supportFragmentManager
        .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment

    private fun await(label: String, predicate: (MainActivity, StoreUiState) -> Boolean) {
        var last = ""
        repeat(150) {
            var ready = false
            screen.onActivity { activity ->
                val shop = activity.store()
                val state = shop.getStoreViewModel().uiState.value
                last = "section=${shop.getCurrentSection()} balance=${state.balance} op=${state.activeOperation} notice=${state.notice?.type}"
                ready = shop.isResumed && predicate(activity, state)
            }
            if (ready) return
            Thread.sleep(80)
        }
        fail("Timeout waiting for $label. $last")
    }

    private fun balance(expected: Int) {
        await("wallet $expected") { _, state ->
            state.hasLoadedBalance && state.balance == expected && !state.isRefreshing && state.activeOperation == null
        }
        assertEquals(expected, runBlocking { wallet.getCoinBalance(null) })
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("storeScreenshots") != "true") return
        Thread.sleep(500)
        assertEquals(context.packageName, device.currentPackageName)
        val folder = File(context.getExternalFilesDir(null), "checkout").apply { mkdirs() }
        assertTrue(device.takeScreenshot(File(folder, "$name.png")))
    }

    private fun find(view: View, text: String): Button? {
        if (view is Button && view.isShown && view.isEnabled && view.text.toString() == text) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) find(view.getChildAt(index), text)?.let { return it }
        return null
    }

    private fun press(label: Int, vararg args: Int, twice: Boolean = false) {
        await("button ${context.resources.getResourceEntryName(label)}") { activity, _ ->
            val text = activity.getString(label, *args.toTypedArray())
            val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
            val button = find(root, text) ?: return@await false
            assertTrue(button.performClick())
            if (twice) button.performClick()
            true
        }
    }

    private fun confirmLook(twice: Boolean = false) {
        // The confirmation replaces Buy at the same coordinates. A second user gesture
        // must be outside the double-tap window, even when screenshots are disabled.
        Thread.sleep(ViewConfiguration.getDoubleTapTimeout().toLong())
        press(R.string.explorer_yes, twice = twice)
    }

    private fun fitting() {
        await("look") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            val look = (list.adapter as? CosmeticCatalogAdapter)?.currentList
                ?.filterIsInstance<CosmeticCatalogRow.Look>()?.firstOrNull()
            look?.icon != null && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                list.findViewById<Button>(R.id.openExplorer)?.let { it.isShown && it.isEnabled } == true
        }
        onView(allOf(withId(R.id.openExplorer), isDisplayed())).perform(click())
    }

    private fun openPacks() {
        onView(withId(R.id.buyCoins)).perform(click())
        await("pack price") { a, state ->
            val list = a.findViewById<RecyclerView>(R.id.coinList)
            val button = list.findViewHolderForAdapterPosition(0)?.itemView?.findViewById<Button>(R.id.btnCoinPackBuy)
            state.priceFor(pack.productId) != null && !list.isAnimating && button?.isEnabled == true
        }
    }

    private fun tapPack(twice: Boolean = false) {
        screen.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.coinList)
            val row = list.findViewHolderForAdapterPosition(0)!!.itemView
            val buy = row.findViewById<Button>(R.id.btnCoinPackBuy)
            assertTrue(buy.isEnabled)
            assertTrue(buy.performClick())
            if (twice) buy.performClick()
        }
    }

    private fun returnToGoal() {
        await("return enabled") { a, _ ->
            a.findViewById<View>(R.id.coinGoalReturn)?.let { it.isShown && it.isEnabled } == true
        }
        onView(withId(R.id.coinGoalReturn)).perform(click())
    }

    @Test fun interruptedPaymentReconcilesOnceAndReturnsToAdultCorgi() {
        val play = ControlledPlay()
        visit(194, play) {
            fitting()
            press(R.string.growth_stage_adult)
            press(R.string.store_open_coins)
            openPacks()
            tapPack(twice = true)
            screen.recreate()
            capture("pack-review")
            press(R.string.checkout_simulate, twice = true)
            await("checkout") { _, state -> state.activeOperation is ActiveStoreOperation.PurchaseCoins }
            screen.recreate()
            screen.onActivity {
                assertEquals(1, play.checkouts)
                assertEquals(look to PetStage.ADULT, it.store().goal)
                it.store().getStoreViewModel().refreshWallet()
                play.finish(PurchaseResult.Pending)
            }
            balance(194)
            capture("pending")
            play.reconciliation = RestoreResult.Unavailable
            tapPack()
            await("offline") { _, state -> state.notice?.type == StoreNoticeType.RESTORE_FAILED }
            balance(194)
            capture("interrupted")
            play.reconciliation = RestoreResult.Restored(1)
            tapPack()
            balance(294)
            assertEquals(1, play.checkouts)
            capture("recovered")
            returnToGoal()
            press(R.string.explorer_buy, look.price)
            capture("corgi-confirm")
            confirmLook(twice = true)
            balance(94)
            assertTrue(runBlocking { wallet.isCosmeticOwned(look.product) })
            capture("corgi-owned")
        }
    }

    @Test fun exactBalanceCanCancelThenConfirmWithoutDoubleSpend() = visit(200) {
        fitting()
        press(R.string.growth_stage_baby)
        press(R.string.explorer_buy, look.price)
        capture("exact")
        press(android.R.string.cancel)
        balance(200)
        assertFalse(runBlocking { wallet.isCosmeticOwned(look.product) })
        press(R.string.explorer_buy, look.price)
        confirmLook(twice = true)
        balance(0)
        capture("exact-owned")
    }

    @Test fun walletChangedWhileReviewingRequiresAnotherConfirmation() = visit(200) {
        fitting()
        press(R.string.explorer_buy, look.price)
        // A late credit reaches Room before the visible quote updates.
        runBlocking { wallet.grantCoins(null, 4) }
        confirmLook()
        balance(204)
        assertFalse(runBlocking { wallet.isCosmeticOwned(look.product) })
        capture("updated")
        press(R.string.explorer_buy, look.price)
        confirmLook()
        balance(4)
        assertTrue(runBlocking { wallet.isCosmeticOwned(look.product) })
    }

    @Test fun pendingIdsPersistWhenTheStoreIsRecreatedAndClearOnlyAfterResolution() {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.debug.backupqarewards")
        val initial = PendingPurchaseStore(context)
        val id = pack.productId
        initial.rememberCheckout(id)
        try {
            val afterRestart = PendingPurchaseStore(context)
            assertTrue(id in afterRestart.pendingProductIds())
            afterRestart.markPending("demo", listOf(id), PendingPurchaseReason.PLAY_PENDING)
            afterRestart.forgetCheckouts(setOf(id))
            assertTrue(id in initial.pendingProductIds())
            afterRestart.markPending("demo", listOf(id), PendingPurchaseReason.SETTLEMENT_PENDING)
            assertTrue(id in initial.pendingProductIds())
            afterRestart.markResolved("demo")
            assertFalse(id in initial.pendingProductIds())
        } finally {
            initial.forgetCheckouts(setOf(id))
            initial.markResolved("demo")
        }
    }

    @Test fun cancellationAndBackKeepTheAuraWithoutPaying() {
        val play = ControlledPlay()
        visit(34, play) {
            openAura()
            openPacks()
            tapPack()
            press(android.R.string.cancel)
            assertEquals(0, play.checkouts)
            tapPack()
            press(R.string.checkout_simulate)
            screen.onActivity { play.finish(PurchaseResult.Cancelled) }
            balance(34)
            screen.recreate()
            await("cancelled") { a, state ->
                state.notice?.type == StoreNoticeType.PURCHASE_CANCELLED && a.store().itemGoal != null
            }
            capture("cancelled")
            pressBack()
            await("return to Extras") { a, _ -> a.store().getCurrentSection() == StoreSection.COSMETICS }
            capture("aura-back")
            onView(withId(android.R.id.button2)).perform(click())
            assertEquals(1, play.checkouts)
        }
    }

    private fun openAura() {
        await("aura list") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList)
            val first = (list?.adapter as? CosmeticCatalogAdapter)?.currentList
                ?.filterIsInstance<CosmeticCatalogRow.Item>()?.firstOrNull()
            first?.portrait != null && !list.isAnimating && !list.hasPendingAdapterUpdates()
        }
        onView(allOf(withId(R.id.btnCosmeticAction), isDisplayed())).perform(click())
        onView(withText(R.string.store_open_coins)).perform(click())
        await("aura goal") { a, _ -> a.store().itemGoal != null }
    }

    @Test fun debugPackReturnsToAuraThenToyAndKeepsChange() = visit(34) {
        openAura()
        openPacks()
        tapPack()
        press(R.string.checkout_simulate)
        screen.recreate()
        balance(134)
        capture("credited")
        returnToGoal()
        capture("aura-confirm")
        onView(withId(android.R.id.button1)).perform(click())
        balance(74)
        capture("aura-owned")
        onView(withId(R.id.btnStoreRetry)).perform(click())
        openYarn()
        screen.recreate()
        capture("toy-confirm")
        onView(withId(android.R.id.button1)).perform(click())
        balance(34)
        capture("toy-owned")
    }

    private fun openYarn() {
        onView(withText(R.string.store_tab_home)).perform(click())
        await("initial furniture") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
            val row = list.findViewHolderForAdapterPosition(0)?.itemView
            !list.isAnimating && row?.findViewById<com.pixelpals.app.feature.home.StoreDecorationStage>(
                R.id.decorScene)?.room?.portrait != null
        }
        onView(withText(R.string.decoration_toys)).perform(click())
        await("yarn") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.decorList)
            val row = list.findViewHolderForAdapterPosition(1)?.itemView
            row?.findViewById<TextView>(R.id.decorTitle)?.text == a.getString(R.string.decor_yarn) &&
                !list.isAnimating && !list.hasPendingAdapterUpdates()
        }
        onView(withText(R.string.decor_yarn)).perform(click())
    }

    @Test fun earnedCoinsReturnToTheToyAndDesktopSelectionCostsNothing() = visit(34) {
        openYarn()
        val dialog = androidx.test.espresso.matcher.RootMatchers.isDialog()
        onView(withText(R.string.store_open_coins)).inRoot(dialog).perform(click())
        await("yarn shortfall") { activity, _ ->
            activity.store().itemGoal?.id == "yarn" && activity.findViewById<View>(R.id.coinGoal)?.isShown == true
        }
        runBlocking {
            val token = requireNotNull(RewardCenter.reserve(RewardKind.COINS))
            assertEquals(34, wallet.getCoinBalance(null))
            RewardCenter.deliver(token, RewardKind.COINS)
            RewardCenter.deliver(token, RewardKind.COINS)
            assertFalse(RewardCenter.status(null).allows(RewardKind.COINS))
        }
        balance(40)
        await("no automatic purchase") { a, state ->
            a.store().itemGoal?.id == "yarn" && "yarn" !in state.ownedDecorations
        }
        returnToGoal()
        onView(withId(android.R.id.button1)).inRoot(dialog).perform(click())
        balance(0)
        val household = AppServices.companions(context)
        fun selected() = runBlocking { household.ensureHome(PetType.CORGI).desktopObject }
        assertEquals("", selected())
        await("owned toy") { a, state ->
            val list = a.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
            "yarn" in state.ownedDecorations && !list.isAnimating && !list.hasPendingAdapterUpdates()
        }
        onView(withText(R.string.decor_yarn)).perform(click())
        onView(withText(R.string.home_desktop_object)).inRoot(dialog).perform(click())
        for (tick in 1..100) { if (selected() == "yarn") break else Thread.sleep(30) }
        assertEquals("yarn", selected())
        balance(0)
        onView(withText(R.string.decor_yarn)).perform(click())
        onView(withText(R.string.decor_unpin)).inRoot(dialog).perform(click())
        for (tick in 1..100) { if (selected().isEmpty()) break else Thread.sleep(30) }
        assertEquals("", selected())
        balance(0)
    }

    /** Test-only transport. The actual Room transaction handles a redelivered receipt. */
    private inner class ControlledPlay : BillingRepository {
        var checkouts = 0
        var reconciliation: RestoreResult = RestoreResult.NothingToRestore
        private var callback: ((PurchaseResult) -> Unit)? = null
        private var pending = false

        override fun pendingProductIds() = if (pending) setOf(pack.productId) else emptySet()
        override suspend fun prefetch(productIds: List<String>) = DebugPreviewBillingRepository(
            wallet, AppServices.analytics(context)).prefetch(productIds)

        override fun launchPurchase(activity: Activity, productId: String, onFinished: (PurchaseResult) -> Unit) {
            assertEquals(pack.productId, productId)
            checkouts++
            callback = onFinished
        }

        fun finish(result: PurchaseResult) {
            pending = result == PurchaseResult.Pending
            requireNotNull(callback).invoke(result)
        }

        override suspend fun reconcilePurchases(): RestoreResult {
            if (pending && reconciliation is RestoreResult.Restored) {
                val receipt = java.util.UUID.randomUUID().toString()
                assertTrue(wallet.grantPlayPurchaseOnce(receipt, pack.productId, 1, 123L, "reconcile"))
                assertFalse(wallet.grantPlayPurchaseOnce(receipt, pack.productId, 1, 123L, "reconcile"))
                pending = false
            }
            return reconciliation
        }
    }
}
