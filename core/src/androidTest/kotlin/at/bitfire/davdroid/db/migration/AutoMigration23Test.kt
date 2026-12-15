/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.security.CredentialsMapper
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

@HiltAndroidTest
class AutoMigration23Test {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject @ApplicationContext
    lateinit var context: Context

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var migration: AutoMigration23

    @Inject
    lateinit var credentialsMapper: CredentialsMapper

    private val mountDao by lazy { db.webDavMountDao() }

    @Before
    fun setUp() {
        hiltRule.inject()
        context.deleteSharedPreferences(LEGACY_PREF_FILE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteSharedPreferences(LEGACY_PREF_FILE_NAME)
    }


    @Suppress("DEPRECATION")
    private fun legacyPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(context, LEGACY_PREF_FILE_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }

    private fun writeLegacy(mountId: Long, username: String?, password: String?, certificateAlias: String?) {
        legacyPrefs().edit(commit = true) {
            putBoolean("$mountId.has_credentials", true)
            putString("$mountId.user_name", username)
            putString("$mountId.password", password)
            putString("$mountId.certificate_alias", certificateAlias)
        }
    }

    /** Inserts a mount without credentials (like it exists before the migration). */
    private fun insertMount(id: Long) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO webdav_mount (id, name, url) VALUES (?, ?, ?)", arrayOf<Any>(id, "Mount $id", "https://example.com/$id/")
        )
    }

    /**
     * The migration is blocking and uses `runBlocking` internally (Room runs it on its own thread), but the injected IO
     * dispatcher is a test dispatcher that only runs when the test scheduler advances. So the migration runs on the real
     * [Dispatchers.IO] (not the injected one), while the suspended test body lets `runTest` advance the scheduler.
     */
    private suspend fun migrate() = withContext(Dispatchers.IO) {
        migration.onPostMigrate(db.openHelper.writableDatabase)
    }

    private suspend fun credentials(mountId: Long): Credentials? {
        return mountDao.getCredentials(mountId)?.let { credentialsMapper.decrypt(it, mountId) }
    }

    private fun legacyFileExists() =
        File(context.applicationInfo.dataDir, "shared_prefs/$LEGACY_PREF_FILE_NAME.xml").exists()


    @Test
    fun testMigrate_NoLegacyPrefs() = runTest {
        insertMount(1)

        migrate()

        assertNull(credentials(1))
        assertFalse(legacyFileExists())
    }

    @Test
    fun testMigrate_BasicCredentials() = runTest {
        insertMount(1)
        writeLegacy(1, "user", "secret", null)

        migrate()

        assertEquals(Credentials(username = "user", password = "secret".toSensitiveString()), credentials(1))
    }

    @Test
    fun testMigrate_CertificateAlias() = runTest {
        insertMount(2)
        writeLegacy(2, null, null, "my-alias")

        migrate()

        assertEquals(Credentials(certificateAlias = "my-alias"), credentials(2))
    }

    @Test
    fun testMigrate_MultipleMounts() = runTest {
        insertMount(1)
        insertMount(23)
        writeLegacy(1, "user1", "pass1", null)
        writeLegacy(23, "user23", "pass23", null)

        migrate()

        assertEquals(Credentials(username = "user1", password = "pass1".toSensitiveString()), credentials(1))
        assertEquals(Credentials(username = "user23", password = "pass23".toSensitiveString()), credentials(23))
    }

    @Test
    fun testMigrate_MountWithoutCredentials_IsSkipped() = runTest {
        insertMount(1)
        insertMount(2)
        writeLegacy(1, "user", "secret", null)
        legacyPrefs().edit(commit = true) {
            putBoolean("2.has_credentials", false)
            putString("2.user_name", "stale")
        }

        migrate()

        assertEquals(Credentials(username = "user", password = "secret".toSensitiveString()), credentials(1))
        assertNull(credentials(2))
    }

    @Test
    fun testMigrate_CredentialsOfRemovedMount_AreIgnored() = runTest {
        writeLegacy(5, "user", "secret", null)      // no such mount in DB

        migrate()

        assertNull(credentials(5))
        assertFalse(legacyFileExists())
    }

    @Test
    fun testMigrate_PasswordIsEncrypted() = runTest {
        insertMount(1)
        writeLegacy(1, "user", "secret", null)

        migrate()

        val stored = db.openHelper.readableDatabase.query("SELECT credentials FROM webdav_mount WHERE id=1").use { cursor ->
            cursor.moveToFirst()
            cursor.getString(0)
        }
        assertFalse(stored.contains("secret"))
        assertTrue(stored.contains("user"))
    }

    @Test
    fun testMigrate_DeletesLegacyPrefs() = runTest {
        insertMount(1)
        writeLegacy(1, "user", "secret", null)
        assertTrue(legacyFileExists())

        migrate()

        assertFalse(legacyFileExists())
    }

    @Test
    fun testMigrate_RunTwice_IsIdempotent() = runTest {
        insertMount(1)
        writeLegacy(1, "user", "secret", null)

        migrate()
        migrate()       // legacy prefs are gone now → no-op

        assertEquals(Credentials(username = "user", password = "secret".toSensitiveString()), credentials(1))
    }


    companion object {
        private const val LEGACY_PREF_FILE_NAME = "webdav_credentials"
    }

}
