/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Organization
import at.bitfire.synctools.mapping.contacts.Contact
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrganizationHandlerTest {

    @Test
    fun `handle() with JOB_DESCRIPTION sets job description`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            put(Organization.JOB_DESCRIPTION, "Job Description")
        }, contact)
        contact.jobDescription shouldBe "Job Description"
    }


    @Test
    fun `handle() with TITLE sets job title`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            put(Organization.TITLE, "Job Title")
        }, contact)
        contact.jobTitle shouldBe "Job Title"
    }


    @Test
    fun `handle() with empty COMPANY and DEPARTMENT sets no organization`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            putNull(Organization.COMPANY)
            putNull(Organization.DEPARTMENT)
        }, contact)
        contact.organization.shouldBeNull()
    }

    @Test
    fun `handle() with COMPANY sets organization`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            put(Organization.COMPANY, "Company")
        }, contact)
        contact.organization!!.values.shouldBeSingle() shouldBe "Company"
    }

    @Test
    fun `handle() with COMPANY and DEPARTMENT sets organization with both values`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            put(Organization.COMPANY, "Company")
            put(Organization.DEPARTMENT, "Department")
        }, contact)
        contact.organization!!.values.shouldContainExactly("Company", "Department")
    }

    @Test
    fun `handle() with DEPARTMENT sets organization`() {
        val contact = Contact()
        OrganizationHandler.handle(ContentValues().apply {
            put(Organization.DEPARTMENT, "Department")
        }, contact)
        contact.organization!!.values.shouldBeSingle() shouldBe "Department"

    }

}