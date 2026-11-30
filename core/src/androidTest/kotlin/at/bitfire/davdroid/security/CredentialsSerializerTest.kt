/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.security

import at.bitfire.davdroid.settings.Credentials
import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import net.openid.appauth.AuthState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class CredentialsSerializerTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var serializer: CredentialsSerializer

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    private fun authState() =
        AuthState.jsonDeserialize("""{"refreshToken":"secret-refresh-token","scope":"openid"}""")

    @Test
    fun testRoundTrip_AllFields() {
        val original = Credentials("user", "secret".toSensitiveString(), "alias", authState())

        val decoded = Json.decodeFromString(serializer, Json.encodeToString(serializer, original))

        assertEquals("user", decoded.username)
        assertEquals("secret", decoded.password?.asString())
        assertEquals("alias", decoded.certificateAlias)
        assertEquals("secret-refresh-token", decoded.authState?.refreshToken)
    }

    @Test
    fun testRoundTrip_OnlyUsername() {
        val decoded = Json.decodeFromString(serializer, Json.encodeToString(serializer, Credentials(username = "user")))
        assertEquals(Credentials(username = "user"), decoded)
    }

    @Test
    fun testSecretsAreNotStoredInPlaintext() {
        val json = Json.encodeToString(serializer, Credentials("user", "secret".toSensitiveString(), null, authState()))

        assertFalse(json.contains("secret"))
        assertFalse(json.contains("refreshToken"))
        assertTrue(json.contains("user"))
    }

    @Test
    fun testCiphertextsCantBeSwappedBetweenFields() {
        val json = Json.encodeToString(serializer, Credentials(password = "secret".toSensitiveString(), authState = authState()))
        val obj = Json.parseToJsonElement(json).jsonObject
        val swapped = JsonObject(obj + mapOf("password" to obj["authState"]!!, "authState" to obj["password"]!!))

        assertTrue(runCatching { Json.decodeFromString(serializer, swapped.toString()) }.isFailure)
    }

}
