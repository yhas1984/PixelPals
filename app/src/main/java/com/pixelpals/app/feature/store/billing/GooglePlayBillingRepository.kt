package com.pixelpals.app.feature.store.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.data.repository.PixelPalsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class GooglePlayBillingRepository(
    context: Context,
    private val repository: PixelPalsRepository,
    private val analytics: AnalyticsTracker,
    private val signatureVerifier: PurchaseSignatureVerifier =
        PurchaseSignatureVerifier(BuildConfig.PLAY_BILLING_PUBLIC_KEY),
) : BillingRepository, PurchasesUpdatedListener {

    companion object {
        private const val BILLING_TIMEOUT_MS = 10_000L
        private val ALLOWED_PRODUCT_IDS = setOf(
            // Premium pets remain supported for already-configured products.
            "pet_angel_premium",
            "pet_diablillo_premium",
            "pet_yuki_premium",
            "pet_piru_premium",
            "pet_taro_premium",
            "pet_menta_premium",
            "pet_tela_premium",
            "pet_lumi_premium",
            // Consumable coin packs.
            "coins_small",
            "coins_medium",
            "coins_large",
            "coins_mega",
        )
    }

    private data class CachedProduct(
        val details: ProductDetails,
        val offerToken: String,
        val formattedPrice: String,
    )

    private data class PurchaseProcessingResult(
        val eligible: Boolean,
        val newlyGranted: Int,
        val processingFailed: Boolean = false,
        val signatureRejected: Boolean = false,
    )

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()
    private val productCache = mutableMapOf<String, CachedProduct>()
    private var purchaseCallbackToken = 0
    private var purchaseInProgress = false
    private var activeProductId: String? = null
    private var onPurchaseFinished: ((PurchaseResult) -> Unit)? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    override suspend fun prefetch(productIds: List<String>): ProductCatalogResult {
        val whitelisted = productIds.distinct().filter(ALLOWED_PRODUCT_IDS::contains)
        if (whitelisted.isEmpty()) return ProductCatalogResult.Unavailable("No hay productos configurados")
        if (!signatureVerifier.isConfigured) {
            return ProductCatalogResult.Unavailable(
                appContext.getString(R.string.store_purchase_verification_unavailable),
            )
        }

        val setup = withTimeoutOrNull(BILLING_TIMEOUT_MS) { ensureConnected() }
            ?: return ProductCatalogResult.Unavailable("Billing no respondió a tiempo")
        if (setup.responseCode != BillingClient.BillingResponseCode.OK) {
            return ProductCatalogResult.Unavailable(setup.debugMessage.ifBlank { "Google Play no está disponible" })
        }
        whitelisted.forEach { productCache.remove(it) }

        val params = QueryProductDetailsParams.newBuilder().setProductList(
            whitelisted.map { productId ->
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(productId)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
        ).build()
        val result = withTimeoutOrNull(BILLING_TIMEOUT_MS) { queryProductDetails(params) }
            ?: return ProductCatalogResult.Unavailable("Google Play no respondió")
        if (result.first.responseCode != BillingClient.BillingResponseCode.OK) {
            return ProductCatalogResult.Failure(result.first.debugMessage.ifBlank { "No se pudieron cargar los productos" })
        }

        result.second.forEach { details ->
            val offer = selectOffer(details.oneTimePurchaseOfferDetailsList)
            val offerToken = offer?.offerToken
            val formattedPrice = offer?.formattedPrice
            if (offerToken.isNullOrBlank() || formattedPrice.isNullOrBlank()) {
                productCache.remove(details.productId)
                analytics.track(
                    "store_product_unavailable",
                    mapOf("product_id" to details.productId),
                )
            } else {
                productCache[details.productId] = CachedProduct(
                    details = details,
                    offerToken = offerToken,
                    formattedPrice = formattedPrice,
                )
            }
        }

        val prices = whitelisted.mapNotNull { productId ->
            productCache[productId]?.let { productId to it.formattedPrice }
        }.toMap()
        val missingProductIds: Set<String> = whitelisted.filterNot(prices::containsKey).toSet()
        return if (prices.isEmpty()) {
            ProductCatalogResult.Unavailable("Los productos no están disponibles en Google Play")
        } else {
            ProductCatalogResult.Available(prices, missingProductIds)
        }
    }

    override fun launchPurchase(
        activity: Activity,
        productId: String,
        onFinished: (PurchaseResult) -> Unit,
    ) {
        if (!signatureVerifier.isConfigured) {
            onFinished(
                PurchaseResult.Failure(
                    appContext.getString(R.string.store_purchase_verification_unavailable),
                )
            )
            return
        }
        if (purchaseInProgress) {
            onFinished(PurchaseResult.Unavailable)
            return
        }
        val cached = productCache[productId] ?: run {
            onFinished(PurchaseResult.Unavailable)
            return
        }

        purchaseInProgress = true
        activeProductId = productId
        val callbackId = ++purchaseCallbackToken
        onPurchaseFinished = { result ->
            if (callbackId == purchaseCallbackToken) {
                purchaseInProgress = false
                activeProductId = null
                onFinished(result)
            }
        }

        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(cached.details)
                        .setOfferToken(cached.offerToken)
                        .build()
                )
            )
            .build()
        val result = billingClient.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            finishPurchase(callbackId, PurchaseResult.Failure(result.debugMessage.ifBlank { "No se pudo abrir Google Play" }))
            return
        }
        scope.launch {
            delay(BILLING_TIMEOUT_MS * 3)
            finishPurchase(callbackId, PurchaseResult.Failure("Google Play no confirmó la compra"))
        }
    }

    override suspend fun reconcilePurchases(): RestoreResult {
        if (!signatureVerifier.isConfigured) return RestoreResult.Unavailable
        val setup = withTimeoutOrNull(BILLING_TIMEOUT_MS) { ensureConnected() }
            ?: return RestoreResult.Unavailable
        if (setup.responseCode != BillingClient.BillingResponseCode.OK) return RestoreResult.Unavailable

        val result = withTimeoutOrNull(BILLING_TIMEOUT_MS) { queryPurchases() }
            ?: return RestoreResult.Unavailable
        if (result.first.responseCode != BillingClient.BillingResponseCode.OK) return RestoreResult.Failure(result.first.debugMessage)

        var restored = 0
        val activeProductIds = mutableSetOf<String>()
        val purchased = result.second.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        val invalidReceipts = purchased.filterNot(::isReceiptAuthentic)
        if (invalidReceipts.isNotEmpty()) {
            analytics.track(
                "store_purchase_rejected_invalid_signature",
                mapOf("source" to "reconcile", "count" to invalidReceipts.size.toString()),
            )
            return RestoreResult.Failure("Algún recibo no superó la verificación de firma")
        }
        purchased.forEach { purchase ->
            activeProductIds += purchase.products.filterNot(::isConsumable)
            restored += processPurchase(purchase, "reconcile").newlyGranted
        }
        repository.reconcilePlayEntitlements(activeProductIds)
        analytics.track("store_reconcile", mapOf("granted_count" to restored.toString()))
        return if (restored > 0) RestoreResult.Restored(restored) else RestoreResult.NothingToRestore
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        val callbackId = purchaseCallbackToken
        if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            return finishPurchase(callbackId, PurchaseResult.Cancelled)
        }
        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || purchases.isNullOrEmpty()) {
            return finishPurchase(
                callbackId,
                PurchaseResult.Failure(billingResult.debugMessage.ifBlank { "La compra no se completó" })
            )
        }

        scope.launch {
            var newlyGranted = 0
            var eligible = false
            var pending = false
            var processingFailed = false
            var signatureRejected = false
            purchases.forEach { purchase ->
                when (purchase.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> {
                        val result = processPurchase(purchase, "billing")
                        newlyGranted += result.newlyGranted
                        eligible = eligible || result.eligible
                        processingFailed = processingFailed || result.processingFailed
                        signatureRejected = signatureRejected || result.signatureRejected
                    }
                    Purchase.PurchaseState.PENDING -> {
                        pending = true
                        analytics.track("store_purchase_pending", emptyMap())
                    }
                    else -> Unit
                }
            }
            if (newlyGranted > 0) {
                analytics.track(
                    "store_purchase_batch_granted",
                    mapOf("count" to newlyGranted.toString()),
                )
            }
            val matchesActiveRequest = purchases.any { purchase ->
                activeProductId?.let(purchase.products::contains) == true
            }
            if (matchesActiveRequest) {
                finishPurchase(
                    callbackId,
                    when {
                        pending -> PurchaseResult.Pending
                        processingFailed -> PurchaseResult.Failure("No se pudo confirmar el consumo")
                        signatureRejected -> PurchaseResult.Failure("No se pudo verificar la compra con Google Play")
                        eligible -> PurchaseResult.Success
                        else -> PurchaseResult.Failure("La compra no contiene un producto válido")
                    }
                )
            }
        }
    }

    private suspend fun processPurchase(
        purchase: Purchase,
        source: String,
    ): PurchaseProcessingResult {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            return PurchaseProcessingResult(eligible = false, newlyGranted = 0)
        }
        if (!isReceiptAuthentic(purchase)) {
            analytics.track(
                "store_purchase_rejected_invalid_signature",
                mapOf("source" to source),
            )
            return PurchaseProcessingResult(
                eligible = false,
                newlyGranted = 0,
                signatureRejected = true,
            )
        }

        val eligibleProductIds: List<String> = purchase.products.filter(::isWhitelisted)
        if (eligibleProductIds.isEmpty()) {
            return PurchaseProcessingResult(eligible = false, newlyGranted = 0)
        }
        val hasConsumable: Boolean = eligibleProductIds.any(::isConsumable)
        val hasNonConsumable: Boolean = eligibleProductIds.anyNot(::isConsumable)

        val fulfillment = fulfillBeforeSettlement(grant = {
            var newlyGranted = 0
            eligibleProductIds.forEach { productId ->
                if (
                    repository.grantPlayPurchaseOnce(
                        purchaseToken = purchase.purchaseToken,
                        productId = productId,
                        quantity = purchase.quantity,
                        purchaseTime = purchase.purchaseTime,
                        source = source,
                    )
                ) {
                    newlyGranted++
                    analytics.track(
                        "store_purchase_granted",
                        mapOf("product_id" to productId, "source" to source),
                    )
                }
                repository.markPlayPurchaseSeen(purchase.purchaseToken, productId)
            }

            newlyGranted
        }, settle = {
            if (hasConsumable) {
                val result = withTimeoutOrNull(BILLING_TIMEOUT_MS) { consumeSafely(purchase) }
                    ?: errorResult("Consume timed out")
                val consumed = result.responseCode == BillingClient.BillingResponseCode.OK ||
                    result.responseCode == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
                analytics.track("store_consume", mapOf("code" to result.responseCode.toString()))
                if (consumed) repository.markPlayPurchaseConsumed(purchase.purchaseToken)
                consumed
            } else true
        })
        val newlyGranted = fulfillment.newlyGranted
        if (!fulfillment.settled) return PurchaseProcessingResult(true, newlyGranted, processingFailed = true)

        if (hasNonConsumable) {
            eligibleProductIds.filterNot(::isConsumable).forEach { productId ->
                if (purchase.isAcknowledged) {
                    repository.markPlayPurchaseAcknowledged(purchase.purchaseToken, productId)
                } else {
                    val result = withTimeoutOrNull(BILLING_TIMEOUT_MS) {
                        acknowledgeSafely(purchase)
                    } ?: errorResult("Acknowledge timed out")
                    analytics.track(
                        "store_acknowledge",
                        mapOf("code" to result.responseCode.toString()),
                    )
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        repository.markPlayPurchaseAcknowledged(purchase.purchaseToken, productId)
                    }
                }
            }
        }

        return PurchaseProcessingResult(eligible = true, newlyGranted = newlyGranted)
    }

    private fun isConsumable(productId: String): Boolean =
        CoinProduct.CATALOG.any { it.productId == productId }

    private fun isReceiptAuthentic(purchase: Purchase): Boolean {
        val token: String? = purchase.purchaseToken
        if (token.isNullOrBlank()) return false
        return signatureVerifier.verify(purchase.originalJson, purchase.signature)
    }

    private fun List<String>.anyNot(predicate: (String) -> Boolean): Boolean = any { !predicate(it) }

    private suspend fun consumeSafely(purchase: Purchase): BillingResult =
        suspendCancellableCoroutine { cont ->
            billingClient.consumeAsync(
                ConsumeParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
            ) { billingResult, _ ->
                if (cont.isActive) cont.resume(billingResult)
            }
        }

    private suspend fun acknowledgeSafely(purchase: Purchase): BillingResult =
        suspendCancellableCoroutine { cont ->
            billingClient.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
            ) { billingResult ->
                if (cont.isActive) cont.resume(billingResult)
            }
        }

    private suspend fun ensureConnected(): BillingResult {
        return connectionMutex.withLock {
            if (billingClient.isReady) return@withLock okResult()
            suspendCancellableCoroutine { cont ->
                billingClient.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        if (cont.isActive) cont.resume(billingResult)
                    }

                    override fun onBillingServiceDisconnected() {
                        analytics.track("billing_disconnected")
                        if (cont.isActive) cont.resume(errorResult("Billing service disconnected"))
                    }
                }
                )
            }
        }
    }

    private suspend fun queryProductDetails(
        params: QueryProductDetailsParams,
    ): Pair<BillingResult, List<ProductDetails>> =
        suspendCancellableCoroutine { cont ->
            billingClient.queryProductDetailsAsync(params) { billingResult, result: QueryProductDetailsResult ->
                if (cont.isActive) cont.resume(billingResult to result.productDetailsList)
            }
        }

    private suspend fun queryPurchases(): Pair<BillingResult, List<Purchase>> =
        suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            ) { billingResult, purchases ->
                if (cont.isActive) cont.resume(billingResult to purchases)
            }
        }

    /** Prefer the single base offer and fail closed when Play returns ambiguity. */
    private fun selectOffer(
        offers: List<ProductDetails.OneTimePurchaseOfferDetails>?,
    ): ProductDetails.OneTimePurchaseOfferDetails? {
        val availableOffers = offers.orEmpty()
        val baseOffers = availableOffers.filter { it.offerId == null && it.purchaseOptionId == null }
        return when {
            baseOffers.size == 1 -> baseOffers.single()
            availableOffers.size == 1 -> availableOffers.single()
            else -> null
        }
    }

    private fun finishPurchase(token: Int, result: PurchaseResult) {
        if (token != purchaseCallbackToken) return
        onPurchaseFinished?.invoke(result)
        onPurchaseFinished = null
    }

    private fun isWhitelisted(productId: String): Boolean = productId in ALLOWED_PRODUCT_IDS

    private fun okResult(): BillingResult = BillingResult.newBuilder()
        .setResponseCode(BillingClient.BillingResponseCode.OK)
        .setDebugMessage("already_connected")
        .build()

    private fun errorResult(message: String): BillingResult = BillingResult.newBuilder()
        .setResponseCode(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED)
        .setDebugMessage(message)
        .build()

    fun close() {
        billingClient.endConnection()
        scope.cancel()
    }
}
