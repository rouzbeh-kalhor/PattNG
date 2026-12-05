package com.v2ray.ang.security

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Versioned AES-GCM envelope. Bind ciphertext to its purpose and record identity via AAD. */
internal object AeadEnvelope {
    private const val VERSION: Byte = 1
    private const val NONCE_SIZE = 12
    private const val TAG_BITS = 128
    private const val TAG_SIZE = TAG_BITS / 8
    const val PREFIX = "pattng:v1:"
    const val MAX_PLAINTEXT_BYTES = 32 * 1024 * 1024
    const val MAX_ENVELOPE_BYTES = MAX_PLAINTEXT_BYTES + 1 + NONCE_SIZE + TAG_SIZE

    fun seal(key: SecretKey, data: ByteArray, purpose: String): ByteArray {
        require(data.size <= MAX_PLAINTEXT_BYTES) { "Protected data exceeds size limit" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        // Android Keystore generates the random IV; never supply an encryption IV.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val nonce = cipher.iv
        require(nonce.size == NONCE_SIZE)
        cipher.updateAAD(purpose.toByteArray(StandardCharsets.UTF_8))
        return byteArrayOf(VERSION) + nonce + cipher.doFinal(data)
    }

    fun open(key: SecretKey, envelope: ByteArray, purpose: String): ByteArray {
        if (envelope.size !in (1 + NONCE_SIZE + TAG_SIZE)..MAX_ENVELOPE_BYTES ||
            envelope[0] != VERSION) {
            throw GeneralSecurityException("Invalid protected data format")
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, envelope.copyOfRange(1, 1 + NONCE_SIZE)))
        cipher.updateAAD(purpose.toByteArray(StandardCharsets.UTF_8))
        return cipher.doFinal(envelope, 1 + NONCE_SIZE, envelope.size - 1 - NONCE_SIZE)
    }

    fun sealText(key: SecretKey, value: String, purpose: String): String =
        PREFIX + Base64.getEncoder().encodeToString(seal(key, value.toByteArray(StandardCharsets.UTF_8), purpose))

    fun openText(key: SecretKey, value: String, purpose: String): String {
        if (!value.startsWith(PREFIX) || value.length > PREFIX.length + ((MAX_ENVELOPE_BYTES + 2) / 3) * 4) {
            throw GeneralSecurityException("Invalid protected string format")
        }
        return String(open(key, Base64.getDecoder().decode(value.removePrefix(PREFIX)), purpose), StandardCharsets.UTF_8)
    }
}
