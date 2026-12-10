/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.util

import at.bitfire.synctools.util.SensitiveString.Companion.toSensitiveString
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test

class SensitiveStringTest {

    private data class UsernameAndPassword(
        val username: String,
        val password: SensitiveString
    )

    @Test
    fun `equals (other object)`() {
        val password = "some-password".toSensitiveString()
        password shouldNotBe Any()
    }

    @Test
    fun `equals (other password)`() {
        val password = "some-password".toSensitiveString()
        password shouldNotBe "other-password".toSensitiveString()
    }

    @Test
    fun `equals (same password)`() {
        val password = "some-password".toSensitiveString()
        password shouldBe "some-password".toSensitiveString()
    }

    @Test
    fun `toString in data class`() {
        val credentials = UsernameAndPassword(
            "some-user",
            "some-password".toSensitiveString()
        )

        val logMessage = "Credentials: $credentials"
        logMessage shouldBe "Credentials: UsernameAndPassword(username=some-user, password=*****)"
    }

}