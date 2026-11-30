/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import at.bitfire.davdroid.settings.Credentials
import io.ktor.http.Url

@Entity(tableName = "webdav_mount")
data class WebDavMount(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** display name of the WebDAV mount */
    val name: String,

    /** URL of the WebDAV service, including trailing slash */
    val url: Url,

    /** credentials to access the mount (password and auth state are stored encrypted, see [at.bitfire.davdroid.security.CredentialsSerializer]) */
    val credentials: Credentials? = null
)