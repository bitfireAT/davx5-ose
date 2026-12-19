/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.davx5.feature.backuptransfer.api.CredentialsKeyBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Optional

class CredentialCipherTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val aad = "aad".toByteArray()

    private class FakeBackup : CredentialsKeyBackup {
        var stored: ByteArray? = null
        var failRetrieve = false
        override suspend fun store(key: ByteArray) { stored = key.copyOf() }
        override suspend fun retrieve(): ByteArray? {
            if (failRetrieve) throw IllegalStateException("backup unavailable")
            return stored?.copyOf()
        }
    }

    private fun cipher(backup: CredentialsKeyBackup? = null) =
        CredentialCipher(context, Dispatchers.IO, Optional.ofNullable(backup))

    /** simulates a new device: no local key data, no Keystore key */
    private fun wipeDevice() {
        context.deleteSharedPreferences(CredentialCipher.PREF_FILE_NAME)
        KeyStore.getInstance(CredentialCipher.ANDROID_KEYSTORE).apply { load(null) }
            .deleteEntry(CredentialCipher.WRAPPING_KEY_ALIAS)
    }

    @Before @After
    fun clean() = wipeDevice()


    @Test
    fun testRoundTrip_PersistsAcrossInstances() = runBlocking {
        val encrypted = cipher().encryptSecret("secret", aad)
        assertEquals("secret", cipher().decryptSecret(encrypted, aad))
    }

    @Test
    fun testDecrypt_WrongAad() {
        runBlocking {
            val encrypted = cipher().encryptSecret("secret", aad)
            assertThrows(GeneralSecurityException::class.java) {
                runBlocking { cipher().decryptSecret(encrypted, "other".toByteArray()) }
            }
        }
    }

    @Test
    fun testNoBackup_KeyIsNotExported_NewDeviceCantDecrypt() = runBlocking {
        val encrypted = cipher().encryptSecret("secret", aad)
        wipeDevice()
        assertThrows(GeneralSecurityException::class.java) {
            runBlocking { cipher().decryptSecret(encrypted, aad) }
        }
        Unit
    }

    @Test
    fun testBackup_StoresKeyOnce_RestoresOnNewDevice() = runBlocking {
        val backup = FakeBackup()
        val encrypted = cipher(backup).encryptSecret("secret", aad)
        assertNotNull(backup.stored)

        wipeDevice()
        assertEquals("secret", cipher(backup).decryptSecret(encrypted, aad))
    }

    @Test
    fun testBackup_RetrieveFails_DoesNotReplaceBackedUpKey() = runBlocking {
        val backup = FakeBackup()
        val encrypted = cipher(backup).encryptSecret("secret", aad)
        val storedBefore = backup.stored!!.copyOf()

        wipeDevice()
        backup.failRetrieve = true
        val failing = cipher(backup)
        assertThrows(IllegalStateException::class.java) {
            runBlocking { failing.encryptSecret("x", aad) }
        }
        assertArrayEquals(storedBefore, backup.stored)

        // retries when the backup is available again
        backup.failRetrieve = false
        assertEquals("secret", failing.decryptSecret(encrypted, aad))
    }
}
