/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.handler

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.UnknownProperty
import at.bitfire.synctools.storage.tasks.DmfsTasksContract.UNKNOWN_PROPERTY_DATA
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Parameter
import net.fortuna.ical4j.model.component.VToDo
import org.dmfs.tasks.contract.TaskContract.Properties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UnknownPropertiesHandlerTest {

    private val handler = UnknownPropertiesHandler()


    @Test
    fun `No unknown properties`() {
        val input = Entity(ContentValues())
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount
    }

    @Test
    fun `Single unknown property`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE,
                UNKNOWN_PROPERTY_DATA to "[\"X-CUSTOM-PROP\", \"test-property\", {}]"
            ))
        }
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount + 1
        val prop = task.propertyList.all.find { it.name == "X-CUSTOM-PROP" }.shouldNotBeNull()
        prop.value shouldBe "test-property"
    }

    @Test
    fun `Unknown property with parameters`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE,
                UNKNOWN_PROPERTY_DATA to "[\"X-CUSTOM-PROP\", \"prop-value\", {\"X-CUSTOM\": \"custom-value\"}]"
            ))
        }
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount + 1
        assertSoftly(task.propertyList.all.find { it.name == "X-CUSTOM-PROP" }.shouldNotBeNull()) {
            value shouldBe "prop-value"
            getRequiredParameter<Parameter>("X-CUSTOM").value shouldBe "custom-value"
        }
    }

    @Test
    fun `Multiple unknown properties accumulate`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE,
                UNKNOWN_PROPERTY_DATA to "[\"X-PROP1\", \"value1\", {}]"
            ))
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE,
                UNKNOWN_PROPERTY_DATA to "[\"X-PROP2\", \"value2\", {}]"
            ))
        }
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount + 2
    }

    @Test
    fun `Null unknown property data is skipped`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE
            ).apply {
                putNull(UNKNOWN_PROPERTY_DATA)
            })
        }
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount
    }

    @Test
    fun `Unknown property with invalid JSON`() {
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Properties.MIMETYPE to UnknownProperty.CONTENT_ITEM_TYPE,
                UNKNOWN_PROPERTY_DATA to "not json"
            ))
        }
        val task = VToDo()
        val initialPropertyCount = task.propertyList.all.size

        handler.process(from = input, main = input, to = task)

        task.propertyList.all shouldHaveSize initialPropertyCount
    }

}
