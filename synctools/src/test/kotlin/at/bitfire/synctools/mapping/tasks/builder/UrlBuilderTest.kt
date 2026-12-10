/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import at.bitfire.synctools.test.shouldMatch
import net.fortuna.ical4j.model.ParameterList
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Url
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UrlBuilderTest {

    private val builder = UrlBuilder()

    @Test
    fun `No URL`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDo(),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.URL to null
        )
    }

    @Test
    fun `URL is set`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Url(ParameterList(), "https://example.com")),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.URL to "https://example.com"
        )
    }

}
