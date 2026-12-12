/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.preconfiguredsettings.shared

import com.davx5.feature.preconfiguredsettings.shared.PreconfiguredSettings.BasicAuthCredentials
import io.kotest.matchers.shouldBe
import org.junit.Test

class PreconfiguredSettingsTest {

    private val missing = BasicAuthCredentials()
    private val provided = BasicAuthCredentials(username = "bob", password = "secret")

    // shouldAskForUsername

    @Test
    fun shouldAskForUsername_requiredMissingNotEntered() {
        missing.shouldAskForUsername(null) shouldBe true
        missing.shouldAskForUsername(BasicAuthCredentials(username = "")) shouldBe true
        missing.shouldAskForUsername(BasicAuthCredentials(username = "  ")) shouldBe true
    }

    @Test
    fun shouldAskForUsername_requiredMissingEntered() {
        missing.shouldAskForUsername(BasicAuthCredentials(username = "alice")) shouldBe false
    }

    @Test
    fun shouldAskForUsername_requiredProvided() {
        provided.shouldAskForUsername(null) shouldBe false
    }

    @Test
    fun shouldAskForUsername_notRequired() {
        BasicAuthCredentials(usernameRequired = false).shouldAskForUsername(null) shouldBe false
    }

    // shouldAskForPassword

    @Test
    fun shouldAskForPassword_requiredMissingNotEntered() {
        missing.shouldAskForPassword(null) shouldBe true
        missing.shouldAskForPassword(BasicAuthCredentials(password = "")) shouldBe true
        missing.shouldAskForPassword(BasicAuthCredentials(password = "  ")) shouldBe true
    }

    @Test
    fun shouldAskForPassword_requiredMissingEntered() {
        missing.shouldAskForPassword(BasicAuthCredentials(password = "hunter2")) shouldBe false
    }

    @Test
    fun shouldAskForPassword_requiredProvided() {
        provided.shouldAskForPassword(null) shouldBe false
    }

    @Test
    fun shouldAskForPassword_notRequired() {
        BasicAuthCredentials(passwordRequired = false).shouldAskForPassword(null) shouldBe false
    }

    // actionRequired

    @Test
    fun actionRequired_noBasicAuth() {
        PreconfiguredSettings(baseRoot = "https://example.com").actionRequired(null) shouldBe false
    }

    @Test
    fun actionRequired_onlyPasswordMissing() {
        val settings = PreconfiguredSettings(basicAuth = BasicAuthCredentials(username = "bob"))
        settings.actionRequired(null) shouldBe true
        settings.actionRequired(BasicAuthCredentials(password = "hunter2")) shouldBe false
    }

    // overrideWith

    @Test
    fun overrideWith_null() {
        provided.overrideWith(null) shouldBe provided
    }

    @Test
    fun overrideWith_replacesValues() {
        provided.overrideWith(BasicAuthCredentials(username = "alice", password = "hunter2")) shouldBe
            BasicAuthCredentials(username = "alice", password = "hunter2")
    }

    @Test
    fun overrideWith_blankDoesNotReplace() {
        provided.overrideWith(BasicAuthCredentials(username = "", password = "  ")) shouldBe provided
    }

    @Test
    fun overrideWith_onlyPasswordEntered_keepsProvidedUsername() {
        val settings = BasicAuthCredentials(username = "bob")
        settings.overrideWith(BasicAuthCredentials(username = null, password = "hunter2")) shouldBe
            BasicAuthCredentials(username = "bob", password = "hunter2")
    }

    @Test
    fun overrideWith_keepsRequiredFlags() {
        BasicAuthCredentials(usernameRequired = false, passwordRequired = false)
            .overrideWith(BasicAuthCredentials(username = "alice")) shouldBe
            BasicAuthCredentials(usernameRequired = false, username = "alice", passwordRequired = false)
    }
}
