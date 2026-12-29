package com.pixelpals.app.feature.store.billing

import android.app.Activity

interface BillingRepository {
    suspend fun prefetch(productIds: List<String>): ProductCatalogResult
    fun launchPurchase(activity: Activity, productId: String, onFinished: (PurchaseResult) -> Unit = {})
    suspend fun reconcilePurchases(): RestoreResult

    /** Product IDs only. Neither a pending receipt nor an interrupted checkout grants currency. */
    fun pendingProductIds(): Set<String> = emptySet()

    /**
     * Notifica compras que terminan fuera de [launchPurchase]: por ejemplo, una
     * compra PENDING que se completa cuando la petición ya se resolvió como
     * [PurchaseResult.Pending], o una actualización que llega después de que el
     * watchdog agotó su espera.
     *
     * El consumidor debe refrescar su estado, pero no tratar este evento como
     * una segunda respuesta del callback de [launchPurchase] (ese callback se
     * invoca como máximo una vez). Las implementaciones sin compras tardías
     * pueden conservar el no-op por defecto.
     */
    fun setLatePurchaseListener(listener: ((PurchaseResult) -> Unit)?) {}
}

sealed interface ProductCatalogResult {
    data class Available(
        val prices: Map<String, String>,
        val missingProductIds: Set<String> = emptySet(),
    ) : ProductCatalogResult
    data class Unavailable(val reason: String) : ProductCatalogResult
    data class Failure(val reason: String) : ProductCatalogResult
}

sealed interface PurchaseResult {
    data object Success : PurchaseResult
    data object Cancelled : PurchaseResult
    data object Pending : PurchaseResult
    data object Unavailable : PurchaseResult
    data class Failure(val reason: String) : PurchaseResult
}

sealed interface RestoreResult {
    data class Restored(val count: Int) : RestoreResult
    data object NothingToRestore : RestoreResult
    /** Hay compras PENDING o liquidaciones pendientes; Play las resolverá después. */
    data object Pending : RestoreResult
    data object Unavailable : RestoreResult
    data class Failure(val reason: String) : RestoreResult
}
