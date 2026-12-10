/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.contacts.handler

import android.content.ContentValues
import android.provider.ContactsContract.CommonDataKinds.Relation
import at.bitfire.synctools.mapping.contacts.Contact
import at.bitfire.synctools.vcard.property.CustomType
import ezvcard.parameter.RelatedType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RelationHandlerTest {

    @Test
    fun `handle() with empty NAME adds no relation`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            putNull(Relation.NAME)
        }, contact)
        contact.relations.shouldBeEmpty()
    }

    @Test
    fun `handle() with NAME sets text`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "A Friend")
            put(Relation.TYPE, Relation.TYPE_FRIEND)
        }, contact)
        contact.relations[0].text shouldBe "A Friend"
    }


    @Test
    fun `handle() with TYPE_ASSISTANT sets ASSISTANT and CO_WORKER types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_ASSISTANT)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.ASSISTANT, RelatedType.CO_WORKER)
    }

    @Test
    fun `handle() with TYPE_BROTHER sets BROTHER and SIBLING types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_BROTHER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.BROTHER, RelatedType.SIBLING)
    }

    @Test
    fun `handle() with TYPE_CHILD sets CHILD type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_CHILD)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.CHILD)
    }

    @Test
    fun `handle() with TYPE_CUSTOM without label sets no type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_CUSTOM)
        }, contact)
        contact.relations[0].types.shouldBeEmpty()
    }

    @Test
    fun `handle() with TYPE_CUSTOM with label sets label as type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_CUSTOM)
            put(Relation.LABEL, "Consultant")
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.get("consultant"))
    }

    @Test
    fun `handle() with TYPE_DOMESTIC_PARTNER sets DOMESTIC_PARTNER and SPOUSE types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_DOMESTIC_PARTNER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.DOMESTIC_PARTNER, RelatedType.SPOUSE)
    }

    @Test
    fun `handle() with TYPE_FATHER sets FATHER and PARENT types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_FATHER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.FATHER, RelatedType.PARENT)
    }

    @Test
    fun `handle() with TYPE_FRIEND sets FRIEND type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_FRIEND)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.FRIEND)
    }

    @Test
    fun `handle() with TYPE_MANAGER sets MANAGER and CO_WORKER types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_MANAGER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.MANAGER, RelatedType.CO_WORKER)
    }

    @Test
    fun `handle() with TYPE_MOTHER sets MOTHER and PARENT types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_MOTHER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.MOTHER, RelatedType.PARENT)
    }

    @Test
    fun `handle() with TYPE_PARENT sets PARENT type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_PARENT)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.PARENT)
    }

    @Test
    fun `handle() with TYPE_PARTNER sets PARTNER type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_PARTNER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.PARTNER)
    }

    @Test
    fun `handle() with TYPE_REFERRED_BY sets REFERRED_BY type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_REFERRED_BY)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.REFERRED_BY)
    }

    @Test
    fun `handle() with TYPE_RELATIVE sets KIN type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_RELATIVE)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.KIN)
    }

    @Test
    fun `handle() with TYPE_SISTER sets SISTER and SIBLING types`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_SISTER)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(CustomType.Related.SISTER, RelatedType.SIBLING)
    }

    @Test
    fun `handle() with TYPE_SPOUSE sets SPOUSE type`() {
        val contact = Contact()
        RelationHandler.handle(ContentValues().apply {
            put(Relation.NAME, "Somebody")
            put(Relation.TYPE, Relation.TYPE_SPOUSE)
        }, contact)
        contact.relations[0].types.toTypedArray() shouldBe arrayOf(RelatedType.SPOUSE)
    }

}