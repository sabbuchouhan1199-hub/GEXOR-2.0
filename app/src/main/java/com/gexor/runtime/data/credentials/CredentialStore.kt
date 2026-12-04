package com.gexor.runtime.data.credentials

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CredentialStore(context: Context, diagnostics: Boolean = false) {
    private val path = File(context.noBackupFilesDir, if (diagnostics) "report-credential" else "gemini-credential")
    private val file = AtomicFile(path)
    private val alias = if (diagnostics) "gexor.report.v1" else "gexor.gemini.v1"

    // Multiple activity owners may briefly coexist. Serialize file and key operations.
    private companion object { val lock = Any() }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun newKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    fun isSaved(): Boolean = withValue { it != null }

    fun <T> withValue(use: (ByteArray?) -> T): T {
        val plain = decrypt()
        return try { use(plain) } finally { plain?.fill(0) }
    }

    private fun decrypt(): ByteArray? = synchronized(lock) {
        val bytes = try {
            file.readFully()
        } catch (e: java.io.FileNotFoundException) {
            if (path.exists() || File(path.path + ".bak").exists()) throw e
            return@synchronized null
        }
        require(bytes.size in 29..16412)
        val key = requireNotNull(keyStore().getKey(alias, null))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        cipher.doFinal(bytes, 12, bytes.size - 12)
    }

    fun save(value: String) = synchronized(lock) {
        require(value.isNotBlank() && value.length <= 4096)
        val key = keyStore().getKey(alias, null) ?: newKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val plain = value.toByteArray(Charsets.UTF_8)
        val sealed = try { cipher.doFinal(plain) } finally { plain.fill(0) }
        check(cipher.iv.size == 12)
        val out = file.startWrite()
        try {
            out.write(cipher.iv)
            out.write(sealed)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
        check(isSaved())
    }

    fun remove() = synchronized(lock) {
        val store = keyStore()
        if (store.containsAlias(alias)) store.deleteEntry(alias)
        file.delete()
        check(!path.exists() && !File(path.path + ".bak").exists())
    }
}
