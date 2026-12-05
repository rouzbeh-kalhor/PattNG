package com.v2ray.ang.security

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.security.GeneralSecurityException
import javax.crypto.spec.SecretKeySpec

class AeadEnvelopeTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val other = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")

    @Test fun roundTripAndRandomNonce() {
        val first = AeadEnvelope.sealText(key, "profile secret", "record:PROFILE\u0000a")
        val second = AeadEnvelope.sealText(key, "profile secret", "record:PROFILE\u0000a")
        assertNotEquals(first, second)
        assertEquals("profile secret", AeadEnvelope.openText(key, first, "record:PROFILE\u0000a"))
    }

    @Test fun tamperingWrongKeyAndWrongRecordAreRejected() {
        val data = AeadEnvelope.seal(key, "secret".toByteArray(), "a")
        fun rejected(k: SecretKeySpec, bytes: ByteArray, aad: String) {
            try {
                AeadEnvelope.open(k, bytes, aad)
                throw AssertionError("Unauthenticated ciphertext was accepted")
            } catch (_: GeneralSecurityException) { }
        }
        rejected(other, data, "a")
        rejected(key, data, "b")
        rejected(key, data.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }, "a")
        rejected(key, data.copyOf(5), "a")
    }
}
