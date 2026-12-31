package com.pixelpals.app.data.repository

import androidx.room.withTransaction
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.WardrobeIndex
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.OwnedProductEntity
import com.pixelpals.app.database.PetBondEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal fun isEligibleEntitlement(product: OwnedProductEntity): Boolean =
    BuildConfig.DEBUG || product.source !in setOf("debug_preview", "preview_unlock")

/** One wallet row and one entitlement per product, independent of the selected appearance. */
internal class CoinInventory(
    private val db: AppDatabase,
    private val wallet: suspend () -> PetBondEntity,
) {
    /** Resolve ownership and kind from one row. A concurrent confirmation can commit between queries. */
    suspend fun existing(product: String, type: String? = null): CoinSpendResult? =
        db.ownedProductDao().getByProductId(product)?.takeIf(::isEligibleEntitlement)?.let {
            if (type == null || type == it.productType) CoinSpendResult.AlreadyOwned
            else CoinSpendResult.Failure("product_type")
        }

    suspend fun owns(product: String, type: String? = null): Boolean =
        existing(product, type) == CoinSpendResult.AlreadyOwned

    suspend fun purchase(
        product: String,
        type: String,
        price: Int,
        quote: CoinQuote?,
        requireMatchingType: Boolean = false,
    ): CoinSpendResult {
        require(product.isNotBlank() && price >= 0)
        return db.withTransaction {
            // Older grants of looks and cosmetics can carry a generic type. Keep recognising their IDs.
            existing(product, type.takeIf { requireMatchingType })?.let { return@withTransaction it }
            val balance = wallet()
            if (quote != null && quote != CoinQuote(balance.softCurrency, price)) {
                return@withTransaction CoinSpendResult.QuoteChanged
            }
            if (balance.softCurrency < price) return@withTransaction CoinSpendResult.InsufficientFunds
            db.petBondDao().upsert(balance.copy(softCurrency = balance.softCurrency - price))
            db.ownedProductDao().upsert(OwnedProductEntity(
                productId = product,
                productType = type,
                source = "soft_currency",
                purchasedAt = System.currentTimeMillis(),
            ))
            CoinSpendResult.Purchased
        }
    }
}

/** Resolve the species, price and artwork from the same entry before touching the wallet. */
internal class WardrobeCheckout<T : Any>(
    private val catalogue: WardrobeIndex<T>,
    private val price: (T) -> Int,
    private val inventory: CoinInventory,
) {
    suspend fun purchase(
        pet: PetType,
        product: String,
        quote: CoinQuote?,
        prepare: suspend (T) -> Boolean,
        onPass: (T) -> Boolean,
        keepAfterPass: ((T) -> Unit)?,
        refreshPass: () -> Unit,
    ): CoinSpendResult {
        val item = catalogue.resolve(pet, product) ?: return CoinSpendResult.Failure("species")
        if (inventory.owns(product)) return CoinSpendResult.AlreadyOwned
        if (!prepare(item)) return CoinSpendResult.Failure("artwork")
        val duringPass = onPass(item)
        // Once confirmed, finishing a pass must survive the fitting dialog closing.
        return withContext(NonCancellable + Dispatchers.IO) {
            val result = inventory.purchase(product, "look", price(item), quote)
            if (!duringPass || result != CoinSpendResult.Purchased) return@withContext result
            try {
                keepAfterPass?.invoke(item)
                result
            } catch (_: Exception) {
                // Storage rejected the selection. Room already committed the entitlement.
                CoinSpendResult.PurchasedUnequipped
            } finally {
                refreshPass()
            }
        }
    }
}
