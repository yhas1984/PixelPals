package com.pixelpals.app.feature.store.billing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class PurchaseSignatureVerifierTest {

    private val verifier = PurchaseSignatureVerifier(encodedPublicKey)

    @Test
    fun acceptsSignatureMadeByMatchingGooglePlayKey() {
        assertTrue(verifier.isConfigured)
        assertTrue(verifier.verify(receiptJson, validSignature))
    }

    @Test
    fun acceptsSha256SignatureForForwardCompatibility() {
        assertTrue(verifier.verify(receiptJson, sha256Signature))
    }

    @Test
    fun rejectsModifiedPurchaseJson() {
        val modified = receiptJson.replace("coins_small", "coins_mega")
        assertFalse(modified == receiptJson)
        assertFalse(verifier.verify(modified, validSignature))
    }

    @Test
    fun rejectsModifiedSignature() {
        val bytes = Base64.getDecoder().decode(validSignature)
        bytes[0] = (bytes[0].toInt() xor 0xFF).toByte()
        val modified = Base64.getEncoder().encodeToString(bytes)
        assertFalse(verifier.verify(receiptJson, modified))
    }

    @Test
    fun rejectsReceiptSignedByAnotherKey() {
        val verifierForAnotherApp = PurchaseSignatureVerifier(otherEncodedPublicKey)
        assertTrue(verifierForAnotherApp.isConfigured)
        assertFalse(verifierForAnotherApp.verify(receiptJson, validSignature))
    }

    @Test
    fun missingOrInvalidPublicKeyFailsClosed() {
        listOf(null, "", "not-a-key", "-----BEGIN PUBLIC KEY-----\n-----END PUBLIC KEY-----")
            .forEach { key ->
                val unconfigured = PurchaseSignatureVerifier(key)
                assertFalse(unconfigured.isConfigured)
                assertFalse(unconfigured.verify(receiptJson, validSignature))
            }
    }

    @Test
    fun malformedOrMissingSignatureFailsClosed() {
        assertFalse(verifier.verify(receiptJson, null))
        assertFalse(verifier.verify(receiptJson, ""))
        assertFalse(verifier.verify(receiptJson, "not base64 !!!"))
        assertFalse(verifier.verify(null, validSignature))
        assertFalse(verifier.verify("", validSignature))
    }

    @Test
    fun acceptsPemWrappedAndLineWrappedPublicKey() {
        val pem = "-----BEGIN PUBLIC KEY-----\n" +
            encodedPublicKey.chunked(64).joinToString("\n") +
            "\n-----END PUBLIC KEY-----"
        val wrappedVerifier = PurchaseSignatureVerifier(pem)
        assertTrue(wrappedVerifier.isConfigured)
        assertTrue(wrappedVerifier.verify(receiptJson, validSignature))
    }

    @Test
    fun acceptsSignatureWithLineBreaks() {
        val wrappedSignature = validSignature.chunked(64).joinToString("\n")
        assertTrue(verifier.verify(receiptJson, wrappedSignature))
    }

    private companion object {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val encodedPublicKey: String = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        val otherKeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val otherEncodedPublicKey: String = Base64.getEncoder().encodeToString(otherKeyPair.public.encoded)
        val receiptJson: String = """{"orderId":"GPA.0000-0000-0000-00000","packageName":"com.pixelpals.app","productId":"coins_small","purchaseToken":"token-123","purchaseTime":1797330000000,"purchaseState":0,"quantity":1}"""
        val validSignature: String = sign(receiptJson, "SHA1withRSA")
        val sha256Signature: String = sign(receiptJson, "SHA256withRSA")

        fun sign(json: String, algorithm: String): String {
            val signer = Signature.getInstance(algorithm)
            signer.initSign(keyPair.private)
            signer.update(json.toByteArray(Charsets.UTF_8))
            return Base64.getEncoder().encodeToString(signer.sign())
        }
    }
}
