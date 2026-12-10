/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks

import android.content.ContentValues
import android.content.Entity
import androidx.core.content.contentValuesOf
import io.kotest.matchers.shouldBe
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SequenceUpdaterTest {

    private val updater = SequenceUpdater()

    @Test
    fun `Current SEQUENCE is null`() {
        val task = Entity(ContentValues())
        val newSeq = updater.increaseSequence(task)
        newSeq shouldBe 0
        task.entityValues.getAsInteger(Tasks.SYNC_VERSION) shouldBe 0
    }

    @Test
    fun `Current SEQUENCE is 0`() {
        val task = Entity(contentValuesOf(Tasks.SYNC_VERSION to 0))
        val newSeq = updater.increaseSequence(task)
        newSeq shouldBe 1
        task.entityValues.getAsInteger(Tasks.SYNC_VERSION) shouldBe 1
    }

    @Test
    fun `Current SEQUENCE is 1`() {
        val task = Entity(contentValuesOf(Tasks.SYNC_VERSION to 1))
        val newSeq = updater.increaseSequence(task)
        newSeq shouldBe 2
        task.entityValues.getAsInteger(Tasks.SYNC_VERSION) shouldBe 2
    }

}
