/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.handler

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.parameter.RelType
import net.fortuna.ical4j.model.property.RelatedTo
import org.dmfs.tasks.contract.TaskContract.Property.Relation
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RelationsHandlerTest {

    private val handler = RelationsHandler()


    @Test
    fun `No relation without UID`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_TYPE to Relation.RELTYPE_PARENT
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        task.getProperties<RelatedTo>(Property.RELATED_TO).shouldBeEmpty()
    }

    @Test
    fun `Parent relation`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "parent-uid",
                Relation.RELATED_TYPE to Relation.RELTYPE_PARENT
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        val relatedToList = task.getProperties<RelatedTo>(Property.RELATED_TO)
        relatedToList.shouldBeSingle() shouldBe RelatedTo(ParameterList(listOf(RelType.PARENT)), "parent-uid")
    }

    @Test
    fun `Child relation`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "child-uid",
                Relation.RELATED_TYPE to Relation.RELTYPE_CHILD
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        val relatedToList = task.getProperties<RelatedTo>(Property.RELATED_TO)
        relatedToList.shouldBeSingle() shouldBe RelatedTo(ParameterList(listOf(RelType.CHILD)), "child-uid")
    }

    @Test
    fun `Sibling relation`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "sibling-uid",
                Relation.RELATED_TYPE to Relation.RELTYPE_SIBLING
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        val relatedToList = task.getProperties<RelatedTo>(Property.RELATED_TO)
        relatedToList.shouldBeSingle() shouldBe RelatedTo(ParameterList(listOf(RelType.SIBLING)), "sibling-uid")
    }

    @Test
    fun `Default to parent when type not specified`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "default-uid"
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        val relatedToList = task.getProperties<RelatedTo>(Property.RELATED_TO)
        relatedToList.shouldBeSingle() shouldBe RelatedTo(ParameterList(listOf(RelType.PARENT)), "default-uid")
    }

    @Test
    fun `Multiple relations accumulate`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "parent-uid",
                Relation.RELATED_TYPE to Relation.RELTYPE_PARENT
            ))
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Relation.MIMETYPE to Relation.CONTENT_ITEM_TYPE,
                Relation.RELATED_UID to "child-uid",
                Relation.RELATED_TYPE to Relation.RELTYPE_CHILD
            ))
        }
        val task = VToDo()

        handler.process(from = input, main = input, to = task)

        val relatedToList = task.getProperties<RelatedTo>(Property.RELATED_TO).sortedBy { it.value }
        relatedToList shouldHaveSize 2
        relatedToList[0] shouldBe RelatedTo(ParameterList(listOf(RelType.CHILD)), "child-uid")
        relatedToList[1] shouldBe RelatedTo(ParameterList(listOf(RelType.PARENT)), "parent-uid")
    }
}
