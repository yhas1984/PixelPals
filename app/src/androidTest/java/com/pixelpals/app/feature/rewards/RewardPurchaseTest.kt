package com.pixelpals.app.feature.rewards

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.data.repository.CoinSpendResult
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class RewardPurchaseTest {
    @Test fun buyDuringPassKeepsTheLookAndHonoursLaterUnequip(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue(context.packageName.endsWith(".backupqarewards") ||
            com.pixelpals.app.BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
                androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        val wallet = AppServices.repository(context)
        val look = PetLook.EXPLORER
        assumeTrue(!wallet.isCosmeticOwned(look.product))
        val state = RewardCenter.status(look)
        if (state.active == null) {
            val token = requireNotNull(RewardCenter.reserve(RewardKind.LOOK, look))
            RewardCenter.deliver(token, RewardKind.LOOK)
        } else {
            assertEquals(look.product, state.active.product)
        }
        withTimeout(5_000) { while (!TrialAppearance.wears(look)) delay(25) }
        assertTrue(look.equipped())
        if (wallet.getCoinBalance(null) < look.price) wallet.grantCoins(null, look.price)
        val before = wallet.getCoinBalance(null)
        assertEquals(CoinSpendResult.Purchased, wallet.purchaseLook(look.pet, look))
        withTimeout(5_000) { while (TrialAppearance.wears(look)) delay(25) }
        assertEquals(before - look.price, wallet.getCoinBalance(null))
        assertTrue(wallet.isCosmeticOwned(look.product))
        val after = RewardCenter.status(look)
        assertNull(after.active)
        assertEquals(0L, after.remaining)
        assertFalse(after.canTryLook)
        assertTrue(look.equipped())
        wallet.equipLook(look.pet, look, false)
        RewardCenter.resume()
        delay(300)
        assertFalse(look.equipped())
        assertNull(RewardCenter.reserve(RewardKind.LOOK, look))
    }
}
