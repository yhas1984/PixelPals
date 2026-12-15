package com.pixelpals.app.feature.store.billing

import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Verifies the RSA (RSASSA-PKCS1-v1_5) signature that Google Play attaches to every
 * purchase. Google documents SHA1withRSA for Play purchase signatures; SHA256withRSA
 * is also accepted for forward compatibility.
 *
 * This is a partial mitigation: it rejects forged or modified receipts before coins,
 * cosmetics or entitlements are granted, but a modified APK or a rooted device can
 * still bypass client-side checks. Server-side verification with the Play Developer
 * API remains the definitive control and is deferred until purchase volume justifies it.
 *
 * The public key is not a secret; it is copied from Play Console into the build via
 * `pixelpals.play.publicKey` / `PIXELPALS_PLAY_PUBLIC_KEY`. When it is absent or invalid,
 * [isConfigured] is false and callers must fail closed.
 */
class PurchaseSignatureVerifier(
    encodedPublicKey: String?,
) {
    private val publicKey: PublicKey? = parsePublicKey(encodedPublicKey)

    val isConfigured: Boolean get() = publicKey != null

    /**
     * Verifies [signatureBase64] over exactly [originalJson] from `Purchase.originalJson`
     * using `Purchase.signature`. Malformed input and null values fail closed.
     */
    fun verify(originalJson: String?, signatureBase64: String?): Boolean {
        val key = publicKey ?: return false
        if (originalJson.isNullOrEmpty() || signatureBase64.isNullOrBlank()) return false
        val signatureBytes = try {
            Base64.getDecoder().decode(normalize(signatureBase64))
        } catch (_: Exception) {
            return false
        }
        return SIGNATURE_ALGORITHMS.any { algorithm ->
            try {
                Signature.getInstance(algorithm).run {
                    initVerify(key)
                    update(originalJson.toByteArray(Charsets.UTF_8))
                    verify(signatureBytes)
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun parsePublicKey(encodedPublicKey: String?): PublicKey? = try {
        val normalized = normalize(encodedPublicKey)
        if (normalized.isEmpty()) {
            null
        } else {
            KeyFactory.getInstance("RSA").generatePublic(
                X509EncodedKeySpec(Base64.getDecoder().decode(normalized)),
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun normalize(value: String?): String = value.orEmpty()
        .replace("-----BEGIN PUBLIC KEY-----", "")
        .replace("-----END PUBLIC KEY-----", "")
        .filterNot { it.isWhitespace() }

    private companion object {
        val SIGNATURE_ALGORITHMS = listOf("SHA1withRSA", "SHA256withRSA")
    }
}
