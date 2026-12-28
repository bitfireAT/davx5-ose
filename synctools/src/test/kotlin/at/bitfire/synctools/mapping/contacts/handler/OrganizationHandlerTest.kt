/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Organization
import at.bitfire.synctools.mapping.contacts.Contact
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrganizationHandlerTest {

    @Test
    fun `job description`() {
        val contact = handle(Organization.JOB_DESCRIPTION to "Job Description")

        contact.jobDescription shouldBe "Job Description"
    }

    @Test
    fun `job title`() {
        val contact = handle(Organization.TITLE to "Job Title")

        contact.jobTitle shouldBe "Job Title"
    }

    @Test
    fun `organization without values`() {
        val contact = handle(Organization.COMPANY to null, Organization.DEPARTMENT to null)

        contact.organization.shouldBeNull()
    }

    @Test
    fun `organization with company`() {
        val contact = handle(Organization.COMPANY to "Company")

        contact.organization.shouldNotBeNull().values shouldContainExactly listOf("Company")
    }

    @Test
    fun `organization with company and department`() {
        val contact = handle(Organization.COMPANY to "Company", Organization.DEPARTMENT to "Department")

        contact.organization.shouldNotBeNull().values shouldContainExactly listOf("Company", "Department")
    }

    @Test
    fun `organization with department has an empty company`() {
        val contact = handle(Organization.DEPARTMENT to "Department")

        contact.organization.shouldNotBeNull().values shouldContainExactly listOf("", "Department")
    }


    // helpers

    private fun handle(vararg columns: Pair<String, String?>): Contact {
        val values = ContentValues()
        for ((name, value) in columns)
            values.put(name, value)

        val contact = Contact()
        OrganizationHandler.handle(values, contact)
        return contact
    }

}
