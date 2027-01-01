package com.pixelpals.app.feature.store

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import org.hamcrest.Matchers.allOf
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.android.material.button.MaterialButton
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.ConsentAccess
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.RewardRecord
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.rewards.*
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import com.pixelpals.app.status.CareAction
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class CoinSectionsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val wallet by lazy { AppServices.repository(context) }
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private lateinit var screen: ActivityScenario<MainActivity>

    @Before fun isolate() {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.debug.backupqarewards")
        CompanionPreferences(context).hasSeenIntroduction = true
        SelectedPetStore(context).save(PetType.CORGI)
    }

    private fun MainActivity.store(): StoreFragment =
        supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment

    private fun MainActivity.panel(): RewardPanel =
        findViewById<FrameLayout>(R.id.rewardContainer).getChildAt(0) as RewardPanel

    private fun await(label: String, timeout: Int = 150, predicate: (MainActivity) -> Boolean) {
        repeat(timeout) {
            var ready = false
            screen.onActivity { ready = predicate(it) }
            if (ready) return
            Thread.sleep(80)
        }
        fail("Timeout waiting for $label")
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("storeScreenshots") != "true") return
        Thread.sleep(480)
        assertEquals(context.packageName, device.currentPackageName)
        val folder = File(context.getExternalFilesDir(null), "coins").apply { mkdirs() }
        assertTrue(device.takeScreenshot(File(folder, "$name.png")))
    }

    private fun visit(start: Int = 194, expected: Int = start, block: () -> Unit): Unit = runBlocking {
        wallet.applyCareAction(PetType.CORGI, CareAction.CHECK_IN)
        wallet.applyCareAction(PetType.CORGI, CareAction.FEED)
        val before = wallet.getCoinBalance(null)
        wallet.grantCoins(null, start - before)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        screen = ActivityScenario.launch(intent)
        try {
            await("wallet") { it.findViewById<TextView>(R.id.txtStoreWallet)?.text?.toString() == start.toString() }
            block()
            assertEquals(expected, wallet.getCoinBalance(null))
        } finally {
            screen.close()
            wallet.grantCoins(null, before - wallet.getCoinBalance(null))
        }
    }

    private fun awaitEarning() {
        await("progress") {
            val label = it.findViewById<TextView>(R.id.dailyProgressLabel)
            label?.isShown == true && label.text.contains("22") && label.text.contains("36") &&
                it.store().rewardAds.offers.value.status != null && !it.store().getStoreViewModel().uiState.value.isRefreshing
        }
    }

    @Test fun switchSectionsWithoutSpendingAndReturnFromBothOrigins() = visit {
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        screen.onActivity {
            assertFalse(it.findViewById<View>(R.id.buyContent).isShown)
            assertFalse(it.findViewById<View>(R.id.coinGoal).isShown)
            assertEquals(0, it.findViewById<android.view.ViewGroup>(R.id.dailyDetails).childCount)
            assertEquals(CoinCatalogState.NotRequested, it.store().getStoreViewModel().uiState.value.coinCatalogState)
        }
        capture("earn-basic")
        onView(withId(R.id.dailyProgressLabel)).perform(click())
        capture("daily")
        screen.onActivity {
            val details = it.findViewById<android.view.ViewGroup>(R.id.dailyDetails)
            assertTrue(details.isShown)
            assertTrue(details.childCount > 1)
        }
        onView(withId(R.id.dailyProgressLabel)).perform(click())
        onView(withId(R.id.inviteRewardAction)).perform(click())
        capture("invite")
        pressBack()
        onView(withId(R.id.buyCoins)).perform(click())
        await("packs") { it.store().getStoreViewModel().uiState.value.coinCatalogState is CoinCatalogState.Available }
        capture("buy")
        screen.recreate()
        await("buy after recreation") { it.findViewById<View>(R.id.coinList)?.isShown == true }
        screen.onActivity { assertFalse(it.findViewById<View>(R.id.earnContent).isShown) }
        onView(withText(R.string.store_tab_home)).perform(click())
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        screen.onActivity { assertTrue(it.findViewById<View>(R.id.earnCoins).isSelected) }
    }

    /** Simulate the informational state only. The real ad manager still rejects all requests without consent. */
    @Test fun earnEntriesLeadToEarningWithoutLoadingOrPlayingAds() = visit {
        assumeTrue(!BuildConfig.UMP_FLOW_ENABLED)
        val amount = RewardKind.COINS.amount
        fun verifyEntry(button: Button) {
            assertEquals(button.context.getString(R.string.video_entry, amount), button.text.toString())
            assertEquals(button.context.getString(R.string.video_entry_description, amount), button.contentDescription)
            assertNotNull(button.compoundDrawablesRelative[0])
        }
        screen.onActivity { activity ->
            val store = activity.store()
            assertFalse(activity.findViewById<View>(R.id.coinVideoEntry).isShown)
            store.setVideoAvailable(true)
            verifyEntry(activity.findViewById(R.id.coinVideoEntry))
            assertEquals(activity.getString(R.string.extra_gap_after, amount, 0), store.earningHint(amount))
            assertEquals(activity.getString(R.string.extra_gap_more, amount, 2), store.earningHint(amount + 2))
        }
        captureContent("store")
        onView(withId(R.id.coinVideoEntry)).perform(click())
        awaitEarning()
        screen.onActivity {
            assertFalse(it.findViewById<View>(R.id.coinVideoEntry).isShown)
            assertNull(it.store().rewardAds.offers.value.loading)
            assertFalse(it.store().rewardAds.offers.value.presenting)
            val open = RewardStatus(false, 0, false, 0, 0, 0, null, false, true)
            it.panel().render(it.store().getStoreViewModel().uiState.value, OfferState(open, setOf(RewardKind.COINS)))
        }
        captureContent("earn")
        onView(withId(R.id.buyCoins)).perform(click())
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        onView(withId(R.id.buyCoins)).perform(click())
        runBlocking { AppServices.companions(context).ensureHome(PetType.CORGI) }
        CompanionPreferences(context).finishFirstHome()
        screen.onActivity { it.navigate(PixelPalsDestination.HOME) }
        await("home action") { activity ->
            val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                as? com.pixelpals.app.feature.home.LivingHomeFragment ?: return@await false
            if (!home.isResumed) return@await false
            home.setVideoAvailable(true)
            val button = activity.findViewById<Button>(R.id.homeCoinVideo)
            button?.isShown == true &&
                activity.findViewById<com.pixelpals.app.feature.home.HomeSceneView>(R.id.companionScene)?.isPetLoaded == true
        }
        screen.onActivity { verifyEntry(it.findViewById(R.id.homeCoinVideo)) }
        captureContent("home")
        screen.onActivity { check(it.findViewById<Button>(R.id.homeCoinVideo).performClick()) }
        awaitEarning()
        screen.onActivity {
            assertTrue(it.findViewById<View>(R.id.earnCoins).isSelected)
            assertNull(it.store().rewardAds.offers.value.loading)
            assertFalse(it.store().rewardAds.offers.value.presenting)
            assertFalse(com.pixelpals.app.PetService.isRewardAdActive)
        }
    }

    private fun captureContent(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureContent") != "true") return
        Thread.sleep(500)
        lateinit var bitmap: android.graphics.Bitmap
        screen.onActivity {
            val view = it.findViewById<View>(R.id.rootContent)
            bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
        }
        File(context.cacheDir, "$name.png").outputStream().use {
            check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    @Test fun selectedGoalAndRewardStates() = visit {
        screen.onActivity {
            it.store().goal = PetLook.EXPLORER to PetStage.ADULT
            it.store().openCoinsTab()
        }
        awaitEarning()
        await("goal") { it.findViewById<View>(R.id.coinGoal).isShown }
        onView(withId(R.id.buyCoins)).perform(click())
        await("catalog") { it.store().getStoreViewModel().uiState.value.coinCatalogState is CoinCatalogState.Available }
        capture("buy-goal")
        screen.recreate()
        await("return goal after recreation") { activity ->
            val title: String = activity.getString(PetLook.EXPLORER.title)
            activity.findViewById<View>(R.id.coinList)?.isShown == true &&
                activity.findViewById<TextView>(R.id.coinGoalLabel)?.text?.contains(title) == true
        }
        onView(withId(R.id.earnCoins)).perform(click())
        val status = RewardStatus(false, 0, false, 0, 0, 0, null, false, true)
        val ads = OfferState(status, setOf(RewardKind.COINS, RewardKind.LOOK, RewardKind.AURORA))
        showFixture("earn", ads)
        screen.onActivity {
            val button = it.findViewById<MaterialButton>(R.id.coinRewardAction)
            val coins = it.coinRewardLabel(RewardKind.COINS.amount)
            assertEquals(it.getString(R.string.reward_watch, coins), button.text.toString())
            assertNotNull(button.icon)
            assertTrue(button.isEnabled)
            assertFalse(it.store().rewardAds.offers.value.presenting)
        }
        showFixture("opening", ads.copy(loading = RewardKind.COINS))
        screen.onActivity {
            val button = it.findViewById<MaterialButton>(R.id.coinRewardAction)
            assertFalse(button.isEnabled)
            assertEquals(it.getString(R.string.reward_loading), button.text.toString())
        }
        showFixture("unavailable", ads.copy(failed = RewardKind.COINS))
        showFixture("cooldown", ads.copy(status = status.copy(coinVideosEarned = 1, pause = 5 * MINUTE, invited = true)))
        screen.onActivity {
            assertFalse(it.findViewById<View>(R.id.coinRewardAction).isShown)
            assertFalse(it.findViewById<View>(R.id.inviteRewardAction).contentDescription.contains("+10"))
        }
        val record = RewardRecord("demo", "experience:1", 1, "LOOK", PetLook.EXPLORER.product, 30,
            state = "PAID", wall = 0, elapsed = 0, boot = 1)
        showFixture("active", ads.copy(status = status.copy(experienceTaken = true, remaining = 17 * MINUTE, active = record)), bottom = true)
        showFixture("passes", ads, expand = true)
        screen.onActivity {
            assertNotNull(it.findViewById<MaterialButton>(R.id.passLookAction).icon)
            assertNotNull(it.findViewById<MaterialButton>(R.id.passAuroraAction).icon)
        }
    }

    /** Exercise the real widgets with deterministic availability. No SDK callbacks or ad requests. */
    private fun showFixture(name: String, state: OfferState, expand: Boolean = false, bottom: Boolean = expand) {
        screen.onActivity {
            val panel = it.panel()
            panel.render(it.store().getStoreViewModel().uiState.value, state)
            panel.expanded = expand
            val scroll = it.findViewById<NestedScrollView>(R.id.coinScroll)
            scroll.post { scroll.scrollTo(0, if (bottom) scroll.getChildAt(0).height else 0) }
        }
        capture(name)
    }

    @Test fun insufficientFundsKeepTheSelectedExtraAndDecorationInBothSections() = visit(start = 34) {
        await("aura") {
            val list = it.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
            val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
            val first = rows.filterIsInstance<CosmeticCatalogRow.Item>().firstOrNull()
            first?.portrait != null && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                list.hasWindowFocus() && !it.store().getStoreViewModel().uiState.value.isRefreshing &&
                it.findViewById<View>(R.id.btnCosmeticAction)?.isShown == true
        }
        // Centre the intended row even when a video shortcut or a larger font moves it below the fold.
        screen.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.storeList)
            val index = (list.adapter as CosmeticCatalogAdapter).currentList.indexOfFirst { it is CosmeticCatalogRow.Item }
            (list.layoutManager as androidx.recyclerview.widget.LinearLayoutManager).scrollToPositionWithOffset(index, 0)
        }
        await("first aura ready") { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.storeList)
            !list.isLayoutRequested && !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                list.scrollState == RecyclerView.SCROLL_STATE_IDLE && list.hasWindowFocus()
        }
        onView(allOf(withId(R.id.btnCosmeticAction), isDisplayed(),
            androidx.test.espresso.matcher.ViewMatchers.withContentDescription(
                org.hamcrest.Matchers.containsString(requireNotNull(
                    com.pixelpals.app.data.catalog.CosmeticCatalog.findById(context, "aura_stars")).displayName)))).perform(click())
        onView(withText(R.string.store_open_coins)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click())
        verifyTarget("aura", StoreSection.COSMETICS, "26")
        onView(withText(R.string.store_tab_home)).perform(click())
        await("initial furniture") {
            val list = it.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
            val row = list.findViewHolderForAdapterPosition(0)?.itemView
            it.store().getCurrentSection() == StoreSection.DECORATIONS && !list.isAnimating &&
                row?.findViewById<com.pixelpals.app.feature.home.StoreDecorationStage>(R.id.decorScene)?.room?.portrait != null
        }
        onView(withText(R.string.decoration_toys)).perform(click())
        await("toy rows") {
            val list = it.findViewById<RecyclerView>(R.id.decorList)
            !list.isAnimating && !list.hasPendingAdapterUpdates() &&
                list.findViewHolderForAdapterPosition(1)?.itemView?.findViewById<TextView>(R.id.decorTitle)?.text ==
                    it.getString(R.string.decor_yarn)
        }
        onView(withText(R.string.decor_yarn)).perform(click())
        onView(withText(R.string.store_open_coins)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click())
        verifyTarget("yarn", StoreSection.DECORATIONS, "6")
        await("return to filtered toys") {
            it.findViewById<RecyclerView>(R.id.decorList)?.findViewHolderForAdapterPosition(1)
                ?.itemView?.findViewById<TextView>(R.id.decorTitle)?.text == it.getString(R.string.decor_yarn)
        }
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        screen.onActivity { assertFalse(it.findViewById<View>(R.id.coinGoal).isShown) }
    }

    private fun verifyTarget(name: String, origin: StoreSection, gap: String) {
        awaitEarning()
        await("goal $name") {
            it.findViewById<TextView>(R.id.coinGoalLabel).text.contains(gap) && it.store().itemGoal?.origin == origin
        }
        capture("goal-$name")
        onView(withId(R.id.buyCoins)).perform(click())
        screen.recreate()
        await("restored goal $name") {
            it.findViewById<View>(R.id.coinGoalReturn)?.let { button -> button.isShown && button.isEnabled } == true
        }
        screen.onActivity {
            assertTrue(it.findViewById<TextView>(R.id.coinGoalLabel).text.contains(gap))
            assertTrue(it.findViewById<View>(R.id.coinGoalReturn).isShown)
        }
        onView(withId(R.id.coinGoalReturn)).perform(click())
        await("back to $origin") { it.store().getCurrentSection() == origin }
        onView(withId(android.R.id.button1)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
            withText(R.string.store_open_coins)))
        capture("return-$name")
        pressBack()
    }

    @Test fun unavailablePricesShowRetryAndNeverInventAPlayPrice() = visit {
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        onView(withId(R.id.buyCoins)).perform(click())
        await("catalog") { it.store().getStoreViewModel().uiState.value.coinCatalogState is CoinCatalogState.Available }
        screen.onActivity {
            // Seed the state itself so a synchronous retry can emit the original prices again.
            val model = it.store().getStoreViewModel()
            @Suppress("UNCHECKED_CAST")
            val states = StoreViewModel::class.java.getDeclaredField("mutableUiState")
                .apply { isAccessible = true }.get(model) as kotlinx.coroutines.flow.MutableStateFlow<StoreUiState>
            states.value = states.value.copy(coinCatalogState = CoinCatalogState.Unavailable("offline"))
        }
        await("no prices") {
            val list = it.findViewById<RecyclerView>(R.id.coinList)
            val rows = (list.adapter as CoinPackAdapter).currentList
            rows.size == 4 && rows.all { row -> !row.isEnabled && row.formattedPrice == null } &&
                it.findViewById<View>(R.id.coinCatalogRetry).isShown && !list.isAnimating
        }
        capture("offline")
        onView(withId(R.id.coinCatalogRetry)).perform(click())
        await("prices restored") {
            val list = it.findViewById<RecyclerView>(R.id.coinList)
            (list.adapter as CoinPackAdapter).currentList.count { row -> row.isEnabled } == 4
        }
    }

    @Test fun privacyRetryIsSeparateFromVideoAndNeverOverridesTheDailyLimit() = visit {
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        screen.onActivity { activity ->
            val store: StoreFragment = activity.store()
            val panel: RewardPanel = activity.panel()
            val state: StoreUiState = store.getStoreViewModel().uiState.value
            val privacy: Button = panel.findViewById(R.id.coinPrivacyAction)
            val video: Button = panel.findViewById(R.id.coinRewardAction)
            val status = RewardStatus(false, 0, false, 0, 0, 0, null, false, true)
            val retry = OfferState(status, access = ConsentAccess.RETRY)
            panel.render(state, retry)
            assertTrue(privacy.isShown && privacy.isEnabled)
            assertEquals(activity.getString(R.string.store_retry), privacy.text.toString())
            assertFalse(video.isShown)
            panel.render(state, retry.copy(access = ConsentAccess.OPTIONS))
            assertEquals(activity.getString(R.string.store_privacy_options), privacy.text.toString())
            for (blocked in listOf(
                retry.copy(offline = true), retry.copy(otherFlow = true),
                retry.copy(status = status.copy(coinVideosEarned = DAILY_COIN_VIDEOS)),
                retry.copy(status = status.copy(pause = MINUTE)),
                retry.copy(access = ConsentAccess.CHECKING), retry.copy(access = ConsentAccess.RESTRICTED)
            )) {
                panel.render(state, blocked)
                assertFalse(privacy.isShown || video.isShown)
            }
            val available = OfferState(status, setOf(RewardKind.COINS), access = ConsentAccess.READY)
            panel.render(state, available)
            assertTrue(video.isShown && video.isEnabled)
            assertFalse(privacy.isShown)
            for (reason in VideoFailure.entries) {
                panel.render(state, available.copy(failed = RewardKind.COINS, coinFailure = reason))
                assertFalse(privacy.isShown || video.isShown)
            }
            assertNull(store.rewardAds.offers.value.loading)
            assertFalse(store.rewardAds.offers.value.presenting)
        }
    }

    @Test fun dailyProgressPausesBetweenRewardsAndShowsTheTotalAtTheLimit() = visit {
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        val open = RewardStatus(false, 0, false, 0, 0, 0, null, false, true)
        val ads = OfferState(open, setOf(RewardKind.COINS), access = ConsentAccess.READY)
        fun checkOffer(name: String, status: RewardStatus, expected: String, available: Boolean) {
            showFixture(name, ads.copy(status = status))
            screen.onActivity { activity ->
                val labels = arrayListOf<View>()
                activity.panel().findViewsWithText(labels, expected, View.FIND_VIEWS_WITH_TEXT)
                assertTrue(expected, labels.any { it.isShown })
                assertEquals(available, activity.findViewById<View>(R.id.coinRewardAction).isShown)
                assertFalse(activity.findViewById<View>(R.id.coinPrivacyAction).isShown)
            }
        }
        for (earned in 0 until DAILY_COIN_VIDEOS) {
            val partial = open.copy(coinVideosEarned = earned)
            if (earned > 0) {
                checkOffer("wait-$earned", partial.copy(pause = AD_PAUSE),
                    context.getString(R.string.coin_video_pause, earned, DAILY_COIN_VIDEOS, AD_PAUSE / MINUTE), false)
            }
            checkOffer("offer-$earned", partial,
                context.getString(R.string.coin_video_label, earned, DAILY_COIN_VIDEOS), true)
        }
        val total = context.coinRewardLabel(DAILY_COIN_VIDEOS * RewardKind.COINS.amount)
        checkOffer("complete", open.copy(coinVideosEarned = DAILY_COIN_VIDEOS, pause = AD_PAUSE),
            context.getString(R.string.coin_video_total, total), false)
    }

    @Test fun openingEarnAloneNeverRequestsAVideo() = visit {
        val before = runBlocking { RewardCenter.videos.snapshot().attempts }
        openSampleOffer()
        screen.onActivity {
            val offers = it.store().rewardAds.offers.value
            assertNull(offers.loading)
            assertFalse(offers.presenting)
            assertFalse(com.pixelpals.app.PetService.isRewardAdActive)
        }
        assertEquals(before, runBlocking { RewardCenter.videos.snapshot().attempts })
    }

    @Test fun switchingToBuyCancelsThePendingVideo() {
        assumeTrue(BuildConfig.UMP_FLOW_ENABLED && InstrumentationRegistry.getArguments().getString("watchSample") == "true")
        visit {
            assertTrue(openSampleOffer())
            screen.onActivity { activity ->
                // Navigate in the same main-thread turn, before the SDK can finish loading.
                val offers = activity.store().rewardAds.offers
                assertTrue(activity.findViewById<View>(R.id.coinRewardAction).performClick())
                assertEquals(RewardKind.COINS, offers.value.loading)
                assertTrue(activity.findViewById<View>(R.id.buyCoins).performClick())
                assertNull(offers.value.loading)
                assertFalse(offers.value.presenting)
            }
            await("buy after cancelling") { it.findViewById<View>(R.id.buyContent).isShown }
            onView(withId(R.id.earnCoins)).perform(click())
            await("fresh opt-in") {
                val offers = it.store().rewardAds.offers.value
                offers.loading == null && !offers.presenting && offers.status?.coinVideosEarned == 0 &&
                    it.findViewById<Button>(R.id.coinRewardAction).let { button -> button.isShown && button.isEnabled }
            }
            assertFalse(com.pixelpals.app.PetService.isRewardAdActive)
            val row = runBlocking { RewardCenter.videos.snapshot().attempts.first() }
            assertEquals(VideoStep.CANCELLED, row.outcome)
            assertFalse(VideoStep.SHOWN in row || VideoStep.EARNED in row || VideoStep.PAID in row)
            assertFalse(row.marks.any { it.step.error })
            report("cancelled=true requested=${VideoStep.REQUEST in row}")
        }
    }

    @Test fun earnWithGoogleSample() {
        assumeTrue(BuildConfig.UMP_FLOW_ENABLED && InstrumentationRegistry.getArguments().getString("watchSample") == "true")
        visit(expected = 194 + RewardKind.COINS.amount) {
            assertTrue(openSampleOffer())
            assertEquals(194, runBlocking { wallet.getCoinBalance(null) })
            onView(withId(R.id.coinRewardAction)).perform(click())
            runBlocking {
                kotlinx.coroutines.withTimeout(25_000) {
                    while (!com.pixelpals.app.PetService.isRewardAdActive) kotlinx.coroutines.delay(80)
                }
            }
            report("showing=true")
            runBlocking {
                kotlinx.coroutines.withTimeout(75_000) {
                    while (wallet.getCoinBalance(null) != 200) kotlinx.coroutines.delay(200)
                }
            }
            report("earned=6")
            Thread.sleep(1500)
            if (com.pixelpals.app.PetService.isRewardAdActive && device.currentPackageName == context.packageName) {
                device.pressBack()
            }
            await("back to earning", 600) {
                !com.pixelpals.app.PetService.isRewardAdActive && it.store().isResumed &&
                    it.store().rewardAds.offers.value.status?.let { status -> status.coinVideosEarned == 1 && status.pause > 0 } == true &&
                    it.findViewById<TextView>(R.id.txtStoreWallet).text.toString() == "200"
            }
            capture("sdk-earned")
            val stats = runBlocking { RewardCenter.videos.snapshot() }
            val row = stats.attempts.first()
            assertEquals(RewardKind.COINS, row.kind)
            assertFalse(row.fitting)
            assertEquals(VideoStep.PAID, row.outcome)
            assertEquals(6, row.amount)
            for (step in listOf(VideoStep.TAP, VideoStep.REQUEST, VideoStep.LOADED, VideoStep.RESERVED,
                VideoStep.SHOW, VideoStep.SHOWN, VideoStep.IMPRESSION, VideoStep.EARNED, VideoStep.CONFIRMED,
                VideoStep.PAID, VideoStep.CLOSED)) {
                assertEquals(step.name, 1, row.marks.count { it.step == step })
            }
            assertFalse(VideoStep.CANCELLED in row)
            assertFalse(row.marks.any { it.step.error })
            val json = stats.report()
            assertFalse(json.contains(requireNotNull(row.receipt)))
            report("steps=" + row.marks.joinToString { it.step.name })
            if (InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") {
                File(context.getExternalFilesDir(null), "coins/rewards.json").writeText(json)
            }
        }
    }

    private fun openSampleOffer(): Boolean {
        assumeTrue(BuildConfig.UMP_FLOW_ENABLED)
        onView(withId(R.id.storeWalletCard)).perform(click())
        awaitEarning()
        val consent = GoogleMobileAdsConsentManager.getInstance(context)
        await("consent result", 1000) { !consent.isGatheringConsent }
        Thread.sleep(800)
        var canWatch = false
        screen.onActivity {
            val offers = it.store().rewardAds.offers.value
            assertNull(offers.loading)
            canWatch = RewardKind.COINS in offers.enabled && offers.status?.allows(RewardKind.COINS) == true
            report("resolved=${consent.isConsentResolved} allowed=${consent.canLoadAds} available=$canWatch")
            if (canWatch) {
                assertTrue(it.findViewById<View>(R.id.coinRewardAction).isShown)
                assertFalse(it.findViewById<View>(R.id.coinVideoEntry).isShown)
            }
        }
        capture("sdk-earn")
        return canWatch
    }

    private fun report(value: String) {
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "\nSample $value\n") })
    }
}
