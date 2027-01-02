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
    fun `shouldAskForUsername - missing and not entered`() {
        missing.shouldAskForUsername(null) shouldBe true
        missing.shouldAskForUsername(BasicAuthCredentials(password = "x")) shouldBe true
    }

    @Test
    fun `shouldAskForUsername - missing and entered`() {
        missing.shouldAskForUsername(BasicAuthCredentials(username = "alice")) shouldBe false
    }

    @Test
    fun `shouldAskForUsername - missing and entered empty`() {
        missing.shouldAskForUsername(BasicAuthCredentials(username = "")) shouldBe false
    }

    @Test
    fun `shouldAskForUsername - provided`() {
        provided.shouldAskForUsername(null) shouldBe false
    }

    @Test
    fun `shouldAskForUsername - provided empty`() {
        BasicAuthCredentials(username = "").shouldAskForUsername(null) shouldBe false
    }

    // shouldAskForPassword

    @Test
    fun `shouldAskForPassword - missing and not entered`() {
        missing.shouldAskForPassword(null) shouldBe true
        missing.shouldAskForPassword(BasicAuthCredentials(username = "x")) shouldBe true
    }

    @Test
    fun `shouldAskForPassword - missing and entered`() {
        missing.shouldAskForPassword(BasicAuthCredentials(password = "hunter2")) shouldBe false
    }

    @Test
    fun `shouldAskForPassword - missing and entered empty`() {
        missing.shouldAskForPassword(BasicAuthCredentials(password = "")) shouldBe false
    }

    @Test
    fun `shouldAskForPassword - provided`() {
        provided.shouldAskForPassword(null) shouldBe false
    }

    @Test
    fun `shouldAskForPassword - provided empty`() {
        BasicAuthCredentials(password = "").shouldAskForPassword(null) shouldBe false
    }

    // actionRequired

    @Test
    fun `actionRequired - no basic auth`() {
        PreconfiguredSettings(baseRoot = "https://example.com").actionRequired(null) shouldBe false
    }

    @Test
    fun `actionRequired - empty basic auth asks for both`() {
        PreconfiguredSettings(basicAuth = BasicAuthCredentials()).actionRequired(null) shouldBe true
    }

    @Test
    fun `actionRequired - only password missing`() {
        val settings = PreconfiguredSettings(basicAuth = BasicAuthCredentials(username = "bob"))

        settings.actionRequired(null) shouldBe true
        settings.actionRequired(BasicAuthCredentials(password = "hunter2")) shouldBe false
    }

    @Test
    fun `actionRequired - blank password provided`() {
        val settings = PreconfiguredSettings(basicAuth = BasicAuthCredentials(username = "bob", password = ""))

        settings.actionRequired(null) shouldBe false
    }

    // overrideWith

    @Test
    fun `overrideWith - null`() {
        provided.overrideWith(null) shouldBe provided
    }

    @Test
    fun `overrideWith - replaces values`() {
        provided.overrideWith(BasicAuthCredentials(username = "alice", password = "hunter2")) shouldBe
            BasicAuthCredentials(username = "alice", password = "hunter2")
    }

    @Test
    fun `overrideWith - empty values are valid and replace`() {
        provided.overrideWith(BasicAuthCredentials(username = "", password = "")) shouldBe
            BasicAuthCredentials(username = "", password = "")
    }

    @Test
    fun `overrideWith - only password entered keeps provided username`() {
        BasicAuthCredentials(username = "bob")
            .overrideWith(BasicAuthCredentials(username = null, password = "hunter2")) shouldBe
            BasicAuthCredentials(username = "bob", password = "hunter2")
    }
}
