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
import androidx.core.view.descendants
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
import com.pixelpals.app.feature.home.HomeEnvironment
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.RoomThemePreview
import com.pixelpals.app.feature.home.RoomThemeShelf
import com.pixelpals.app.feature.home.RoomThemes
import com.pixelpals.app.feature.store.billing.*
import com.pixelpals.app.feature.rewards.RewardLedger
import com.pixelpals.app.feature.rewards.OfferState
import com.pixelpals.app.feature.rewards.rewardClock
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

    private fun visit(coins: Int, play: ControlledPlay? = null, rotation: Int? = null, block: () -> Unit) {
        assumeTrue(BuildConfig.DEBUG && (context.packageName == "com.pixelpals.app.debug.backupqarewards" ||
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
                context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage")))
        AppDatabase.getDatabase(context).clearAllTables()
        val prefs = context.getSharedPreferences("store_wishes", 0).edit().clear()
        if (rotation != null) prefs.putInt("rotation", rotation)
        check(prefs.commit())
        look.saveSelection(context, false)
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
                awaitSettledStore()
                block()
            }
        } finally {
            field.set(AppServices, original)
            AppDatabase.getDatabase(context).clearAllTables()
            runBlocking { wallet.setEquippedCosmetic("corgi", null) }
        }
    }

    private fun awaitSettledStore() {
        await("store window") { activity, _ -> activity.hasWindowFocus() }
        // waitForIdle can return immediately if the previous activity was idle.
        // Keep the new window focused across the launch transition before the
        // first gesture. Never retry a dropped click or replay a payment.
        var focusSince = android.os.SystemClock.uptimeMillis()
        await("settled store window") { activity, _ ->
            val now = android.os.SystemClock.uptimeMillis()
            if (!activity.hasWindowFocus()) focusSince = now
            now - focusSince >= 600L && !activity.window.decorView.isLayoutRequested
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
        screen.onActivity { activity ->
            last += " roots=" + WindowInspector.getGlobalWindowViews().joinToString { root ->
                val buttons = (root as? ViewGroup)?.descendants?.filterIsInstance<Button>()
                    ?.filter { it.isShown }?.take(12)?.map { it.text }?.toList()
                (if (root === activity.window.decorView) "main" else "child") +
                    " focus=" + root.hasWindowFocus() + " buttons=" + buttons
            }
        }
        capture("timeout-" + label.replace(Regex("[^A-Za-z0-9_]"), "_"))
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
        Thread.sleep(if (name.startsWith("bloom-")) 260 else 500)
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
            // The row and the confirmation both read "Equip". During the window transition
            // only the dialog is a valid target, even if a different owned row is visible.
            if (label == R.string.store_equip_button && root === activity.window.decorView) return@await false
            val button = find(root, text) ?: return@await false
            if (!visibleAfterScroll(button)) return@await false
            assertTrue(button.performClick())
            if (twice) button.performClick()
            true
        }
    }

    private fun buttonsVisible(vararg labels: Int) {
        await("all dialog actions visible") { activity, _ ->
            val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
            root !== activity.window.decorView && !root.isLayoutRequested && labels.all { id ->
                val button = find(root, activity.getString(id)) ?: return@all false
                val bounds = android.graphics.Rect()
                button.width > 0 && button.height > 0 && button.getGlobalVisibleRect(bounds) &&
                    bounds.width() == button.width && bounds.height() == button.height
            }
        }
    }

    private fun confirmLook(twice: Boolean = false) {
        // The confirmation replaces Buy at the same coordinates. A second user gesture
        // must be outside the double-tap window, even when screenshots are disabled.
        Thread.sleep(ViewConfiguration.getDoubleTapTimeout().toLong())
        press(R.string.explorer_yes, twice = twice)
    }

    private fun visibleAfterScroll(view: View): Boolean {
        if (!view.isShown || !view.isEnabled || view.width == 0 || view.height == 0) return false
        val visible = android.graphics.Rect()
        if (view.getGlobalVisibleRect(visible) && visible.height() == view.height && visible.width() == view.width)
            return true
        view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, view.height), true)
        return false
    }

    private fun fitting() {
        await("look") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            val look = (list.adapter as? CosmeticCatalogAdapter)?.currentList
                ?.filterIsInstance<CosmeticCatalogRow.Look>()?.firstOrNull()
            look?.icon != null && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                list.findViewById<Button>(R.id.openExplorer)?.let(::visibleAfterScroll) == true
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
        assumeTrue(BuildConfig.DEBUG && (context.packageName == "com.pixelpals.app.debug.backupqarewards" ||
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
                context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage")))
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

    private fun pressExtra(id: String, buttonId: Int) {
        await(id) { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
            val index = rows.indexOfFirst { it.stableId == id }
            if (index < 0 || list.isAnimating || list.hasPendingAdapterUpdates()) return@await false
            val view = list.findViewHolderForAdapterPosition(index)?.itemView
            if (view == null) {
                list.scrollToPosition(index)
                return@await false
            }
            val button = view.findViewById<View>(buttonId)
            visibleAfterScroll(button) && button.performClick()
        }
    }

    /** Explicitly opt in only for the public rewarded sample on the disposable build. */
    @Test fun sampleVideoClosesTheTwoCoinGap() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("allowSampleAd") == "true" && BuildConfig.DEBUG &&
            BuildConfig.REWARD_COINS_ID == "ca-app-pub-3940256099942544/5224354917")
        visit(58) {
            pressExtra("touch_bloom", R.id.btnCosmeticAction)
            press(R.string.store_open_coins)
            await("request sample") { activity, _ ->
                val request = activity.findViewById<Button>(R.id.coinRewardAction)
                request != null && request.isShown && request.isEnabled && request.performClick()
            }
            await("show rewarded sample") { activity, _ ->
                val request = activity.findViewById<Button>(R.id.coinRewardAction)
                request != null && request.isShown && request.isEnabled &&
                    activity.store().rewardAds.offers.value.ready == com.pixelpals.app.feature.rewards.RewardKind.COINS &&
                    request.performClick()
            }
            val deadline = android.os.SystemClock.elapsedRealtime() + 85_000
            var closed = false
            while (android.os.SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(500)
                if (device.currentPackageName != context.packageName) continue
                if (!closed && com.pixelpals.app.PetService.isRewardAdActive) {
                    val close = device.findObject(androidx.test.uiautomator.By.desc(
                        java.util.regex.Pattern.compile("^(Close ad|Cerrar anuncio|Close|Cerrar)$", java.util.regex.Pattern.CASE_INSENSITIVE)))
                    if (close != null && runBlocking { wallet.getCoinBalance(null) } == 64) {
                        close.click()
                        closed = true
                    }
                }
                if (!com.pixelpals.app.PetService.isRewardAdActive && runBlocking { wallet.getCoinBalance(null) } == 64) break
            }
            balance(64)
            assertTrue(!com.pixelpals.app.PetService.isRewardAdActive)
            returnToGoal()
            press(R.string.extra_save)
            balance(4)
        }
    }

    @Test fun comparisonRemainsReadOnlyAndDescribedAfterRecreation() = visit(58) {
        pressExtra("touch_bloom", R.id.btnCosmeticPreview)
        press(R.string.growth_stage_baby)
        press(R.string.extra_desk_preview)
        press(R.string.extra_try_stroke)
        press(R.string.extra_compare_plain)
        screen.recreate()
        await("comparison restored with no purchase action") { _, _ ->
            val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                ?: return@await false
            val room = window.descendants.filterIsInstance<ExtraFitting>().firstOrNull() ?: return@await false
            room.scene.isPetLoaded && !room.scene.allowDemonstration && room.scene.previewDesktop &&
                room.snapshot().getString("age") == PetStage.BABY.name &&
                window.findViewById<Button>(android.R.id.button1)?.isEnabled == false
        }
        capture("compare-restored")
        press(R.string.extra_compare_try)
        press(R.string.extra_try_stroke)
        val bloom = requireNotNull(com.pixelpals.app.data.catalog.CosmeticCatalog.findById(context, "touch_bloom"))
        val age = context.getString(R.string.growth_stage_baby)
        val surface = context.getString(R.string.extra_desk_preview)
        val offer = context.getString(R.string.extra_get_coins)
        val gap = context.resources.getQuantityString(R.plurals.extra_gap, 2, 60, 2)
        // Query the platform's accessibility tree, independently of the view assertions above.
        val ui = instrumentation.uiAutomation
        fun described(vararg words: String): Boolean {
            val root = ui.rootInActiveWindow ?: return false
            return root.packageName == context.packageName &&
                root.findAccessibilityNodeInfosByText(bloom.displayName).any { node ->
                    node.isVisibleToUser && words.all { node.contentDescription?.contains(it) == true }
                }
        }
        val deadline = android.os.SystemClock.elapsedRealtime() + 4_000
        while (!(described(age, surface, context.getString(PetType.CORGI.displayNameResId)) &&
                    described(offer, gap))) {
            check(android.os.SystemClock.elapsedRealtime() < deadline) { "Missing stage, surface or price in accessibility tree" }
            Thread.sleep(100)
        }
        capture("accessible-preview")
        press(R.string.home_done)
        balance(58)
        assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
        assertNull(wallet.getCosmeticEquipment("corgi").touch)
    }

    @Test fun rotatingTheReducedFittingRoomDoesNotSpendOrEquip() {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaproducts" &&
            context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage") &&
            android.os.Build.HARDWARE == "ranchu")
        val preferences = CompanionPreferences(context)
        val previous = preferences.reducedMotion
        try {
            preferences.reducedMotion = true
            visit(60) {
                pressExtra("touch_bloom", R.id.btnCosmeticPreview)
                press(R.string.growth_stage_baby)
                press(R.string.extra_desk_preview)
                press(R.string.extra_try_stroke)
                screen.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
                await("landscape fitting with reduced motion") { activity, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                        ?: return@await false
                    val room = root.descendants.filterIsInstance<ExtraFitting>().firstOrNull() ?: return@await false
                    activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
                        room.scene.reducedPreview && room.scene.isPetLoaded && room.scene.previewDesktop &&
                        room.snapshot().getString("age") == PetStage.BABY.name
                }
                press(R.string.extra_try_stroke)
                await("whole actor visible after tapping Stroke") { _, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                        ?: return@await false
                    val scene = root.descendants.filterIsInstance<ExtraFitting>().firstOrNull()?.scene ?: return@await false
                    val bounds = android.graphics.Rect()
                    scene.width > 0 && scene.height > 0 && scene.getGlobalVisibleRect(bounds) &&
                        bounds.width() == scene.width && bounds.height() == scene.height
                }
                capture("bloom-rotated")
                press(R.string.extra_compare_plain)
                await("buy disabled while comparing") { _, _ ->
                    val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() }
                    window?.findViewById<Button>(android.R.id.button1)?.isEnabled == false
                }
                press(R.string.extra_compare_try)
                press(R.string.store_buy_button)
                capture("bloom-rotated-confirm")
                await("all three actions in landscape") { activity, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
                    listOf(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel).all { id ->
                        val button = find(root, activity.getString(id)) ?: return@all false
                        val bounds = android.graphics.Rect()
                        button.getGlobalVisibleRect(bounds) && bounds.width() == button.width && bounds.height() == button.height
                    }
                }
                press(android.R.string.cancel)
                balance(60)
                assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
                assertNull(wallet.getCosmeticEquipment("corgi").touch)
            }
        } finally {
            preferences.reducedMotion = previous
        }
    }

    /** Synthetic offers exercise presentation only. Never change consent or request an ad. */
    @Test fun coinOfferLosesItsActionWhenAvailabilityChanges() = visit(58) {
        val status = runBlocking { RewardCenter.status(null) }
        check(status.allows(RewardKind.COINS))
        screen.onActivity { activity ->
            val store = activity.store()
            val panel = RewardPanel(store)
            val state = store.getStoreViewModel().uiState.value
            val available = OfferState(status = status, enabled = setOf(RewardKind.COINS))
            val tap = panel.findViewById<Button>(R.id.coinRewardAction)
            fun shown() = tap.visibility == View.VISIBLE && tap.isEnabled
            fun hide(offers: OfferState) {
                panel.render(state, offers)
                check(!shown() && !tap.isEnabled && tap.visibility == View.GONE)
            }
            panel.render(state, available)
            check(shown())
            hide(available.copy(offline = true, ready = RewardKind.COINS))
            hide(available.copy(enabled = emptySet()))
            hide(available.copy(failed = RewardKind.COINS))
            hide(available.copy(status = status.copy(coinsTaken = true)))
            hide(available.copy(status = status.copy(pause = 30_000L)))
            hide(available.copy(status = status.copy(busy = true)))
            panel.render(state, available)
            check(shown())
        }
        balance(58)
    }

    /** The caller disables data and Wi-Fi on a disposable AVD only. */
    @Test fun offlineShortfallAndEarnKeepTheBalance() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaproducts" &&
            android.os.Build.HARDWARE == "ranchu" && args.getString("offlinePilot") == "true")
        val network = context.getSystemService(android.net.ConnectivityManager::class.java)
        check(network?.activeNetwork == null)
        visit(58) {
            pressExtra("touch_bloom", R.id.btnCosmeticAction)
            await("offline guidance") { activity, _ ->
                val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                    ?: return@await false
                !activity.store().videoAvailable && root.descendants.filterIsInstance<TextView>().any {
                    it.isShown && it.text.contains(activity.getString(R.string.store_insufficient_coins_detail))
                }
            }
            press(R.string.store_open_coins)
            await("no ad while disconnected") { activity, _ ->
                val shop = activity.store()
                val offers = shop.rewardAds.offers.value
                val tap = activity.findViewById<Button>(R.id.coinRewardAction) ?: return@await false
                shop.getCurrentSection() == StoreSection.COINS && offers.offline && offers.status != null &&
                    !tap.isShown && !tap.isEnabled && offers.enabled.isEmpty() && !shop.videoAvailable &&
                    activity.findViewById<View>(R.id.coinGoalReturn)?.isShown == true
            }
            capture("offline-earn")
            screen.onActivity { activity ->
                val earn = activity.findViewById<ViewGroup>(R.id.coinScroll)
                val hint = earn.descendants.filterIsInstance<TextView>().first {
                    it.isShown && it.text == activity.getString(R.string.coin_video_offline)
                }
                check(activity.findViewById<View>(R.id.inviteRewardAction).let { it.isShown && it.isEnabled })
                hint.requestRectangleOnScreen(android.graphics.Rect(0, 0, hint.width, hint.height), true)
            }
            await("offline caption in the viewport") { activity, _ ->
                activity.findViewById<ViewGroup>(R.id.coinScroll).descendants.filterIsInstance<TextView>().any {
                    val bounds = android.graphics.Rect()
                    it.text == activity.getString(R.string.coin_video_offline) &&
                        it.getGlobalVisibleRect(bounds) && bounds.height() == it.height
                }
            }
            capture("offline-guidance")
            if (args.getString("probeReconnect") == "true") {
                // Only on the disposable AVD checked above. The caller also restores both radios.
                device.executeShellCommand("svc wifi enable")
                device.executeShellCommand("svc data enable")
                await("network callback after restoring the route") { activity, _ ->
                    val caps = network?.getNetworkCapabilities(network.activeNetwork) ?: return@await false
                    val validated = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    val offers = activity.store().rewardAds.offers.value
                    validated && !offers.offline && !offers.presenting && offers.loading == null
                }
                capture("online-guidance")
            }
            balance(58)
            assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
        }
    }

    @Test fun changingTheSaleWindowKeepsPurchases() {
        val args = InstrumentationRegistry.getArguments()
        val step = args.getString("salesStep")
        assumeTrue(step != null)
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("disposablePackage") == context.packageName)
        val mask = requireNotNull(args.getString("salesMask"))
        val probe = SaleUpdateProbe(context, requireNotNull(step), mask)
        probe.prepare()
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use {
            screen = it
            balance(probe.coins)
            awaitSettledStore()
            await("updated catalogue") { a, state ->
                val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                a.hasWindowFocus() && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                    probe.paid.all { id -> rows.any { it.stableId == id } } &&
                    state.cosmetics.filter { it.pilot }.all { c -> rows.any { it.stableId == c.id } }
            }
            if (mask == "000") {
                onView(allOf(withText(R.string.extra_owned), isDisplayed())).perform(click())
                await("existing purchases only") { a, _ ->
                    val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                    val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                    !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                        rows.filterIsInstance<CosmeticCatalogRow.Item>().map { it.stableId }.toSet() == probe.paid.toSet()
                }
            } else {
                screen.onActivity { a ->
                    val list = a.findViewById<RecyclerView>(R.id.storeList)
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    val header = rows.indexOfFirst { it.stableId == "header_NEW" }
                    assertTrue(header >= 0)
                    (list.layoutManager as androidx.recyclerview.widget.LinearLayoutManager)
                        .scrollToPositionWithOffset(header, 0)
                }
            }
            capture("sale-$step-$mask")
            if (step == "closed") {
                for (id in probe.paid) {
                    pressExtra(id, R.id.btnCosmeticAction)
                    await("removed $id") { _, state ->
                        state.activeOperation == null && !state.isRefreshing && id !in state.equipment
                    }
                    pressExtra(id, R.id.btnCosmeticAction)
                    press(R.string.store_equip_button)
                    await("restored $id") { _, state ->
                        state.activeOperation == null && !state.isRefreshing && id in state.equipment
                    }
                    balance(probe.coins)
                }
            }
            screen.onActivity { it.store().openCoinsTab() }
            await("matching saved item in Coins") { a, s ->
                val shop = a.store()
                val label = a.findViewById<TextView>(R.id.coinGoalLabel) ?: return@await false
                val panel = a.findViewById<ViewGroup>(R.id.rewardContainer) ?: return@await false
                if (shop.getCurrentSection() != StoreSection.COINS || panel.childCount == 0 ||
                    shop.childFragmentManager.fragments.none { it is CoinsTabFragment && it.isResumed } ||
                    !a.hasWindowFocus() || s.isRefreshing || s.activeOperation != null) return@await false
                val expected = probe.returnTitle
                if (expected == null) !label.isShown else label.isShown && expected in label.text
            }
            capture("coins-$step-$mask")
            screen.onActivity { a ->
                assertTrue("Another window obscures the coin goal", a.hasWindowFocus())
                val state = a.store().getStoreViewModel().uiState.value
                assertEquals(probe.returnTitle != null, a.findViewById<View>(R.id.coinGoalReturn).isShown)
                probe.record(state)
            }
            if (step == "resume") {
                returnToGoal()
                buttonsVisible(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel)
                await("original review") { _, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                    root?.descendants?.filterIsInstance<TextView>()?.any {
                        requireNotNull(probe.returnTitle) in it.text
                    } == true
                }
                capture("resume-review")
                press(android.R.string.cancel)
                balance(probe.coins)
                // Consuming the explicit return restores normal wishlist suggestions.
                screen.onActivity { a ->
                    val store = a.store()
                    assertEquals("aura_prism", store.wishes.goal(store.getStoreViewModel().uiState.value)?.id)
                }
            }
        }
    }

    /** Run each step in a separate process. These are synthetic SDK boundaries, never an ad request. */
    @Test fun pilotRewardAcrossProcessLoss() {
        val args = InstrumentationRegistry.getArguments()
        val step = args.getString("rewardRestart")
        assumeTrue(BuildConfig.DEBUG && step in listOf("reserve", "confirm", "paid", "consumed") &&
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("disposablePackage") == context.packageName)
        val db = AppDatabase.getDatabase(context)
        val ledger = RewardLedger(db, wallet, context::rewardClock)
        val earned = step == "paid" || step == "consumed"
        val status = runBlocking { RewardCenter.status(null) }
        val preferences = context.getSharedPreferences("store_wishes", 0)
        if (step == "reserve") {
            db.clearAllTables()
            check(preferences.edit().clear().commit())
            CompanionPreferences(context).hasSeenIntroduction = true
            SelectedPetStore(context).save(PetType.CORGI)
            runBlocking {
                wallet.setEquippedCosmetic("corgi", null)
                wallet.grantCoins(null, 58 - wallet.getCoinBalance(null))
            }
        } else {
            assertFalse(status.busy)
            assertEquals(earned, status.coinsTaken)
        }
        val section = if (step == "reserve") StoreSection.COSMETICS else StoreSection.COINS
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, section)
        ActivityScenario.launch<MainActivity>(intent).use {
            screen = it
            balance(if (earned) 64 else 58)
            await("store window") { activity, _ -> activity.hasWindowFocus() }
            if (step == "reserve") {
                pressExtra("touch_bloom", R.id.btnCosmeticAction)
                press(R.string.store_open_coins)
            }
            await("restored goal $step") { activity, state ->
                val host = activity.store()
                val visible = activity.findViewById<View>(R.id.coinGoalReturn)?.isShown == true
                val goal = host.wishes.goal(state)
                host.getCurrentSection() == StoreSection.COINS && host.wishes.list(state).isEmpty() &&
                    (if (step == "consumed") !visible && goal == null &&
                        host.wishes.position(PetType.CORGI, "touch_bloom") == null else visible &&
                        host.wishes.position(PetType.CORGI, "touch_bloom") != null &&
                        goal?.id == "touch_bloom" && goal.pet == PetType.CORGI &&
                        host.wishes.goal(state.copy(selectedPet = PetType.GINGER)) == null)
            }
            if (step == "paid") {
                // Activity focus can precede Android accepting input during a cold launch.
                device.waitForIdle(600)
                capture("reward-recovered")
                returnToGoal()
                capture("reward-review")
                await("purchase review only") { activity, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() }
                    root != null && find(root, activity.getString(R.string.checkout_extra)) != null
                }
                press(android.R.string.cancel)
            }
            balance(if (earned) 64 else 58)
            assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
            assertNull(wallet.getCosmeticEquipment("corgi").touch)
        }
        if (!earned) runBlocking {
            val token = requireNotNull(RewardCenter.reserve(RewardKind.COINS))
            if (step == "confirm") check(ledger.confirm(token, RewardKind.COINS))
            check(wallet.getCoinBalance(null) == 58)
        }
        // The next instrumentation process must recover without Activity saved state or token replay.
    }

    @Test fun previousPetSwitchUpdatesOnlyAnAlreadyActiveDesktop() {
        val pkg = context.packageName
        assumeTrue(pkg == "com.pixelpals.app.backupqaproducts" && android.os.Build.HARDWARE == "ranchu" &&
            InstrumentationRegistry.getArguments().getString("switchOverlay") == "true")
        check(android.provider.Settings.canDrawOverlays(context))
        visit(64) {
            fun desktop() = WindowInspector.getGlobalWindowViews()
                .filterIsInstance<com.pixelpals.app.PetView>().singleOrNull()?.takeIf { it.isAttachedToWindow }
            val selection = SelectedPetStore(context)
            try {
                screen.onActivity { a ->
                    a.store().wishes.rememberReturn(PetType.GINGER, "touch_bloom")
                    com.pixelpals.app.PetService.requestPetChange(a, PetType.CORGI)
                    a.store().openCoinsTab()
                }
                await("Corgi on an active desktop") { _, _ -> desktop()?.petType == PetType.CORGI }
                press(R.string.checkout_resume)
                press(android.R.string.cancel)
                await("cancel preserves the original desktop") { a, state ->
                    a.hasWindowFocus() && state.selectedPet == PetType.CORGI && selection.load() == PetType.CORGI &&
                        selection.isPetEnabled() && desktop()?.petType == PetType.CORGI
                }
                capture("desktop-cancel")
                press(R.string.checkout_resume)
                press(R.string.checkout_switch_confirm)
                await("exactly one Ginger window and no charge") { a, state ->
                    state.selectedPet == PetType.GINGER && selection.load() == PetType.GINGER &&
                        a.store().getCurrentSection() == StoreSection.COSMETICS &&
                        selection.isPetEnabled() && desktop()?.petType == PetType.GINGER
                }
                buttonsVisible(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel)
                capture("desktop-review")
                press(android.R.string.cancel)
                balance(64)
                capture("desktop-after")
                assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
                // While the store is foregrounded the service must hide its own window.
                await("hidden over the app") { _, _ -> desktop()?.isShown == false }
                // UiDevice can return Android Settings' fallback HOME activity on a new AVD.
                val launchers = device.executeShellCommand(
                    "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
                ).lineSequence().map { it.trim() }.filter { '/' in it && ' ' !in it }
                    .map { it.substringBefore('/') }.filter { it != "com.android.settings" }.toSet()
                check(launchers.isNotEmpty())
                assertTrue(device.pressHome())
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val deadline = android.os.SystemClock.elapsedRealtime() + 10_000
                var visible = false
                var detail = ""
                // Accessibility may report the overlay as the current package. Check
                // the resumed activity separately from the service window.
                fun onLauncher(): Boolean = device.executeShellCommand("dumpsys activity activities")
                    .lineSequence().any { line ->
                        ("topResumedActivity=" in line || "mResumedActivity" in line) &&
                            launchers.any { home -> " $home/" in line }
                    }
                while (!visible && android.os.SystemClock.elapsedRealtime() < deadline) {
                    Thread.sleep(150)
                    instrumentation.runOnMainSync {
                        val view = desktop()
                        val bounds = android.graphics.Rect()
                        visible = view?.petType == PetType.GINGER && view.isShown && view.alpha > 0f &&
                            view.getGlobalVisibleRect(bounds)
                        detail = "pet=${view?.petType} shown=${view?.isShown} bounds=$bounds " +
                            "foreground=${com.pixelpals.app.PetService.isOwnAppForeground}"
                    }
                    if (visible && !onLauncher()) visible = false
                }
                device.waitForIdle(500)
                val launcherResumed = onLauncher()
                if (launcherResumed && InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") {
                    val folder = File(context.getExternalFilesDir(null), "checkout").apply { mkdirs() }
                    assertTrue(device.takeScreenshot(File(folder, "desktop-launcher.png")))
                }
                assertTrue("expected Ginger on $launchers, resumed=$launcherResumed, $detail",
                    visible && launcherResumed)
                assertEquals(64, runBlocking { wallet.getCoinBalance(null) })
            } finally {
                com.pixelpals.app.PetService.stopPet(context)
            }
        }
    }

    /** Only an explicitly provisioned disposable emulator may revoke its own overlay permission. */
    @Test fun losingOverlayWhileConfirmingDoesNotChargeOrLoseTheSelection() {
        val pkg = context.packageName
        assumeTrue(pkg == "com.pixelpals.app.backupqaproducts" && android.os.Build.HARDWARE == "ranchu" &&
            InstrumentationRegistry.getArguments().getString("revokeOverlay") == "true")
        check(android.provider.Settings.canDrawOverlays(context))
        visit(60) {
            fun windows() = WindowInspector.getGlobalWindowViews().filterIsInstance<com.pixelpals.app.PetView>()
            try {
                screen.onActivity { com.pixelpals.app.PetService.requestPetChange(it, PetType.CORGI) }
                await("one pet window") { _, _ ->
                    com.pixelpals.app.PetService.isRunning && windows().singleOrNull()?.isAttachedToWindow == true
                }
                pressExtra("touch_bloom", R.id.btnCosmeticAction)
                await("open review") { activity, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() }
                    root != null && find(root, activity.getString(R.string.checkout_extra)) != null
                }
                device.executeShellCommand("appops set $pkg SYSTEM_ALERT_WINDOW deny")
                await("overlay removed") { _, _ ->
                    !android.provider.Settings.canDrawOverlays(context) &&
                        !com.pixelpals.app.PetService.isRunning && windows().isEmpty()
                }
                balance(60)
                assertFalse(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
                press(R.string.checkout_extra, twice = true)
                balance(0)
                assertTrue(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
                screen.recreate()
                balance(0)
                await("saved without overlay") { _, state ->
                    !com.pixelpals.app.PetService.isRunning && windows().isEmpty() &&
                        state.equipment.touch?.id == "touch_bloom"
                }
            } finally { com.pixelpals.app.PetService.stopPet(context) }
        }
    }

    @Test fun roomCheckoutPreservesFreeRoomAndPosition(): Unit {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("roomStudy") == "true" && args.getString("disposablePackage") == context.packageName)
        val offer = requireNotNull(RoomThemes.find("room_conservatory"))
        check(offer.price == 200)
        val pet = PetType.CORGI
        val homes = AppServices.companions(context)
        val themes = wallet.roomThemes()
        val preferences = CompanionPreferences(context)
        preferences.reducedMotion = true
        preferences.restSchedule = preferences.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val events = File(context.getExternalFilesDir(null), "checkout").apply { mkdirs() }
        val ledger = File(events, "room.tsv")
        ledger.writeText("step\tcoins\towned\tselected\tbase\tpositions\n")
        visit(194) {
            val before = runBlocking {
                homes.adopt(pet, "Corgi")
                homes.setEnvironment(pet, HomeEnvironment.GARDEN)
                check(homes.chooseObject(pet, "ball", true))
                check(homes.chooseObject(pet, "ball", false))
                homes.dao.getPlacements("corgi").toSet()
            }
            check(before.isNotEmpty())
            fun record(step: String, coins: Int, owned: Boolean, current: Boolean) = runBlocking {
                val home = requireNotNull(homes.dao.getHome("corgi"))
                check(home.environment == HomeEnvironment.GARDEN.name)
                check(home.desktopObject == "ball" && home.favoriteObject == "ball")
                check(homes.dao.getPlacements("corgi").toSet() == before)
                check((offer.product in themes.owned()) == owned)
                check(themes.current(pet)?.product == if (current) offer.product else null)
                check(themes.current(PetType.GINGER) == null)
                check(wallet.getCoinBalance(null) == coins)
                ledger.appendText("$step\t$coins\t$owned\t$current\t${home.environment}\t${before.size}\n")
            }
            fun MainActivity.shelf() = window.decorView.let { it as ViewGroup }.descendants
                .filterIsInstance<RoomThemeShelf>().firstOrNull { it.isShown && it.loaded }
            fun enter() {
                screen.onActivity { it.store().selectSection(StoreSection.DECORATIONS) }
                await("room tab") { a, _ ->
                    a.store().getCurrentSection() == StoreSection.DECORATIONS &&
                        a.findViewById<View>(R.id.decorList)?.isShown == true
                }
                press(R.string.room_theme_themes)
                await("trial") { a, _ -> a.shelf() != null }
            }
            fun picture(name: String, hour: Int, stage: PetStage, compare: Boolean = false) {
                await("preview $name") { a, _ ->
                    val view = a.shelf()?.descendants?.filterIsInstance<RoomThemePreview>()?.firstOrNull()
                        ?: return@await false
                    val spoken = view.contentDescription.toString()
                    val stageLabel = if (stage == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult
                    spoken.contains(a.getString(stageLabel)) && spoken.contains(a.getString(
                        if (compare) HomeEnvironment.GARDEN.title else offer.title)) &&
                        view.hour == hour && view.comparing == compare && visibleAfterScroll(view)
                }
                capture(name)
            }
            fun action(label: Int, parameter: String?, dialog: Boolean = false, twice: Boolean = false) {
                await("action $label") { a, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
                    if (dialog == (root === a.window.decorView)) return@await false
                    val text = if (parameter == null) a.getString(label) else a.getString(label, parameter)
                    val button = find(root, text) ?: return@await false
                    if (!visibleAfterScroll(button)) return@await false
                    if (!dialog && label in listOf(R.string.room_theme_apply, R.string.checkout_confirm_item)) {
                        check(button.contentDescription.toString().contains(a.getString(offer.title)))
                    }
                    check(button.performClick())
                    if (twice) button.performClick()
                    true
                }
            }
            fun confirmSummary(expected: Int, name: String) {
                await("visible theme balance $expected") { activity, _ ->
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() }
                        as? ViewGroup ?: return@await false
                    if (root === activity.window.decorView || root.isLayoutRequested) return@await false
                    val text = activity.getString(R.string.room_theme_pay, activity.coinQuantity(expected))
                    val message = root.descendants.filterIsInstance<TextView>().singleOrNull { it.text.toString() == text }
                        ?: return@await false
                    val buttons = root.descendants.filterIsInstance<Button>().filter { it.isShown }.toList()
                    buttons.size == 2 && (buttons + message).all { v ->
                        val bounds = android.graphics.Rect()
                        val layout = v.layout ?: return@all false
                        v.getGlobalVisibleRect(bounds) && bounds.width() == v.width && bounds.height() == v.height &&
                            (0 until layout.lineCount).none { layout.getEllipsisCount(it) > 0 }
                    }
                }
                capture(name)
            }
            fun home(enabled: Boolean) {
                screen.onActivity { it.navigate(PixelPalsDestination.HOME, null) }
                val wall = HomeSceneView::class.java.getDeclaredField("roomWall").apply { isAccessible = true }
                repeat(160) {
                    var ready = false
                    screen.onActivity { a ->
                        val room = a.findViewById<HomeSceneView>(R.id.companionScene)
                        ready = room != null && room.isShown && room.isPetLoaded && room.pet == pet &&
                            room.environment == HomeEnvironment.GARDEN && (wall.get(room) != null) == enabled &&
                            visibleAfterScroll(room)
                    }
                    if (ready) {
                        capture(if (enabled) "home-glass" else "home-original")
                        return
                    }
                    Thread.sleep(80)
                }
                fail("Home did not display selected wall $enabled")
            }
            var cost = ""
            var corgi = ""
            var garden = ""
            screen.onActivity { a ->
                check(a.resources.configuration.locales[0].language == args.getString("expectedLanguage"))
                check(a.resources.configuration.fontScale == args.getString("expectedScale")!!.toFloat())
                check(a.resources.configuration.screenWidthDp == 320)
                cost = a.coinQuantity(200)
                corgi = a.getString(pet.displayNameResId)
                garden = a.getString(HomeEnvironment.GARDEN.title)
            }
            enter()
            capture("shelf")
            for (stage in PetStage.entries) {
                press(if (stage == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult)
                for ((label, hour) in listOf(R.string.room_theme_morning to 9, R.string.room_theme_dusk to 18,
                        R.string.room_theme_night to 22)) {
                    press(label)
                    picture("trial-${stage.name}-$hour", hour, stage)
                }
            }
            action(R.string.room_theme_compare, garden)
            picture("garden", 22, PetStage.ADULT, true)
            press(R.string.room_theme_back)
            press(R.string.growth_stage_baby)
            press(R.string.room_theme_dusk)
            record("preview", 194, false, false)
            press(R.string.store_open_coins)
            await("theme return link") { a, s ->
                val goal = a.store().itemGoal
                goal?.id == offer.product && goal.resolve(a, s) == (a.getString(offer.title) to offer.price)
            }
            screen.recreate()
            balance(194)
            capture("earning")
            runBlocking { wallet.grantCoins(null, 6) }
            screen.onActivity { it.store().getStoreViewModel().refreshWallet() }
            balance(200)
            returnToGoal()
            picture("back", 18, PetStage.BABY)
            action(R.string.checkout_confirm_item, cost)
            confirmSummary(0, "cancel")
            action(android.R.string.cancel, null, dialog = true)
            record("cancel", 200, false, false)
            action(R.string.checkout_confirm_item, cost)
            runBlocking { wallet.grantCoins(null, 1) }
            action(R.string.checkout_confirm_item, cost, dialog = true)
            balance(201)
            record("stale", 201, false, false)
            action(R.string.checkout_confirm_item, cost)
            confirmSummary(1, "confirm")
            action(R.string.checkout_confirm_item, cost, dialog = true, twice = true)
            balance(1)
            record("purchase", 1, true, false)
            action(R.string.room_theme_apply, corgi)
            await("theme selected") { _, s -> s.activeOperation == null && s.themes.selected == offer.product }
            record("active", 1, true, true)
            capture("applied")
            home(true)
            screen.onActivity { it.navigate(PixelPalsDestination.STORE, StoreSection.DECORATIONS) }
            balance(1)
            var found = false
            screen.onActivity { found = it.store().roomTrial.pet == pet }
            if (!found) enter()
            action(R.string.room_theme_remove, garden)
            await("theme removed") { _, s -> s.activeOperation == null && s.themes.selected == null }
            record("removed", 1, true, false)
            home(false)
        }
    }

    @Test fun pilotGoalSurvivesRecreationAndPurchaseOnlyStoresTheItem() = visit(58) {
        pressExtra("touch_bloom", R.id.btnCosmeticPreview)
        press(R.string.growth_stage_baby)
        press(R.string.extra_desk_preview)
        press(R.string.extra_try_stroke)
        screen.recreate()
        press(R.string.extra_try_stroke)
        capture("bloom-desktop")
        press(R.string.extra_wish)
        press(R.string.extra_get_coins)
        capture("bloom-short")
        press(R.string.store_open_coins)
        await("saved goal") { a, s ->
            a.store().itemGoal?.id == "touch_bloom" && a.store().wishes.goal(s) == a.store().itemGoal
        }
        screen.recreate()
        balance(58)
        // Simulate the confirmed reward at the wallet boundary, without playing an ad.
        runBlocking { wallet.grantCoins(null, 6) }
        screen.onActivity { it.store().getStoreViewModel().refreshWallet() }
        balance(64)
        returnToGoal()
        capture("bloom-confirm")
        buttonsVisible(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel)
        press(R.string.extra_save, twice = true)
        balance(4)
        assertTrue(runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
        assertNull(wallet.getCosmeticEquipment("corgi").touch)
        pressExtra("touch_bloom", R.id.btnCosmeticAction)
        capture("bloom-equip")
        press(R.string.store_equip_button)
        await("equip bloom") { a, state ->
            state.equipment.touch?.id == "touch_bloom" && a.store().wishes.goal(state) == null
        }
        balance(4)
        screen.recreate()
        balance(4)
        assertEquals("touch_bloom", wallet.getCosmeticEquipment("corgi").touch?.id)
        pressExtra("touch_bloom", R.id.btnCosmeticAction)
        await("remove bloom") { _, state -> state.equipment.touch == null }
        balance(4)
    }

    private fun openAura() {
        pressExtra("aura_stars", R.id.btnCosmeticAction)
        onView(withText(R.string.store_open_coins)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click())
        await("aura goal") { a, _ -> a.store().itemGoal != null }
    }

    @Test fun previousPetRequiresConsentAndRestoresTheExactTrial() = revisitCard(last = false)

    @Test fun lastCardKeepsItsBottomEdgeWhenTheShortfallDisappears() = revisitCard(last = true)

    private fun revisitCard(last: Boolean) = visit(58, rotation = if (last) 1 else 2) {
        val id = "touch_bloom"
        val prefix = if (last) "last" else "switch"
        val position = if (last) 6 else 5
        var endGap = 0
        val wishes = ExtraWishes(context)
        pressExtra("header_NEW", R.id.storeCategoryTitle)
        await("all six new items") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            (list.adapter as? CosmeticCatalogAdapter)?.currentList?.size == 7
        }
        await("scrolled to the trial card") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            if (list.hasPendingAdapterUpdates() || list.isAnimating) return@await false
            val view = list.findViewHolderForAdapterPosition(position)?.itemView
            if (view == null) {
                list.scrollToPosition(position)
                return@await false
            }
            if (!visibleAfterScroll(view.findViewById(R.id.btnCosmeticPreview))) return@await false
            endGap = list.height - view.bottom
            !last || !list.canScrollVertically(1)
        }
        capture("$prefix-origin")
        pressExtra(id, R.id.btnCosmeticPreview)
        press(R.string.growth_stage_baby)
        press(R.string.extra_desk_preview)
        press(R.string.extra_try_stroke)
        press(R.string.extra_get_coins)
        press(R.string.store_open_coins)
        await("saved explicit goal") { a, _ -> a.store().itemGoal?.id == id }
        val origin = requireNotNull(wishes.position(PetType.CORGI, id))
        assertEquals(ExtraType.NEW, origin.type)
        assertTrue(origin.row != "header_NEW")
        screen.close()
        val selection = SelectedPetStore(context)
        selection.setPetEnabled(false)
        selection.save(PetType.GINGER)
        // The six coins simulate an already confirmed reward. No ad or billing request.
        runBlocking { wallet.grantCoins(null, 6) }
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COINS)
        ActivityScenario.launch<MainActivity>(intent).use {
            screen = it
            balance(64)
            await("optional return from Ginger") { a, s ->
                a.hasWindowFocus() && a.store().getCurrentSection() == StoreSection.COINS &&
                    s.selectedPet == PetType.GINGER && wishes.goal(s) == null && wishes.previous(s)?.id == id &&
                    a.findViewById<Button>(R.id.coinGoalReturn)?.text?.toString() == a.getString(R.string.checkout_resume)
            }
            capture("$prefix-offer")
            press(R.string.checkout_resume)
            buttonsVisible(R.string.checkout_switch_confirm, R.string.checkout_forget_return, android.R.string.cancel)
            capture("$prefix-prompt")
            press(android.R.string.cancel)
            assertEquals(PetType.GINGER, selection.load())
            assertTrue(!selection.isPetEnabled())
            balance(64)
            press(R.string.checkout_resume)
            press(R.string.checkout_switch_confirm)
            await("Corgi purchase review") { a, s ->
                val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
                a.store().getCurrentSection() == StoreSection.COSMETICS && s.selectedPet == PetType.CORGI &&
                    find(window, a.getString(R.string.checkout_extra)) != null
            }
            buttonsVisible(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel)
            device.waitForIdle(500)
            capture("$prefix-review")
            await("purchase scope and recipient reachable at large text sizes") { a, _ ->
                val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } ?: return@await false
                val message = window.findViewById<TextView>(android.R.id.message) ?: return@await false
                val text = message.text.toString()
                val scope = a.getString(R.string.extra_all_pets) + " · " + a.getString(PetType.CORGI.displayNameResId)
                val layout = message.layout ?: return@await false
                assertTrue(text.endsWith(scope))
                val first = layout.getLineForOffset(text.length - scope.length)
                val last = layout.lineCount - 1
                val bounds = android.graphics.Rect(0, message.totalPaddingTop + layout.getLineTop(first),
                    message.width, message.totalPaddingTop + layout.getLineBottom(last))
                val visible = android.graphics.Rect()
                if (message.getLocalVisibleRect(visible) && visible.contains(bounds)) return@await true
                message.requestRectangleOnScreen(bounds, true)
                false
            }
            if (!last) capture("$prefix-scope")
            buttonsVisible(R.string.extra_save, R.string.checkout_extra, android.R.string.cancel)
            press(android.R.string.cancel)
            await("filter, row and offset restored") { a, _ ->
                val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                val layout = list.layoutManager as androidx.recyclerview.widget.LinearLayoutManager
                val index = layout.findFirstVisibleItemPosition()
                val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                val row = layout.findViewByPosition(index) ?: return@await false
                val card = layout.findViewByPosition(position) ?: return@await false
                val top = (layout.getDecoratedTop(row) - list.paddingTop) / a.resources.displayMetrics.density
                // The price can lose a line after earning. At the end RecyclerView clamps
                // to the shorter list. The edge next to the buttons must not move.
                val anchored = if (last) !list.canScrollVertically(1) && list.height - card.bottom == endGap
                    else rows.getOrNull(index)?.stableId == origin.row && kotlin.math.abs(origin.topDp - top) <= 1f
                !list.isAnimating && !list.hasPendingAdapterUpdates() && rows.size == 7 &&
                    rows.getOrNull(position)?.stableId == id && anchored
            }
            capture("$prefix-restored")
            pressExtra(id, R.id.btnCosmeticPreview)
            await("Corgi baby desktop from trial") { _, _ ->
                val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                    ?: return@await false
                val room = window.descendants.filterIsInstance<ExtraFitting>().firstOrNull() ?: return@await false
                room.scene.isPetLoaded && room.scene.previewDesktop && room.pet == PetType.CORGI &&
                    room.snapshot().getString("age") == PetStage.BABY.name
            }
            capture("$prefix-trial")
            press(R.string.home_done)
            balance(64)
            assertTrue(!selection.isPetEnabled())
            assertEquals(PetType.CORGI, selection.load())
            assertNull(wishes.position(PetType.CORGI, id))
            assertTrue(!runBlocking { wallet.isCosmeticOwned("cos_touch_bloom") })
        }
    }

    @Test fun discardingAPreviousGoalPreservesWishesAndNeverUnlocksAPet() = visit(58) {
        val item = requireNotNull(com.pixelpals.app.data.catalog.CosmeticCatalog.findById(context, "touch_bloom"))
        val wishes = ExtraWishes(context)
        screen.onActivity { a ->
            val state = a.store().getStoreViewModel().uiState.value
            val locked = state.lockedPremiumPets.firstNotNullOf { it.petType }
            wishes.rememberReturn(locked, item.id)
            assertNull(wishes.previous(state))
            wishes.returned(locked, item.id)
            assertTrue(wishes.toggle(PetType.GINGER, item))
            assertNull(wishes.previous(state))
            wishes.rememberReturn(PetType.GINGER, item.id)
            assertEquals(PetType.GINGER, wishes.previous(state)?.pet)
            assertNull(wishes.previous(state.copy(ownedCosmeticIds = setOf(item.productId))))
            a.store().openCoinsTab()
        }
        press(R.string.checkout_resume)
        wishes.returned(PetType.GINGER, item.id)
        press(R.string.checkout_switch_confirm)
        balance(58)
        assertEquals(PetType.CORGI, SelectedPetStore(context).load())
        wishes.rememberReturn(PetType.GINGER, item.id)
        screen.recreate()
        press(R.string.checkout_resume)
        press(R.string.checkout_forget_return)
        await("only the reminder was removed") { a, state ->
            a.hasWindowFocus() && wishes.previous(state) == null &&
                wishes.list(state.copy(selectedPet = PetType.GINGER)) == listOf(item.id)
        }
        balance(58)
        assertEquals(PetType.CORGI, SelectedPetStore(context).load())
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
        await("restored toy dialog has focus") { activity, state ->
            val window = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() }
            val confirm = window?.findViewById<Button>(android.R.id.button1)
            state.balance == 74 && window !== activity.window.decorView && confirm?.isShown == true &&
                confirm.isEnabled && !window.isLayoutRequested
        }
        capture("toy-confirm")
        val config = context.resources.configuration
        if (config.screenHeightDp >= 480 && config.fontScale <= 1f) {
            val after = context.getString(R.string.checkout_after, context.coinQuantity(34))
            onView(withText(after)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).check(
                androidx.test.espresso.assertion.ViewAssertions.matches(
                    androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed()))
        }
        for (id in listOf(android.R.id.button1, android.R.id.button2)) {
            onView(withId(id)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).check(
                androidx.test.espresso.assertion.ViewAssertions.matches(
                    androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed()))
        }
        onView(withId(android.R.id.button1)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
            .perform(click())
        balance(34)
        capture("toy-owned")
    }

    private fun openYarn() {
        await("store ready for tab selection") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
            a.hasWindowFocus() && list.isShown && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                rows.filterIsInstance<CosmeticCatalogRow.Look>().firstOrNull()?.icon != null
        }
        capture("before-furniture")
        onView(withText(R.string.store_tab_home)).perform(click())
        capture("after-furniture")
        await("initial furniture") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
            val row = list.findViewHolderForAdapterPosition(0)?.itemView
            !list.isAnimating && row?.findViewById<com.pixelpals.app.feature.home.StoreDecorationStage>(
                R.id.decorScene)?.room?.portrait != null
        }
        device.waitForIdle(500)
        onView(withText(R.string.decoration_toys)).perform(click())
        await("yarn") { a, _ ->
            val list = a.findViewById<RecyclerView>(R.id.decorList)
            if (list.isAnimating || list.hasPendingAdapterUpdates()) return@await false
            val row = list.findViewHolderForAdapterPosition(1)?.itemView
            if (row == null) {
                list.scrollToPosition(1)
                return@await false
            }
            val title = row.findViewById<TextView>(R.id.decorTitle) ?: return@await false
            title.text == a.getString(R.string.decor_yarn) && visibleAfterScroll(title)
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
            if ("yarn" !in state.ownedDecorations || list.isAnimating || list.hasPendingAdapterUpdates()) return@await false
            val row = list.findViewHolderForAdapterPosition(1)?.itemView
            if (row == null) {
                list.scrollToPosition(1)
                return@await false
            }
            val title = row.findViewById<TextView>(R.id.decorTitle) ?: return@await false
            title.text == a.getString(R.string.decor_yarn) && visibleAfterScroll(title)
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
