package com.pixelpals.app.feature.store.billing

/** Resultado del procesamiento de una compra de Play (concesión + liquidación). */
internal data class PurchaseOutcome(
    val eligible: Boolean,
    val newlyGranted: Int = 0,
    val settlementFailed: Boolean = false,
    val signatureRejected: Boolean = false,
    val pending: Boolean = false,
)

/**
 * Decisiones puras de billing, separadas del BillingClient para poder probarlas
 * en JVM: watchdog, compras tardías, PENDING, acknowledge/consume fallidos y
 * reconciliación sin revocación ante consultas vacías.
 */
internal object BillingPolicy {
    const val SIGNATURE_FAILURE_MESSAGE: String = "No se pudo verificar la compra con Google Play"
    const val INVALID_PRODUCT_MESSAGE: String = "La compra no contiene un producto válido"

    /**
     * Una consulta vacía no es evidencia de revocación: un cambio de cuenta de
     * Play, la caché o una respuesta transitoria vacía borrarían derechos
     * legítimos. Solo reconciliamos cuando la consulta trae derechos activos.
     */
    fun shouldReconcileEntitlements(activeProductIds: Set<String>): Boolean =
        activeProductIds.isNotEmpty()

    /**
     * Resultado para una actualización de Play o una compra tardía.
     *
     * - Firma inválida: fallo cerrado.
     * - Consume o acknowledge no confirmado: Pending ("en proceso"), nunca
     *   Success; la compra ya concedida se reintenta en la reconciliación.
     * - Compra válida y liquidada: Success.
     * - Compra PENDING: Pending.
     */
    fun resultForPurchaseUpdate(outcome: PurchaseOutcome): PurchaseResult = when {
        outcome.signatureRejected -> PurchaseResult.Failure(SIGNATURE_FAILURE_MESSAGE)
        outcome.settlementFailed -> PurchaseResult.Pending
        outcome.eligible -> PurchaseResult.Success
        outcome.pending -> PurchaseResult.Pending
        else -> PurchaseResult.Failure(INVALID_PRODUCT_MESSAGE)
    }

    /**
     * Resultado del watchdog: nunca declara fallo porque Play tarde. Si la
     * compra ya está concedida y liquidada resuelve Success; en cualquier otro
     * caso (no encontrada, PENDING o liquidación fallida) queda Pending y la
     * compra puede resolverse por una actualización tardía o al reconciliar.
     */
    fun resultForWatchdog(observed: PurchaseOutcome?): PurchaseResult =
        observed?.let(::resultForPurchaseUpdate) ?: PurchaseResult.Pending

    /**
     * Si queda alguna compra PENDING o sin liquidar, prevalece "en proceso"
     * (aunque otra compra se haya concedido en esta pasada): nunca ocultamos
     * una liquidación fallida tras un Success/Restored.
     */
    fun restoreResult(restoredCount: Int, hasPendingPurchases: Boolean): RestoreResult = when {
        hasPendingPurchases -> RestoreResult.Pending
        restoredCount > 0 -> RestoreResult.Restored(restoredCount)
        else -> RestoreResult.NothingToRestore
    }
}
