/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.builder

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.mapping.tasks.VToDoUtil
import at.bitfire.synctools.test.shouldMatch
import net.fortuna.ical4j.model.property.Clazz
import net.fortuna.ical4j.model.property.immutable.ImmutableClazz
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClassificationBuilderTest {

    private val builder = ClassificationBuilder()


    @Test
    fun `No CLASS defaults to DEFAULT`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.CLASSIFICATION to Tasks.CLASSIFICATION_DEFAULT
        )
    }

    @Test
    fun `CLASS is PUBLIC`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Clazz(ImmutableClazz.VALUE_PUBLIC)),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.CLASSIFICATION to Tasks.CLASSIFICATION_PUBLIC
        )
    }

    @Test
    fun `CLASS is PRIVATE`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Clazz(ImmutableClazz.VALUE_PRIVATE)),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.CLASSIFICATION to Tasks.CLASSIFICATION_PRIVATE
        )
    }

    @Test
    fun `CLASS is CONFIDENTIAL`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Clazz(ImmutableClazz.VALUE_CONFIDENTIAL)),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.CLASSIFICATION to Tasks.CLASSIFICATION_CONFIDENTIAL
        )
    }

    @Test
    fun `Unknown CLASS maps to PRIVATE`() {
        val result = Entity(ContentValues())
        builder.build(
            from = VToDoUtil.build(Clazz("X-CUSTOM")),
            to = result
        )
        result.entityValues shouldMatch contentValuesOf(
            Tasks.CLASSIFICATION to Tasks.CLASSIFICATION_PRIVATE
        )
    }

}
