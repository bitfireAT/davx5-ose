/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.storage.contacts.AddressContract
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UnknownPropertiesBuilderTest {

    @Test
    fun `build() without unknown properties returns no rows`() {
        UnknownPropertiesBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with unknown properties sets UNKNOWN_PROPERTIES`() {
        UnknownPropertiesBuilder(Uri.EMPTY, null, Contact().apply {
            unknownProperties = "X-TEST:12345"
        }, false).build().also { result ->
            assertSoftly(result.shouldBeSingle().values) {
                get(AddressContract.UnknownProperty.MIMETYPE) shouldBe AddressContract.UnknownProperty.CONTENT_ITEM_TYPE
                get(AddressContract.UnknownProperty.UNKNOWN_PROPERTIES) shouldBe "X-TEST:12345"
            }
        }
    }

}
