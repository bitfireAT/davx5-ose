/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.contacts.AddressContract
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.maps.shouldContainAll
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UnknownPropertiesBuilderTest {

    @Test
    fun `build() without unknown properties returns no rows`() {
        val result = UnknownPropertiesBuilder(Uri.EMPTY, null, Contact(), false).build()

        result.shouldBeEmpty()
    }

    @Test
    fun `build() with unknown properties sets UNKNOWN_PROPERTIES`() {
        val result = UnknownPropertiesBuilder(Uri.EMPTY, null, Contact().apply {
            unknownProperties = "X-TEST:12345"
        }, false).build()

        result.shouldBeSingle().values shouldContainAll mapOf(
            AddressContract.UnknownProperty.MIMETYPE to AddressContract.UnknownProperty.CONTENT_ITEM_TYPE,
            AddressContract.UnknownProperty.UNKNOWN_PROPERTIES to "X-TEST:12345"
        )
    }

}
