/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.content.Context
import android.provider.DocumentsContract
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.security.CredentialDecryptionException
import at.bitfire.davdroid.security.CredentialsMapper
import at.bitfire.davdroid.settings.Credentials
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

class WebDavMountRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentialsMapper: CredentialsMapper,
    db: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val webDavUrlChecker: WebDavUrlChecker
) {

    private val mountDao = db.webDavMountDao()
    private val documentDao = db.webDavDocumentDao()

    /**
     * Checks whether an HTTP endpoint supports WebDAV and if it does, adds it as a new WebDAV mount.
     *
     * @param url         URL of the HTTP endpoint
     * @param displayName display name of the mount
     * @param credentials credentials to use for the mount
     *
     * @return `true` if the mount was added successfully, `false` if the endpoint doesn't support WebDAV
     */
    suspend fun addMount(
        url: Url,
        displayName: String,
        credentials: Credentials?
    ): Boolean {
        val webdavUrl = webDavUrlChecker.getWebDavUrl(url, credentials) ?: return false

        // create in database
        val mount = WebDavMount(
            url = webdavUrl,
            name = displayName
        )
        val id = mountDao.insert(mount)

        // The credentials are bound to the mount ID, which is only known after inserting. A mount without credentials
        // (in case this fails halfway) just makes the user authenticate again.
        if (credentials != null)
            mountDao.updateCredentials(id, credentialsMapper.encrypt(credentials, id))

        // notify content URI listeners
        DocumentProviderUtils.notifyMountsChanged(context)

        return true
    }

    suspend fun delete(mount: WebDavMount) {
        // remove mount (including its credentials) from database
        mountDao.delete(mount)

        // notify content URI listeners
        DocumentProviderUtils.notifyMountsChanged(context)
    }

    /**
     * @return the credentials of the mount, or `null` if the mount doesn't exist, has no credentials or
     * the stored credentials can't be decrypted (for instance because the Keystore key is lost after a
     * device restore). In the latter case requests are sent without credentials, so that the user is
     * asked to authenticate again.
     */
    suspend fun getCredentials(mountId: Long): Credentials? {
        val encrypted = mountDao.getCredentials(mountId) ?: return null
        return try {
            credentialsMapper.decrypt(encrypted, mountId)
        } catch (e: CredentialDecryptionException) {
            logger.log(Level.WARNING, "Couldn't decrypt credentials of WebDAV mount $mountId", e)
            null
        }
    }

    fun getAllFlow() = mountDao.getAllFlow()

    fun getAllWithRootFlow() = mountDao.getAllWithQuotaFlow()

    suspend fun refreshAllQuota() {
        val resolver = context.contentResolver

        withContext(ioDispatcher) {
            // list the root folder of each mount, which refreshes its quota
            mountDao.getAll().forEach { mount ->
                documentDao.getOrCreateRoot(mount).let { root ->
                    var loading = true
                    while (loading) {
                        val rootChildrenUri = DocumentProviderUtils.childrenUri(context, root.id)
                        resolver.query(rootChildrenUri, null, null, null, null)?.use { cursor ->
                            loading = cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING)
                        }

                        if (loading)        // still loading, wait a bit
                            delay(100.milliseconds)
                    }
                }
            }
        }
    }
}
