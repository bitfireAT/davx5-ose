/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import at.bitfire.davdroid.security.EncryptedCredentials
import io.ktor.http.Url

@Entity(tableName = "webdav_mount")
data class WebDavMount(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** display name of the WebDAV mount */
    val name: String,

    /** URL of the WebDAV service, including trailing slash */
    val url: Url,

    /** credentials to access the mount (password and auth state are stored encrypted) */
    val credentials: EncryptedCredentials? = null
)