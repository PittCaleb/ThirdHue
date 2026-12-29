package com.mockingbird.thirdhue

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The player's own Claude API key, encrypted with a key that never leaves the tablet's Android
 * Keystore. The file is left out of backups. The API key is never part of the build.
 */
class KeyBox(context: Context) {
    private val file = File(context.noBackupFilesDir, "claude-key")

    /** Null when there is no key, or when it can no longer be decrypted and has to be entered again. */
    fun load(): String? = runCatching {
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE))
    }.getOrNull()

    fun save(key: String) {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        file.writeBytes(cipher.iv + cipher.doFinal(key.toByteArray()))
    }

    fun clear() {
        file.delete()
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply { init(spec) }.generateKey()
    }

    companion object {
        private const val STORE = "AndroidKeyStore"
        private const val ALIAS = "claude-key"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12

        /** Catches a bad paste. Only Claude can say whether a key really works. */
        fun looksRight(key: String) = Regex("sk-ant-[A-Za-z0-9_-]{20,}").matches(key)
    }
}
