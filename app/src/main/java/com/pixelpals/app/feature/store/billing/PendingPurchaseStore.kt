package com.pixelpals.app.feature.store.billing

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Motivo por el que una compra queda pendiente de reintento. */
internal enum class PendingPurchaseReason {
    /** Play devolvió la compra en estado PENDING; aún no se ha concedido. */
    PLAY_PENDING,
    /** La compra se concedió pero consume/acknowledge no se confirmó; se reintenta. */
    SETTLEMENT_PENDING,
}

internal data class PendingPurchaseRecord(
    val purchaseToken: String,
    val productIds: List<String>,
    val reason: PendingPurchaseReason,
    val updatedAtMillis: Long,
)

/**
 * Códec JSON puro para las marcas PENDING, testeable en JVM sin Android.
 * Cualquier contenido corrupto o desconocido se decodifica como vacío/seguro.
 */
internal object PendingPurchaseCodec {
    fun encode(records: Map<String, PendingPurchaseRecord>): String {
        val array: JSONArray = JSONArray()
        records.values.sortedBy { record -> record.purchaseToken }.forEach { record ->
            array.put(
                JSONObject()
                    .put("token", record.purchaseToken)
                    .put("products", JSONArray(record.productIds))
                    .put("reason", record.reason.name)
                    .put("updatedAt", record.updatedAtMillis),
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): Map<String, PendingPurchaseRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val array: JSONArray = JSONArray(raw)
            val records: MutableMap<String, PendingPurchaseRecord> = linkedMapOf()
            for (index in 0 until array.length()) {
                val item: JSONObject = array.optJSONObject(index) ?: continue
                val token: String = item.optString("token")
                if (token.isBlank()) continue
                val productsArray: JSONArray = item.optJSONArray("products") ?: JSONArray()
                val productIds: MutableList<String> = mutableListOf()
                for (productIndex in 0 until productsArray.length()) {
                    val productId: String = productsArray.optString(productIndex)
                    if (productId.isNotBlank()) productIds += productId
                }
                if (productIds.isEmpty()) continue
                val reason: PendingPurchaseReason = runCatching {
                    PendingPurchaseReason.valueOf(item.optString("reason"))
                }.getOrDefault(PendingPurchaseReason.PLAY_PENDING)
                records[token] = PendingPurchaseRecord(
                    purchaseToken = token,
                    productIds = productIds.distinct(),
                    reason = reason,
                    updatedAtMillis = item.optLong("updatedAt", 0L),
                )
            }
            records
        }.getOrDefault(emptyMap())
    }
}

/**
 * Persiste en SharedPreferences las compras PENDING o con liquidación
 * pendiente para reintentarlas en próximas aperturas de la Tienda. No requiere
 * migración de Room: la fuente de verdad de la compra sigue siendo Play y el
 * ledger `processed_purchase` sigue haciendo idempotente la concesión.
 */
internal class PendingPurchaseStore(
    context: Context,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    @Synchronized
    fun markPending(
        purchaseToken: String,
        productIds: Collection<String>,
        reason: PendingPurchaseReason,
    ) {
        if (purchaseToken.isBlank()) return
        val cleanProductIds: List<String> = productIds.filter { it.isNotBlank() }.distinct()
        if (cleanProductIds.isEmpty()) return
        val records: MutableMap<String, PendingPurchaseRecord> = read().toMutableMap()
        records[purchaseToken] = PendingPurchaseRecord(
            purchaseToken = purchaseToken,
            productIds = cleanProductIds,
            reason = reason,
            updatedAtMillis = nowMillis(),
        )
        write(records)
    }

    @Synchronized
    fun markResolved(purchaseToken: String) {
        if (purchaseToken.isBlank()) return
        val records: MutableMap<String, PendingPurchaseRecord> = read().toMutableMap()
        if (records.remove(purchaseToken) != null) write(records)
    }

    /**
     * Conserva solo las marcas de tokens que Play sigue devolviendo en una
     * consulta correcta; una compra que desaparece (cancelada o ya consumida) o
     * una liquidación resuelta dejan de reintentarse.
     */
    @Synchronized
    fun retainOnly(purchaseTokens: Set<String>) {
        val records: Map<String, PendingPurchaseRecord> = read()
        val retained: Map<String, PendingPurchaseRecord> = records.filterKeys(purchaseTokens::contains)
        if (retained.size != records.size) write(retained)
    }

    @Synchronized
    fun hasPending(): Boolean = read().isNotEmpty()

    @Synchronized
    fun pendingProductIds(): Set<String> = read().values.flatMapTo(linkedSetOf()) { it.productIds } + interrupted()

    // Play can background or kill the host before returning even the first receipt.
    @Synchronized
    fun interrupted(): Set<String> = preferences.getStringSet(KEY_CHECKOUTS, null).orEmpty().toSet()

    @Synchronized
    fun rememberCheckout(id: String) {
        preferences.edit().putStringSet(KEY_CHECKOUTS, interrupted() + id).apply()
    }

    @Synchronized
    fun forgetCheckouts(ids: Set<String>) {
        if (ids.isNotEmpty()) preferences.edit().putStringSet(KEY_CHECKOUTS, interrupted() - ids).apply()
    }

    private fun read(): Map<String, PendingPurchaseRecord> =
        PendingPurchaseCodec.decode(preferences.getString(KEY_RECORDS, null))

    private fun write(records: Map<String, PendingPurchaseRecord>) {
        preferences.edit().putString(KEY_RECORDS, PendingPurchaseCodec.encode(records)).apply()
    }

    companion object {
        private const val PREFERENCES_NAME: String = "pixelpals_billing_pending"
        private const val KEY_RECORDS: String = "pending_records"
        private const val KEY_CHECKOUTS: String = "awaiting_play_response"
    }
}
