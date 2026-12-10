/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.builder

import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds
import at.bitfire.synctools.mapping.contacts.Contact
import ezvcard.property.Organization
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrganizationBuilderTest {

    @Test
    fun `build() without organization returns no rows`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact(), false).build().also { result ->
            result.shouldBeEmpty()
        }
    }

    @Test
    fun `build() with empty organization returns no rows`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            organization = Organization()
        }, false).build().also { result ->
            result.shouldBeEmpty()
        }
    }


    @Test
    fun `build() with job description sets JOB_DESCRIPTION`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            jobDescription = "Job Description"
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Organization.JOB_DESCRIPTION] shouldBe "Job Description"
        }
    }


    @Test
    fun `build() sets MIMETYPE`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            jobDescription = "Job Description"
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Organization.MIMETYPE] shouldBe CommonDataKinds.Organization.CONTENT_ITEM_TYPE
        }
    }


    @Test
    fun `build() with only company sets COMPANY`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            organization = Organization().apply {
                values.add("Organization")
            }
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(CommonDataKinds.Organization.COMPANY) shouldBe "Organization"
                get(CommonDataKinds.Organization.DEPARTMENT).shouldBeNull()
            }
        }
    }

    @Test
    fun `build() with company and department sets COMPANY and DEPARTMENT`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            organization = Organization().apply {
                values.add("Organization")
                values.add("Department")
            }
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(CommonDataKinds.Organization.COMPANY) shouldBe "Organization"
                get(CommonDataKinds.Organization.DEPARTMENT) shouldBe "Department"
            }
        }
    }

    @Test
    fun `build() with company and multiple departments joins DEPARTMENT`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            organization = Organization().apply {
                values.add("Organization")
                values.add("Department")
                values.add("Division")
            }
        }, false).build().also { result ->
            assertSoftly(result[0].values) {
                get(CommonDataKinds.Organization.COMPANY) shouldBe "Organization"
                get(CommonDataKinds.Organization.DEPARTMENT) shouldBe "Department / Division"
            }
        }
    }


    @Test
    fun `build() with job title sets TITLE`() {
        OrganizationBuilder(Uri.EMPTY, null, Contact().apply {
            jobTitle = "Job Title"
        }, false).build().also { result ->
            result[0].values[CommonDataKinds.Organization.TITLE] shouldBe "Job Title"
        }
    }

}