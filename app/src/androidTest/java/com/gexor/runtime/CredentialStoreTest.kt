package com.gexor.runtime

import androidx.test.platform.app.InstrumentationRegistry
import com.gexor.runtime.data.credentials.CredentialStore
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CredentialStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = CredentialStore(context)
    private val encrypted = File(context.noBackupFilesDir, "gemini-credential")

    @Before fun setup() = store.remove()
    @After fun cleanup() = store.remove()

    @Test fun saveReloadReplaceAndRemove() {
        assertFalse(store.isSaved())
        val dummy = "instrumentation-only-dummy"
        store.save(dummy)
        val first = encrypted.readBytes()
        assertFalse(first.toString(Charsets.ISO_8859_1).contains(dummy))
        assertTrue(CredentialStore(context).isSaved())
        store.save(dummy)
        assertFalse(first.contentEquals(encrypted.readBytes()))
        store.save("replacement-dummy")
        assertTrue(CredentialStore(context).isSaved())
        store.remove()
        assertFalse(CredentialStore(context).isSaved())
        assertFalse(encrypted.exists())
    }

    @Test fun tamperedCiphertextFailsClosedAndCanBeRemoved() {
        store.save("instrumentation-only-dummy")
        val bytes = encrypted.readBytes()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        encrypted.writeBytes(bytes)
        assertThrows(java.security.GeneralSecurityException::class.java) { store.isSaved() }
        store.remove()
        assertFalse(store.isSaved())
    }
}
