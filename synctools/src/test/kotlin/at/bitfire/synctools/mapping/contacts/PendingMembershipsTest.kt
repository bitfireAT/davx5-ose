/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test

class PendingMembershipsTest {

    @Test
    fun `toString() with empty set returns empty string`() {
        PendingMemberships(emptySet()).toString() shouldBe ""
    }

    @Test
    fun `toString() with single UID returns UID`() {
        PendingMemberships(setOf("uid1")).toString() shouldBe "uid1"
    }

    @Test
    fun `toString() with multiple UIDs returns one UID per line`() {
        val result = PendingMemberships(setOf("uid1", "uid2")).toString()
        result.split('\n').toSet() shouldBe setOf("uid1", "uid2")
    }

    @Test
    fun `fromString() with empty string returns no UIDs`() {
        PendingMemberships.fromString("").uids.shouldBeEmpty()
    }

    @Test
    fun `fromString() with single UID returns UID`() {
        PendingMemberships.fromString("uid1").uids shouldBe setOf("uid1")
    }

    @Test
    fun `fromString() with multiple lines returns all UIDs`() {
        PendingMemberships.fromString("uid1\nuid2").uids shouldBe setOf("uid1", "uid2")
    }

    @Test
    fun `fromString() of toString() returns original UIDs`() {
        val original = setOf("alice@example.com", "bob@example.com", "carol@example.com")
        PendingMemberships.fromString(PendingMemberships(original).toString()).uids shouldBe original
    }

}
