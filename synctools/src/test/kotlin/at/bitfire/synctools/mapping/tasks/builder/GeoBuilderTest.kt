/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Geo
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GeoBuilderTest {

    private val builder = GeoBuilder()



    @Test
    fun `No GEO`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDo(),
            to = result
        )
        assertSoftly(result.entityValues) {
            containsKey(Tasks.GEO) shouldBe true
            get(Tasks.GEO).shouldBeNull()
        }
    }

    @Test
    fun `GEO is set`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Geo(48.2.toBigDecimal(), 16.3.toBigDecimal())),
            to = result
        )
        result.entityValues.getAsString(Tasks.GEO) shouldBe "16.3,48.2"
    }

}
