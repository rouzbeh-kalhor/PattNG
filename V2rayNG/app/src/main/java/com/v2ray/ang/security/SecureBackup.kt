package com.v2ray.ang.security

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

/** Device-bound authenticated archive. Never accept or export legacy plaintext ZIP files. */
internal object SecureBackup {
    const val EXTENSION = ".pattbak"
    private val MAGIC = "PATTBAK1".toByteArray(StandardCharsets.US_ASCII)
    val maxArchiveBytes = MAGIC.size.toLong() + AeadEnvelope.MAX_ENVELOPE_BYTES

    fun copyBounded(input: InputStream, output: OutputStream, limit: Long = maxArchiveBytes) {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) return
            total += read
            if (total > limit) throw IOException("Backup exceeds size limit")
            output.write(buffer, 0, read)
        }
    }

    private fun readBounded(file: File, limit: Long): ByteArray {
        if (file.length() !in 1..limit) throw IOException("Invalid backup size")
        return file.inputStream().use { input ->
            java.io.ByteArrayOutputStream().use { out ->
                copyBounded(input, out, limit)
                out.toByteArray()
            }
        }
    }

    fun encryptZip(zip: File, output: File) {
        val plaintext = readBounded(zip, AeadEnvelope.MAX_PLAINTEXT_BYTES.toLong())
        try {
            val encrypted = DeviceSecrets.sealBackup(plaintext)
            output.outputStream().use { stream ->
                stream.write(MAGIC)
                stream.write(encrypted)
            }
        } finally {
            plaintext.fill(0)
        }
    }

    fun decryptZip(archive: File, output: File) {
        val bytes = readBounded(archive, maxArchiveBytes)
        if (bytes.size <= MAGIC.size || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw IOException("Expected an encrypted PattNG device backup")
        }
        // Authenticate the complete ciphertext before writing any plaintext or restoring MMKV.
        val plaintext = DeviceSecrets.openBackup(bytes.copyOfRange(MAGIC.size, bytes.size))
        try {
            output.outputStream().use { it.write(plaintext) }
        } finally {
            plaintext.fill(0)
        }
    }
}
