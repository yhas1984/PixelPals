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
import com.pixelpals.app.PetService
import com.pixelpals.app.R
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.data.repository.PixelPalsRepository
import kotlinx.coroutines.CancellationException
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
        // El watchdog ya no declara fallo: a los 30 s consulta Play y resuelve
        // Success si la compra ya está, o Pending manteniendo viva la vía de
        // compra tardía. Los pagos lentos (3DS) pueden tardar más.
        private const val PURCHASE_WATCHDOG_MS = 30_000L
        private val ALLOWED_PRODUCT_IDS = setOf(
            // Premium pets remain supported for already-configured products.
            "pet_angel_premium",
            "pet_diablillo_premium",
            "pet_yuki_premium",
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

    private data class QueriedPurchasesOutcome(
        val restored: Int,
        val outcomesByProduct: Map<String, PurchaseOutcome>,
        val pendingProductIds: Set<String>,
    )

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()
    // Serializa concesión/liquidación para que watchdog, callback y
    // reconciliación no consuman o reconozcan dos veces la misma compra.
    private val processingMutex = Mutex()
    private val productCache = mutableMapOf<String, CachedProduct>()
    private val requestTracker = PurchaseRequestTracker()
    private val pendingStore = PendingPurchaseStore(appContext)
    // Tokens ya concedidos y liquidados en este proceso (bajo processingMutex).
    private val settledTokens: MutableSet<String> = mutableSetOf()
    @Volatile
    private var latePurchaseListener: ((PurchaseResult) -> Unit)? = null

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
        val cached = productCache[productId] ?: run {
            onFinished(PurchaseResult.Unavailable)
            return
        }
        if (productId in pendingProductIds()) {
            onFinished(PurchaseResult.Pending)
            return
        }
        val request: PurchaseRequestTracker.ActiveRequest = requestTracker.begin(productId) { result ->
            if (result != PurchaseResult.Pending) pendingStore.forgetCheckouts(setOf(productId))
            onFinished(result)
        }
            ?: run {
                onFinished(PurchaseResult.Unavailable)
                return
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
        // M4: el overlay (y su nube de cuidados) se suprime antes de abrir el
        // checkout de Play y solo se libera cuando la compra termina, el
        // watchdog actúa como red de seguridad o se cierra el repositorio.
        pendingStore.rememberCheckout(productId)
        updateBillingFlowSuppression(true)
        val result: BillingResult = try {
            billingClient.launchBillingFlow(activity, params)
        } catch (error: Exception) {
            updateBillingFlowSuppression(false)
            val failureMessage: String = error.message?.takeIf { it.isNotBlank() }
                ?: "No se pudo abrir Google Play"
            resolveActive(request.token, PurchaseResult.Failure(failureMessage))
            return
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            updateBillingFlowSuppression(false)
            resolveActive(
                request.token,
                PurchaseResult.Failure(result.debugMessage.ifBlank { "No se pudo abrir Google Play" }),
            )
            return
        }
        // El watchdog no falla la compra: consulta Play y, si ya está concedida
        // y liquidada, resuelve Success; si no, informa Pending sin cerrar la
        // posibilidad de resolverla cuando llegue la actualización tardía.
        scope.launch {
            delay(PURCHASE_WATCHDOG_MS)
            // Red de seguridad: si Play nunca devolvió el control (callback
            // perdido), liberar la supresión para que el overlay no quede oculto
            // indefinidamente.
            if (!requestTracker.releaseIfActive(request.token) { updateBillingFlowSuppression(false) }) return@launch
            try {
                resolveTimedOutRequest(request.token, productId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Un fallo inesperado (p. ej. BD) no debe dejar la compra en
                // "cargando" ni declararla fallida: pasa a Pending y reconcile
                // reintenta la liquidación idempotente.
                analytics.track(
                    "store_watchdog_error",
                    mapOf("message" to (error.message ?: "unknown")),
                )
                resolveActive(request.token, PurchaseResult.Pending)
            }
        }
    }

    override fun pendingProductIds(): Set<String> = pendingStore.pendingProductIds()

    override suspend fun reconcilePurchases(): RestoreResult {
        if (requestTracker.current() != null) return RestoreResult.Pending
        val interrupted = pendingStore.interrupted()
        if (!signatureVerifier.isConfigured) return RestoreResult.Unavailable
        val setup = withTimeoutOrNull(BILLING_TIMEOUT_MS) { ensureConnected() }
            ?: return RestoreResult.Unavailable
        if (setup.responseCode != BillingClient.BillingResponseCode.OK) return RestoreResult.Unavailable

        val result = withTimeoutOrNull(BILLING_TIMEOUT_MS) { queryPurchases() }
            ?: return RestoreResult.Unavailable
        if (result.first.responseCode != BillingClient.BillingResponseCode.OK) {
            return RestoreResult.Failure(result.first.debugMessage)
        }

        val invalidReceipts: List<Purchase> = result.second.filter { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !isReceiptAuthentic(purchase)
        }
        if (invalidReceipts.isNotEmpty()) {
            analytics.track(
                "store_purchase_rejected_invalid_signature",
                mapOf("source" to "reconcile", "count" to invalidReceipts.size.toString()),
            )
            return RestoreResult.Failure("Algún recibo no superó la verificación de firma")
        }

        val outcome: QueriedPurchasesOutcome = processQueriedPurchases(
            purchases = result.second,
            source = "reconcile",
            prunePending = true,
        )
        // A successful query has replaced provisional IDs with Play's actual pending records.
        pendingStore.forgetCheckouts(interrupted)
        val activeProductIds: Set<String> = result.second
            .filter { purchase -> purchase.purchaseState == Purchase.PurchaseState.PURCHASED }
            .flatMap { purchase -> purchase.products.filter { isWhitelisted(it) && !isConsumable(it) } }
            .toSet()
        // M3: una consulta vacía nunca es una revocación. El repositorio también
        // hará no-op en vacío; aquí ni siquiera lo invocamos sin derechos activos.
        if (BillingPolicy.shouldReconcileEntitlements(activeProductIds)) {
            repository.reconcilePlayEntitlements(activeProductIds)
        }
        analytics.track("store_reconcile", mapOf("granted_count" to outcome.restored.toString()))
        return BillingPolicy.restoreResult(
            restoredCount = outcome.restored,
            hasPendingPurchases = pendingStore.hasPending(),
        )
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        // A late update for a different product must not expose the overlay during checkout.
        val active = requestTracker.current()
        if (active != null && (billingResult.responseCode != BillingClient.BillingResponseCode.OK ||
                purchases.isNullOrEmpty() || purchases.any { active.productId in it.products })) {
            requestTracker.releaseIfActive(active.token) { updateBillingFlowSuppression(false) }
        }
        if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            resolveOrNotifyLate(PurchaseResult.Cancelled)
            return
        }
        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || purchases.isNullOrEmpty()) {
            resolveOrNotifyLate(
                PurchaseResult.Failure(billingResult.debugMessage.ifBlank { "La compra no se completó" }),
            )
            return
        }
        val updates: List<Purchase> = purchases.toList()
        scope.launch {
            try {
                handlePurchasesUpdated(updates)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Si el fallo ocurre antes de resolver la petición, el watchdog
                // la reportará como Pending y reconcile reintentará la compra.
                analytics.track(
                    "store_purchase_update_error",
                    mapOf("message" to (error.message ?: "unknown")),
                )
            }
        }
    }

    override fun setLatePurchaseListener(listener: ((PurchaseResult) -> Unit)?) {
        latePurchaseListener = listener
    }

    private suspend fun handlePurchasesUpdated(purchases: List<Purchase>) {
        val outcome: Pair<PurchaseRequestTracker.ActiveRequest?, PurchaseResult?> =
            processingMutex.withLock {
                val outcomesByProduct: MutableMap<String, PurchaseOutcome> = linkedMapOf()
                var newlyGranted: Int = 0
                var eligibleAny: Boolean = false
                var pendingAny: Boolean = false
                var settlementFailedAny: Boolean = false
                var signatureRejectedAny: Boolean = false

                purchases.forEach { purchase ->
                    when (purchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            val result: PurchaseProcessingResult = processPurchase(purchase, "billing")
                            newlyGranted += result.newlyGranted
                            val purchaseOutcome: PurchaseOutcome = PurchaseOutcome(
                                eligible = result.eligible,
                                newlyGranted = result.newlyGranted,
                                settlementFailed = result.processingFailed,
                                signatureRejected = result.signatureRejected,
                            )
                            updatePendingMarker(purchase, purchaseOutcome)
                            purchase.products.forEach { productId ->
                                outcomesByProduct[productId] =
                                    mergeOutcome(outcomesByProduct[productId], purchaseOutcome)
                            }
                            eligibleAny = eligibleAny || result.eligible
                            settlementFailedAny = settlementFailedAny || result.processingFailed
                            signatureRejectedAny = signatureRejectedAny || result.signatureRejected
                        }
                        Purchase.PurchaseState.PENDING -> {
                            pendingAny = true
                            pendingStore.markPending(
                                purchaseToken = purchase.purchaseToken,
                                productIds = purchase.products,
                                reason = PendingPurchaseReason.PLAY_PENDING,
                            )
                            analytics.track("store_purchase_pending", emptyMap())
                            val purchaseOutcome: PurchaseOutcome = PurchaseOutcome(
                                eligible = false,
                                pending = true,
                            )
                            purchase.products.forEach { productId ->
                                outcomesByProduct[productId] =
                                    mergeOutcome(outcomesByProduct[productId], purchaseOutcome)
                            }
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

                val updatedProductIds: Set<String> = purchases.flatMap { it.products }.toSet()
                val matched: PurchaseRequestTracker.ActiveRequest? =
                    requestTracker.matchAndTake(updatedProductIds)
                val hasMeaningfulOutcome: Boolean = eligibleAny || pendingAny ||
                    settlementFailedAny || signatureRejectedAny
                if (matched != null) {
                    val matchedOutcome: PurchaseOutcome =
                        outcomesByProduct[matched.productId] ?: PurchaseOutcome(
                            eligible = eligibleAny,
                            settlementFailed = settlementFailedAny,
                            signatureRejected = signatureRejectedAny,
                            pending = pendingAny,
                        )
                    val matchedResult: Pair<PurchaseRequestTracker.ActiveRequest?, PurchaseResult?> =
                        matched to BillingPolicy.resultForPurchaseUpdate(matchedOutcome)
                    matchedResult
                } else if (hasMeaningfulOutcome) {
                    val lateOutcome: PurchaseOutcome = PurchaseOutcome(
                        eligible = eligibleAny,
                        settlementFailed = settlementFailedAny,
                        signatureRejected = signatureRejectedAny,
                        pending = pendingAny,
                    )
                    val lateResult: Pair<PurchaseRequestTracker.ActiveRequest?, PurchaseResult?> =
                        null to BillingPolicy.resultForPurchaseUpdate(lateOutcome)
                    lateResult
                } else {
                    val noResult: Pair<PurchaseRequestTracker.ActiveRequest?, PurchaseResult?> =
                        null to null
                    noResult
                }
            }
        val matchedRequest: PurchaseRequestTracker.ActiveRequest? = outcome.first
        val result: PurchaseResult? = outcome.second
        when {
            matchedRequest != null && result != null -> matchedRequest.onFinished(result)
            result != null -> {
                if (result == PurchaseResult.Success) {
                    pendingStore.forgetCheckouts(purchases.flatMap { it.products }.toSet())
                }
                notifyLatePurchase(result)
            }
        }
    }

    private suspend fun processQueriedPurchases(
        purchases: List<Purchase>,
        source: String,
        prunePending: Boolean,
    ): QueriedPurchasesOutcome = processingMutex.withLock {
        var restored: Int = 0
        val outcomesByProduct: MutableMap<String, PurchaseOutcome> = linkedMapOf()
        val pendingProductIds: MutableSet<String> = linkedSetOf()
        val queriedTokens: MutableSet<String> = linkedSetOf()

        purchases.forEach { purchase ->
            val token: String = purchase.purchaseToken
            if (token.isNotBlank()) queriedTokens += token
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    val result: PurchaseProcessingResult = processPurchase(purchase, source)
                    restored += result.newlyGranted
                    val purchaseOutcome: PurchaseOutcome = PurchaseOutcome(
                        eligible = result.eligible,
                        newlyGranted = result.newlyGranted,
                        settlementFailed = result.processingFailed,
                        signatureRejected = result.signatureRejected,
                    )
                    updatePendingMarker(purchase, purchaseOutcome)
                    purchase.products.forEach { productId ->
                        outcomesByProduct[productId] =
                            mergeOutcome(outcomesByProduct[productId], purchaseOutcome)
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    pendingProductIds += purchase.products
                    pendingStore.markPending(
                        purchaseToken = token,
                        productIds = purchase.products,
                        reason = PendingPurchaseReason.PLAY_PENDING,
                    )
                    analytics.track("store_purchase_pending", mapOf("source" to source))
                    val purchaseOutcome: PurchaseOutcome = PurchaseOutcome(
                        eligible = false,
                        pending = true,
                    )
                    purchase.products.forEach { productId ->
                        outcomesByProduct[productId] =
                            mergeOutcome(outcomesByProduct[productId], purchaseOutcome)
                    }
                }
                else -> Unit
            }
        }
        if (prunePending) {
            // Solo los tokens que Play sigue devolviendo conservan su marca.
            pendingStore.retainOnly(queriedTokens)
        }
        QueriedPurchasesOutcome(
            restored = restored,
            outcomesByProduct = outcomesByProduct,
            pendingProductIds = pendingProductIds,
        )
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

        val token: String = purchase.purchaseToken
        val eligibleProductIds: List<String> = purchase.products.filter(::isWhitelisted)
        if (eligibleProductIds.isEmpty()) {
            return PurchaseProcessingResult(eligible = false, newlyGranted = 0)
        }
        val hasConsumable: Boolean = eligibleProductIds.any(::isConsumable)
        val hasNonConsumable: Boolean = eligibleProductIds.anyNot(::isConsumable)
        val settled = token in settledTokens
        if (settled && (!hasNonConsumable || source == "billing")) {
            return PurchaseProcessingResult(eligible = true, newlyGranted = 0)
        }

        val fulfillment: PurchaseSettlement = fulfillBeforeSettlement(
            grant = {
                var newlyGranted: Int = 0
                eligibleProductIds.forEach { productId ->
                    if (
                        repository.grantPlayPurchaseOnce(
                            purchaseToken = token,
                            productId = productId,
                            quantity = purchase.quantity,
                            purchaseTime = purchase.purchaseTime,
                            source = source,
                        )
                    ) {
                        newlyGranted += 1
                        analytics.track(
                            "store_purchase_granted",
                            mapOf("product_id" to productId, "source" to source),
                        )
                    }
                    repository.markPlayPurchaseSeen(token, productId)
                }
                newlyGranted
            },
            settle = {
                if (hasConsumable && !settled) settleConsumable(purchase) else true
            },
        )
        val newlyGranted: Int = fulfillment.newlyGranted
        if (!fulfillment.settled) {
            // La compra ya está concedida; consume falló y se reintentará en
            // reconcile. No es un fallo definitivo ni un Success.
            return PurchaseProcessingResult(
                eligible = true,
                newlyGranted = newlyGranted,
                processingFailed = true,
            )
        }

        val acknowledged: Boolean = if (hasNonConsumable && !settled) {
            settleNonConsumables(purchase, eligibleProductIds)
        } else {
            true
        }
        if (!acknowledged) {
            // acknowledge no-OK se trata como no liquidado: nunca Success.
            return PurchaseProcessingResult(
                eligible = true,
                newlyGranted = newlyGranted,
                processingFailed = true,
            )
        }

        settledTokens += token
        return PurchaseProcessingResult(eligible = true, newlyGranted = newlyGranted)
    }

    /** Consume un consumible; si falla no se pierde la compra y reconcile reintenta. */
    private suspend fun settleConsumable(purchase: Purchase): Boolean {
        val result: BillingResult = withTimeoutOrNull(BILLING_TIMEOUT_MS) { consumeSafely(purchase) }
            ?: errorResult("Consume timed out")
        val consumed: Boolean = result.responseCode == BillingClient.BillingResponseCode.OK ||
            result.responseCode == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
        analytics.track("store_consume", mapOf("code" to result.responseCode.toString()))
        if (consumed) repository.markPlayPurchaseConsumed(purchase.purchaseToken)
        return consumed
    }

    /** Acknowledge de no consumibles; no-OK deja la compra sin liquidar para reintentar. */
    private suspend fun settleNonConsumables(
        purchase: Purchase,
        eligibleProductIds: List<String>,
    ): Boolean {
        val nonConsumables: List<String> = eligibleProductIds.filterNot(::isConsumable)
        if (nonConsumables.isEmpty()) return true
        if (purchase.isAcknowledged) {
            nonConsumables.forEach { productId ->
                repository.markPlayPurchaseAcknowledged(purchase.purchaseToken, productId)
            }
            return true
        }
        val result: BillingResult = withTimeoutOrNull(BILLING_TIMEOUT_MS) {
            acknowledgeSafely(purchase)
        } ?: errorResult("Acknowledge timed out")
        analytics.track(
            "store_acknowledge",
            mapOf("code" to result.responseCode.toString()),
        )
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return false
        nonConsumables.forEach { productId ->
            repository.markPlayPurchaseAcknowledged(purchase.purchaseToken, productId)
        }
        return true
    }

    private fun updatePendingMarker(purchase: Purchase, outcome: PurchaseOutcome) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        if (outcome.signatureRejected) return
        when {
            outcome.eligible && outcome.settlementFailed -> pendingStore.markPending(
                purchaseToken = purchase.purchaseToken,
                productIds = purchase.products,
                reason = PendingPurchaseReason.SETTLEMENT_PENDING,
            )
            outcome.eligible -> pendingStore.markResolved(purchase.purchaseToken)
        }
    }

    private fun mergeOutcome(existing: PurchaseOutcome?, incoming: PurchaseOutcome): PurchaseOutcome {
        if (existing == null) return incoming
        return PurchaseOutcome(
            eligible = existing.eligible || incoming.eligible,
            newlyGranted = existing.newlyGranted + incoming.newlyGranted,
            settlementFailed = existing.settlementFailed || incoming.settlementFailed,
            signatureRejected = existing.signatureRejected || incoming.signatureRejected,
            pending = existing.pending || incoming.pending,
        )
    }

    private suspend fun resolveTimedOutRequest(token: Int, productId: String) {
        if (!requestTracker.isActive(token)) return
        val queried: Pair<BillingResult, List<Purchase>>? = queryPurchasesWithConnection()
        val observed: PurchaseOutcome? = if (
            queried != null && queried.first.responseCode == BillingClient.BillingResponseCode.OK
        ) {
            val outcome: QueriedPurchasesOutcome = processQueriedPurchases(
                purchases = queried.second,
                source = "watchdog",
                prunePending = false,
            )
            val byProduct: PurchaseOutcome? = outcome.outcomesByProduct[productId]
            when {
                byProduct != null -> byProduct
                productId in outcome.pendingProductIds -> PurchaseOutcome(eligible = false, pending = true)
                else -> null
            }
        } else {
            null
        }
        val result: PurchaseResult = BillingPolicy.resultForWatchdog(observed)
        val request: PurchaseRequestTracker.ActiveRequest = requestTracker.take(token) ?: return
        request.onFinished(result)
    }

    private fun resolveActive(token: Int, result: PurchaseResult): Boolean {
        val request: PurchaseRequestTracker.ActiveRequest = requestTracker.take(token) ?: return false
        request.onFinished(result)
        return true
    }

    /** Cancelación/error: resuelve la petición activa o avisa como compra tardía. */
    private fun resolveOrNotifyLate(result: PurchaseResult) {
        val active: PurchaseRequestTracker.ActiveRequest? = requestTracker.takeCurrent()
        if (active != null) {
            active.onFinished(result)
        } else {
            notifyLatePurchase(result)
        }
    }

    private fun notifyLatePurchase(result: PurchaseResult) {
        val listener: ((PurchaseResult) -> Unit)? = latePurchaseListener
        listener?.invoke(result)
    }

    /**
     * Suprime o libera el overlay y la nube de cuidados durante el checkout de
     * Google Play (M4). PetService oculta de inmediato al activarse y reevalúa
     * la visibilidad al liberarse.
     */
    private fun updateBillingFlowSuppression(active: Boolean) {
        PetService.setBillingFlowActive(appContext, active)
    }

    private suspend fun queryPurchasesWithConnection(): Pair<BillingResult, List<Purchase>>? {
        val setup: BillingResult = withTimeoutOrNull(BILLING_TIMEOUT_MS) { ensureConnected() } ?: return null
        if (setup.responseCode != BillingClient.BillingResponseCode.OK) return null
        return withTimeoutOrNull(BILLING_TIMEOUT_MS) { queryPurchases() }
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
        updateBillingFlowSuppression(false)
        latePurchaseListener = null
        billingClient.endConnection()
        scope.cancel()
    }
}
