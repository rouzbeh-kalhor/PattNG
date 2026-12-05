package com.v2ray.ang.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.RandomAccessFile
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Keys remain in Android Keystore, outside MMKV and all backup files. */
internal object DeviceSecrets {
    private const val RECORD_ALIAS = "pattng.records.aesgcm.v1"
    private const val BACKUP_ALIAS = "pattng.backup.aesgcm.v1"
    private lateinit var keyLock: File

    fun initialize(context: Context) {
        keyLock = File(context.noBackupFilesDir, "pattng-keystore.lock")
    }

    // The UI, background worker and VPN service are separate processes. Serialize creation
    // both within a process and across them, without rotating an existing key.
    @Synchronized
    private fun key(alias: String, create: Boolean): SecretKey {
        check(::keyLock.isInitialized) { "Protected storage has not been initialized" }
        RandomAccessFile(keyLock, "rw").use { file ->
            file.channel.lock().use {
                val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                (store.getKey(alias, null) as? SecretKey)?.let { return it }
                if (!create || store.containsAlias(alias)) {
                    throw GeneralSecurityException("Protected storage key unavailable")
                }
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
                return generator.generateKey()
            }
        }
    }

    fun isProtected(value: String) = value.startsWith(AeadEnvelope.PREFIX)

    fun protect(scope: String, id: String, value: String): String =
        AeadEnvelope.sealText(key(RECORD_ALIAS, true), value, "record:$scope\u0000$id")

    fun reveal(scope: String, id: String, value: String): String =
        AeadEnvelope.openText(key(RECORD_ALIAS, false), value, "record:$scope\u0000$id")

    fun sealBackup(data: ByteArray): ByteArray =
        AeadEnvelope.seal(key(BACKUP_ALIAS, true), data, "pattng-device-backup-v1")

    fun openBackup(data: ByteArray): ByteArray =
        AeadEnvelope.open(key(BACKUP_ALIAS, false), data, "pattng-device-backup-v1")
}
