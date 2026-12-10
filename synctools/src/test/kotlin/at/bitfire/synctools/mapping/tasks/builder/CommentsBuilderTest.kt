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
import net.fortuna.ical4j.model.property.Comment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.dmfs.tasks.contract.TaskContract.Property.Comment as DmfsComment

@RunWith(RobolectricTestRunner::class)
class CommentsBuilderTest {

    private val propertiesUri = Uri.parse("content://org.dmfs.tasks/properties")
    private val taskList = mockk<DmfsTaskList> {
        every { tasksPropertiesUri() } returns propertiesUri
    }
    private val builder = CommentsBuilder(taskList)


    @Test
    fun `No comment`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(),
            to = result
        )
        result.subValues.shouldBeEmpty()
    }

    @Test
    fun `Comment is set`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Comment("This is a comment")),
            to = result
        )
        assertSoftly(result.subValues.shouldBeSingle()) {
            values shouldMatch contentValuesOf(
                DmfsComment.MIMETYPE to DmfsComment.CONTENT_ITEM_TYPE,
                DmfsComment.COMMENT to "This is a comment"
            )
            uri shouldBe propertiesUri
        }
    }

    @Test
    fun `Multiple comments`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Comment("First comment"), Comment("Second comment")),
            to = result
        )
        result.subValues shouldHaveSize 2
        result.subValues[0].values shouldMatch contentValuesOf(
            DmfsComment.MIMETYPE to DmfsComment.CONTENT_ITEM_TYPE,
            DmfsComment.COMMENT to "First comment"
        )
        result.subValues[1].values shouldMatch contentValuesOf(
            DmfsComment.MIMETYPE to DmfsComment.CONTENT_ITEM_TYPE,
            DmfsComment.COMMENT to "Second comment"
        )
    }

}
