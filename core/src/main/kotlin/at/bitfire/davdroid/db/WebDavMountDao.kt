/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import at.bitfire.davdroid.security.EncryptedCredentials
import kotlinx.coroutines.flow.Flow

@Dao
interface WebDavMountDao {

    @Delete
    suspend fun delete(mount: WebDavMount)

    @Query("SELECT * FROM webdav_mount ORDER BY name, url")
    suspend fun getAll(): List<WebDavMount>

    @Query("SELECT * FROM webdav_mount ORDER BY name, url")
    fun getAllFlow(): Flow<List<WebDavMount>>

    /**
     * @return the credentials of the mount, or `null` if the mount doesn't exist or has no credentials
     */
    @Query("SELECT credentials FROM webdav_mount WHERE id=:id")
    suspend fun getCredentials(id: Long): EncryptedCredentials?

    @Query("SELECT * FROM webdav_mount WHERE id=:id")
    suspend fun getById(id: Long): WebDavMount

    @Insert
    suspend fun insert(mount: WebDavMount): Long

    @Query("UPDATE webdav_mount SET credentials=:credentials WHERE id=:id")
    suspend fun updateCredentials(id: Long, credentials: EncryptedCredentials?)


    // complex queries

    /**
     * Gets a list of mounts with the quotas of their root document, if available.
     */
    @Query("SELECT webdav_mount.*, quotaAvailable, quotaUsed FROM webdav_mount " +
            "LEFT JOIN webdav_document ON (webdav_mount.id=webdav_document.mountId AND webdav_document.parentId IS NULL) " +
            "ORDER BY webdav_mount.name, webdav_mount.url")
    fun getAllWithQuotaFlow(): Flow<List<WebDavMountWithQuota>>

}