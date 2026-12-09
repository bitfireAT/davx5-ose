/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import android.content.Context
import android.provider.DocumentsContract
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.security.CredentialsMapper
import at.bitfire.davdroid.settings.Credentials
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

class WebDavMountRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentialsMapper: CredentialsMapper,
    db: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val webDavUrlChecker: WebDavUrlChecker
) {

    private val mountDao = db.webDavMountDao()
    private val documentDao = db.webDavDocumentDao()

    /** authority of our WebDAV document provider ([DavDocumentsProvider]) */
    private val authority = context.getString(R.string.webdav_authority)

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
     * @return the credentials of the mount, or `null` if the mount doesn't exist or has no credentials
     */
    suspend fun getCredentials(mountId: Long): Credentials? =
        mountDao.getCredentials(mountId)?.let { credentialsMapper.decrypt(it, mountId) }

    fun getAllFlow() = mountDao.getAllFlow()

    fun getAllWithRootFlow() = mountDao.getAllWithQuotaFlow()

    suspend fun refreshAllQuota() {
        val resolver = context.contentResolver

        withContext(ioDispatcher) {
            // query root document of each mount to refresh quota
            mountDao.getAll().forEach { mount ->
                documentDao.getOrCreateRoot(mount).let { root ->
                    var loading = true
                    while (loading) {
                        val rootDocumentUri = DocumentsContract.buildChildDocumentsUri(authority, root.id.toString())
                        resolver.query(rootDocumentUri, null, null, null, null)?.use { cursor ->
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
