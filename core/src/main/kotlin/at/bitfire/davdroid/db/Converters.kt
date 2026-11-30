/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter
import at.bitfire.dav4jvm.ktor.toContentTypeOrNull
import at.bitfire.dav4jvm.ktor.toUrlOrNull
import at.bitfire.davdroid.security.CredentialsSerializer
import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import io.ktor.http.ContentType
import io.ktor.http.Url
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * Room type converters. Needs to be provided to the Room builder with `addTypeConverter`
 * because it has dependencies (see [ProvidedTypeConverter]).
 */
@ProvidedTypeConverter
class Converters @Inject constructor(
    private val credentialsSerializer: CredentialsSerializer
) {

    @TypeConverter
    fun credentialsToString(credentials: Credentials?): String? =
        credentials?.let { Json.encodeToString(credentialsSerializer, it) }

    @TypeConverter
    fun stringToCredentials(value: String?): Credentials? =
        value?.let { Json.decodeFromString(credentialsSerializer, it) }

    @TypeConverter
    fun urlToString(url: Url?) =
        url?.toString()

    @TypeConverter
    fun contentTypeToString(contentType: ContentType?) =
        contentType?.toString()

    @TypeConverter
    fun sensitiveStringToString(value: SensitiveString?) =
        value?.asString()

    @TypeConverter
    fun stringToUrl(url: String?): Url? =
        url?.toUrlOrNull()

    @TypeConverter
    fun stringToContentType(mimeType: String?): ContentType? =
        mimeType?.toContentTypeOrNull()

    @TypeConverter
    fun stringToSensitiveString(value: String?): SensitiveString? =
        value?.toSensitiveString()

}