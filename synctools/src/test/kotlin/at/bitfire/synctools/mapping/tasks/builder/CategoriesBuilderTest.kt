/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import at.bitfire.synctools.storage.tasks.DmfsTaskList
import at.bitfire.synctools.test.shouldMatch
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import net.fortuna.ical4j.model.TextList
import net.fortuna.ical4j.model.property.Categories
import org.dmfs.tasks.contract.TaskContract.Property.Category
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoriesBuilderTest {

    private val propertiesUri = Uri.parse("content://org.dmfs.tasks/properties")
    private val taskList = mockk<DmfsTaskList> {
        every { tasksPropertiesUri() } returns propertiesUri
    }
    private val builder = CategoriesBuilder(taskList)


    @Test
    fun `No categories`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(),
            to = result
        )
        result.subValues.shouldBeEmpty()
    }

    @Test
    fun `One category`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Categories(TextList("Work"))),
            to = result
        )
        assertSoftly(result.subValues.shouldBeSingle()) {
            values shouldMatch contentValuesOf(
                Category.MIMETYPE to Category.CONTENT_ITEM_TYPE,
                Category.CATEGORY_NAME to "Work"
            )
            uri shouldBe propertiesUri
        }
    }

    @Test
    fun `Multiple categories in one property`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Categories(TextList("Work", "Personal"))),
            to = result
        )
        result.subValues shouldHaveSize 2
    }

    @Test
    fun `Multiple categories in separate properties`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Categories(TextList("Work")), Categories(TextList("Personal"))),
            to = result
        )
        result.subValues shouldHaveSize 2
    }

}
