package com.pixelpals.app.feature.store

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.repository.CoinSpendResult
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Two APKs, one disposable save. Never run either step on a normal installation. */
class ProductsUpgradeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo by lazy { AppServices.repository(context) }
    private val oldBackup by lazy { File(context.filesDir, "pilot-upgrade.json") }
    private val explorer = PetLook.EXPLORER
    private val extras = listOf("tint_aqua", "aura_hearts", "float_crown")

    @Before fun isolate() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("upgrade") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
    }

    /** Use only APIs common to the pre-pilot app and the candidate in this method. */
    @Test fun beforeUpdate(): Unit = runBlocking {
        check(CosmeticCatalog.findById(context, "touch_bloom") == null)
        check(!oldBackup.exists())
        val initial = repo.getCoinBalance(null)
        val items = extras.map { requireNotNull(CosmeticCatalog.findById(context, it)) }
        val spend = explorer.price + items.take(2).sumOf { requireNotNull(it.coinPrice) }
        repo.grantCoins(null, spend + 73 - initial)
        check(repo.purchaseLook(PetType.CORGI, explorer) == CoinSpendResult.Purchased)
        repo.equipLook(PetType.CORGI, explorer, true)
        for (item in items.take(2)) {
            check(repo.purchaseCosmeticWithCoins("corgi", item.id) == CoinSpendResult.Purchased)
            repo.setEquippedCosmetic("corgi", item.id)
        }
        // A retired prop can be present in an existing inventory, never buy it again.
        repo.grantOwnedProduct(items.last().productId, "debug_preview")
        repo.setEquippedCosmetic("ginger", items.last().id)
        repo.setEquippedCosmetic("lumi", items.first().id)
        check(repo.getCoinBalance(null) == 73 && explorer.equipped())
        // AndroidJUnitRunner stops this process without any activity lifecycle. Drain pending
        // apply() writes before the immediate package replacement on the next line of the script.
        check(context.getSharedPreferences("pixelpals_cosmetics", 0).edit().commit())
        check(repo.getCosmeticEquipment("corgi").tint?.id == extras.first())
        check(repo.getCosmeticEquipment("corgi").animated?.id == extras[1])
        oldBackup.writeText(ProgressBackupCodec.encode(ProgressBackupManager(context).snapshot()))
    }

    /** Separate runner invocations deliberately leave no Activity stop in between. */
    @Test fun equipAndExit(): Unit = runBlocking {
        check(oldBackup.exists() && CosmeticCatalog.findById(context, "touch_bloom") != null)
        check(repo.getCoinBalance(null) == 73)
        repo.grantCoins(null, 160)
        for (id in listOf("touch_bloom", "trail_comet")) {
            check(repo.purchaseCosmeticWithCoins("corgi", id) == CoinSpendResult.Purchased)
            repo.setEquippedCosmetic("corgi", id)
        }
    }

    @Test fun afterColdStart(): Unit = runBlocking {
        check(oldBackup.exists())
        check(repo.getCoinBalance(null) == 73)
        val equipped = repo.getCosmeticEquipment("corgi")
        for (id in extras.take(2) + listOf("touch_bloom", "trail_comet")) {
            check(repo.isCosmeticOwned(requireNotNull(CosmeticCatalog.findById(context, id)).productId))
            check(id in equipped) { "Lost $id on immediate process exit" }
        }
        check(repo.getCosmeticEquipment("ginger").animated?.id == extras.last())
    }

    @Test fun afterUpdate(): Unit = runBlocking {
        check(CosmeticCatalog.findById(context, "touch_bloom") != null)
        check(oldBackup.exists())
        suspend fun assertProfile(step: String) {
            check(repo.getCoinBalance(null) == 73 && repo.isCosmeticOwned(explorer.product))
            for (id in extras) {
                val item = requireNotNull(CosmeticCatalog.findById(context, id))
                check(repo.isCosmeticOwned(item.productId))
                check(repo.purchaseCosmeticWithCoins("ginger", id) == CoinSpendResult.AlreadyOwned)
            }
            check(repo.getCoinBalance(null) == 73 && explorer.equipped())
            val corgi = repo.getCosmeticEquipment("corgi")
            check(corgi.tint?.id == extras.first() && corgi.animated?.id == extras[1]) {
                "$step tint=${corgi.tint?.id}, aura=${corgi.animated?.id}"
            }
            check(corgi.touch == null && corgi.trail == null && corgi.visible(true).tint == null)
            check(repo.getCosmeticEquipment("ginger").animated?.id == extras.last())
            check(repo.getCosmeticEquipment("lumi").tint?.id == extras.first())
            check(!repo.isCosmeticOwned("cos_touch_bloom"))
        }
        assertProfile("upgrade")
        val previous = requireNotNull(ProgressBackupCodec.decode(oldBackup.readText()))
        for (id in listOf("corgi", "ginger", "lumi")) repo.setEquippedCosmetic(id, null)
        ProgressBackupManager(context).restore(previous)
        assertProfile("restore")
        repo.equipLook(PetType.CORGI, explorer, false)
        check(repo.getCosmeticEquipment("corgi").visible(explorer.equipped()).tint?.id == extras.first())
        check(repo.getCoinBalance(null) == 73)
    }
}
