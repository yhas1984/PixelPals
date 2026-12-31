package com.pixelpals.app.feature.store

import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.data.repository.PixelPalsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Two independent instrumentation invocations against a fresh disposable database. */
class WardrobeStabilityTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository: PixelPalsRepository by lazy { AppServices.repository(context) }
    private val growth: PetGrowthStore by lazy { PetGrowthStore(context) }
    private val selection: SelectedPetStore by lazy { SelectedPetStore(context) }
    private val marker by lazy { context.filesDir.resolve("wardrobe-stability.pid") }

    @Test fun purchasesSurviveProcessRestart(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
            args.getString("disposablePackage") == context.packageName && com.pixelpals.app.BuildConfig.DEBUG
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12" || collection)
        val phase = InstrumentationRegistry.getArguments().getString("wardrobePhase")
        assumeTrue(phase == "buy" || phase == "reopen")
        check(PetLook.entries.size == 24 && PetLook.entries.map { it.pet }.distinct().size == 12)
        val inventory = PetLook.entries.groupBy { it.pet }
        check(inventory.values.all { it.size == 2 } && PetLook.entries.distinctBy { it.product }.size == 24)
        if (phase == "buy") {
            check(!marker.exists() && PetLook.entries.none { repository.isCosmeticOwned(it.product) })
            for (look in PetLook.entries) verifyPurchase(look)
            marker.writeText(Process.myPid().toString())
        } else {
            check(marker.readText().toInt() != Process.myPid())
            check(selection.load() == PetLook.entries.last().pet)
            for (look in PetLook.entries.reversed()) verifyRestored(look)
        }
        check(repository.getCoinBalance(null) == PetLook.entries.last().price)
        val report = context.filesDir.resolve("catalogue-$phase.csv")
        report.writeText("pid,phase,pet,product,price,owned,equipped,stage,balance\n")
        for ((pet, looks) in inventory) {
            check(looks.single { it.equipped() } == if (phase == "buy") looks.last() else looks.first())
            check(growth.stageOf(pet) == PetStage.ADULT)
            for (look in looks) {
                check(repository.isCosmeticOwned(look.product))
                report.appendText("${Process.myPid()},$phase,$pet,${look.product},${look.price},true," +
                    "${look.equipped()},${growth.stageOf(pet)},${repository.getCoinBalance(null)}\n")
            }
        }
    }

    private suspend fun verifyPurchase(look: PetLook) {
        val pet = look.pet
        val wrongPet = PetLook.entries.first { it.pet != pet }.pet
        repository.getCatalog(pet).single { it.petType == pet }.productId?.let {
            repository.grantOwnedProduct(it, "debug_preview")
        }
        check(repository.isPetUnlocked(pet))
        selection.save(pet)
        check(growth.debugSetStage(pet, PetStage.BABY))
        check(growth.stageOf(pet) == PetStage.BABY)
        check(repository.purchaseLook(wrongPet, look) is CoinSpendResult.Failure)
        check(runCatching { repository.equipLook(pet, look, true) }.exceptionOrNull() is IllegalStateException)
        repository.grantCoins(null, look.price - 1 - repository.getCoinBalance(null))
        check(repository.purchaseLook(pet, look) == CoinSpendResult.InsufficientFunds)
        check(repository.getCoinBalance(null) == look.price - 1 && !repository.isCosmeticOwned(look.product))
        // Two charges would fit, so an insufficient balance cannot mask a duplicate debit.
        repository.grantCoins(null, look.price + 1)
        val results = racePurchases(look)
        check(results.count { it == CoinSpendResult.Purchased } == 1 &&
            results.count { it == CoinSpendResult.AlreadyOwned } == 1) { "$look duplicate purchase $results" }
        check(repository.getCoinBalance(null) == look.price) { "$look incorrect debit" }
        repository.equipLook(pet, look, true)
        check(growth.completeEvolution(pet))
        check(growth.stageOf(pet) == PetStage.ADULT && look.equipped())
        check(repository.purchaseLook(pet, look) == CoinSpendResult.AlreadyOwned)
        check(selection.load() == pet && repository.getCoinBalance(null) == look.price)
    }

    private suspend fun racePurchases(look: PetLook): List<CoinSpendResult> = coroutineScope {
        val start = CompletableDeferred<Unit>()
        val ready = List(2) { CompletableDeferred<Unit>() }
        val jobs = ready.map { gate ->
            async(Dispatchers.IO) {
                gate.complete(Unit)
                start.await()
                repository.purchaseLook(look.pet, look)
            }
        }
        ready.awaitAll()
        start.complete(Unit)
        jobs.awaitAll()
    }

    private suspend fun verifyRestored(look: PetLook) {
        val last = PetLook.allFor(look.pet).last()
        check(repository.isCosmeticOwned(look.product) && last.equipped()) { "$look lost after restart" }
        if (look != last) repository.equipLook(look.pet, look, true)
        check(growth.stageOf(look.pet) == PetStage.ADULT)
        selection.save(look.pet)
        repository.equipLook(look.pet, look, false)
        check(!look.equipped())
        repository.equipLook(look.pet, look, true)
        check(look.equipped() && selection.load() == look.pet)
        check(repository.purchaseLook(look.pet, look) == CoinSpendResult.AlreadyOwned)
        check(repository.getCoinBalance(null) == PetLook.entries.last().price)
    }
}
