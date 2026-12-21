/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db.migration

import android.content.Context
import androidx.room.ProvidedAutoMigrationSpec
import androidx.room.migration.AutoMigrationSpec
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.sqlite.db.SupportSQLiteDatabase
import at.bitfire.davdroid.security.CredentialsMapper
import at.bitfire.davdroid.security.EncryptedCredentials
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject

/**
 * Adds `webdav_mount.credentials` (the column itself is added by the auto-migration) and moves the WebDAV credentials
 * there.
 *
 * Credentials used to be stored as separate entries in [EncryptedSharedPreferences] (deprecated by Jetpack), with keys
 * in the format `<mountId>.<name>`. They are serialized as [EncryptedCredentials] (password and auth state encrypted
 * with the Android Keystore, bound to the mount ID) and the legacy preferences are deleted afterwards.
 *
 * If some credentials can't be migrated, the affected mounts have no credentials, so that the user is asked to log in
 * again. The legacy preferences are deleted in any case: the migration runs only once, so there would be no retry, and
 * the old secrets (and the deprecated crypto code) shouldn't linger.
 */
@ProvidedAutoMigrationSpec
class AutoMigration23 @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentialsMapper: CredentialsMapper,
    private val logger: Logger
) : AutoMigrationSpec {

    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        // don't create legacy preferences (and a master key) if there's nothing to migrate
        val legacyFile = File(context.applicationInfo.dataDir, "shared_prefs/$LEGACY_PREF_FILE_NAME.xml")
        if (!legacyFile.exists())
            return

        try {
            @Suppress("DEPRECATION") val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            @Suppress("DEPRECATION") val legacy = EncryptedSharedPreferences.create(context, LEGACY_PREF_FILE_NAME, masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)

            val mountIds = legacy.all.keys.mapNotNull { it.substringBefore('.').toLongOrNull() }.toSet()
            for (mountId in mountIds) {
                if (!legacy.getBoolean("$mountId.$HAS_CREDENTIALS", false))
                    continue

                try {
                    val credentials = Credentials(
                        legacy.getString("$mountId.$USER_NAME", null),
                        legacy.getString("$mountId.$PASSWORD", null)?.toSensitiveString(),
                        legacy.getString("$mountId.$CERTIFICATE_ALIAS", null)
                    )
                    val encryptedCredentials = runBlocking { credentialsMapper.encrypt(credentials, mountId) }   // Room runs migrations on its own thread
                    val json = Json.encodeToString(EncryptedCredentials.serializer(), encryptedCredentials)
                    db.execSQL("UPDATE webdav_mount SET credentials=? WHERE id=?", arrayOf<Any>(json, mountId))
                    logger.fine("Migrated credentials of WebDAV mount $mountId")
                } catch (e: Exception) {
                    logger.log(Level.SEVERE, "Couldn't migrate credentials of WebDAV mount $mountId", e)
                }
            }
        } catch (e: Exception) {
            logger.log(Level.SEVERE, "Couldn't read legacy WebDAV credentials", e)
        }

        context.deleteSharedPreferences(LEGACY_PREF_FILE_NAME)
    }


    companion object {
        private const val LEGACY_PREF_FILE_NAME = "webdav_credentials"
        private const val HAS_CREDENTIALS = "has_credentials"
        private const val USER_NAME = "user_name"
        private const val PASSWORD = "password"
        private const val CERTIFICATE_ALIAS = "certificate_alias"
    }


    @Module
    @InstallIn(SingletonComponent::class)
    abstract class AutoMigrationModule {
        @Binds
        @IntoSet
        abstract fun provide(impl: AutoMigration23): AutoMigrationSpec
    }

}
