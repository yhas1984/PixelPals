package com.pixelpals.app.feature.store.billing

/**
 * Gestiona la única petición de compra en curso. La petición se consume de
 * forma atómica, de modo que el callback de [BillingRepository.launchPurchase]
 * se invoca como máximo una vez aunque el watchdog y `onPurchasesUpdated`
 * compitan por resolverla. Las actualizaciones que no encajan con la petición
 * activa (o que llegan cuando ya se resolvió) son compras tardías y se
 * notifican por el listener separado.
 */
internal class PurchaseRequestTracker {
    data class ActiveRequest(
        val token: Int,
        val productId: String,
        val onFinished: (PurchaseResult) -> Unit,
    )

    private var nextToken: Int = 0
    private var active: ActiveRequest? = null

    /** Devuelve null si ya hay otra compra esperando respuesta de Play. */
    @Synchronized
    fun begin(productId: String, onFinished: (PurchaseResult) -> Unit): ActiveRequest? {
        if (active != null) return null
        nextToken += 1
        return ActiveRequest(nextToken, productId, onFinished).also { active = it }
    }

    @Synchronized
    fun current(): ActiveRequest? = active

    @Synchronized
    fun isActive(token: Int): Boolean = active?.token == token

    /** Keep the overlay check and release atomic with respect to the next checkout. */
    @Synchronized
    fun releaseIfActive(token: Int, releaseOverlay: () -> Unit): Boolean {
        if (active?.token != token) return false
        releaseOverlay()
        return true
    }

    /** Consume [token] si sigue siendo la petición activa; null si ya se resolvió. */
    @Synchronized
    fun take(token: Int): ActiveRequest? {
        val request: ActiveRequest = active ?: return null
        if (request.token != token) return null
        active = null
        return request
    }

    /** Consume la petición activa (cancelación o error sin lista de productos). */
    @Synchronized
    fun takeCurrent(): ActiveRequest? {
        val request: ActiveRequest = active ?: return null
        active = null
        return request
    }

    /**
     * Consume la petición activa solo si alguno de los productos actualizados
     * le corresponde; una actualización ajena no toca la petición en curso.
     */
    @Synchronized
    fun matchAndTake(productIds: Collection<String>): ActiveRequest? {
        val request: ActiveRequest = active ?: return null
        if (request.productId !in productIds) return null
        active = null
        return request
    }
}
