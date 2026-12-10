/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.tasks

import android.accounts.Account
import android.content.ContentValues
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.storage.plusAssign
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.dmfs.tasks.contract.TaskContract
import org.dmfs.tasks.contract.TaskContract.TaskLists
import org.junit.Test
import java.util.UUID

class DmfsTaskListProviderTest(providerName: TaskProvider.ProviderName) :
    DmfsStyleProvidersTaskTest(providerName) {

    private val testAccount = Account(javaClass.name, TaskContract.LOCAL_ACCOUNT_TYPE)
    private val dmfsTaskListProvider by lazy {
        DmfsTaskListProvider(testAccount, client, providerName)
    }

    @Test
    fun testCreateTaskList() {
        val info = ContentValues()
        info.put(TaskLists.LIST_NAME, "Test Create Task List")
        info.put(TaskLists.LIST_COLOR, 0xff00ff00L)
        info.put(TaskLists.OWNER, "test@example.com")
        info.put(TaskLists.SYNC_ENABLED, 1)
        info.put(TaskLists.VISIBLE, 1)

        val id = dmfsTaskListProvider.createTaskList(info)
        try {
            withClue("Created task list ID should be positive") { id shouldBeGreaterThan 0 }
        } finally {
            dmfsTaskListProvider.deleteTaskList(id)
        }
    }

    @Test
    fun testCreateAndGetTaskList() {
        val taskList = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Test Create And Get",
                TaskLists.LIST_COLOR to 0xff0000ffL
            )
        )
        try {
            withClue("Created task list should not be null") { taskList.shouldNotBeNull() }
            taskList.name shouldBe "Test Create And Get"
            taskList.values.getAsLong(TaskLists.LIST_COLOR) shouldBe 0xff0000ffL
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testFindTaskLists() {
        val taskList1 = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Find Test List 1",
                TaskLists.OWNER to "findtasklists@example.com"
            )
        )
        val taskList2 = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Find Test List 2",
                TaskLists.OWNER to "findtasklists@example.com"
            )
        )

        try {
            val taskLists = dmfsTaskListProvider.findTaskLists(
                "${TaskLists.OWNER}=?",
                arrayOf("findtasklists@example.com"),
                "${TaskLists.LIST_NAME} ASC"
            )
            withClue("Should find at least 2 task lists") { taskLists.size shouldBeGreaterThanOrEqualTo 2 }
            taskLists[0].name shouldBe "Find Test List 1"
            taskLists[1].name shouldBe "Find Test List 2"
        } finally {
            taskList1.delete()
            taskList2.delete()
        }
    }

    @Test
    fun testFindFirstTaskList() {
        val taskList = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "First Test List",
                TaskLists.OWNER to "first-test@example.com"
            )
        )

        try {
            // Test finding existing task list
            val found = dmfsTaskListProvider.findFirstTaskList(
                "${TaskLists.OWNER}=?",
                arrayOf("first-test@example.com")
            )
            withClue("Should find task list") { found.shouldNotBeNull() }
            found?.name shouldBe "First Test List"

            // Test not finding anything
            val notFound = dmfsTaskListProvider.findFirstTaskList(
                "${TaskLists.OWNER}=?",
                arrayOf("nonexistent@example.com")
            )
            withClue("Should not find task list") { notFound.shouldBeNull() }
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testGetTaskListRow_withProjection() {
        val taskList = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Test Task List"
            )
        )
        try {
            val result = taskList.provider.getTaskListRow(taskList.id, arrayOf(TaskLists.LIST_NAME))
            assertSoftly(result.shouldNotBeNull()) {
                // Verify that only the requested field is present
                getAsString(TaskLists.LIST_NAME) shouldBe "Test Task List"
                getAsString(TaskLists.OWNER).shouldBeNull()
            }
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testGetTaskListRow_notFound() {
        // must not be present because we always clean up after tests
        val result = dmfsTaskListProvider.getTaskListRow(999)
        result.shouldBeNull()
    }

    @Test
    fun testGetTaskList() {
        val taskList = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Get Test List",
                TaskLists.LIST_COLOR to 0xffff00ffL
            )
        )

        try {
            val result = dmfsTaskListProvider.getTaskList(taskList.id)
            withClue("Should find task list by ID") { result.shouldNotBeNull() }
            result?.name shouldBe "Get Test List"
            result?.values?.getAsLong(TaskLists.LIST_COLOR) shouldBe 0xffff00ffL

            // Test with non-existent ID (doesn't need cleanup)
            val notFound = dmfsTaskListProvider.getTaskList(99999)
            withClue("Should not find non-existent task list") { notFound.shouldBeNull() }
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTaskList() {
        val info = contentValuesOf(
            TaskLists.LIST_NAME to "Update Test List",
            TaskLists.LIST_COLOR to 0xff00ffffL
        )
        val taskList = createTaskList(info)

        try {
            val updateValues = ContentValues()
            updateValues.put(TaskLists.LIST_NAME, "Updated List Name")
            updateValues.put(TaskLists.LIST_COLOR, 0xff000000L)

            val updatedCount = dmfsTaskListProvider.updateTaskList(taskList.id, updateValues)
            withClue("Should update exactly one row") { updatedCount shouldBe 1 }

            val result = dmfsTaskListProvider.getTaskList(taskList.id)
            withClue("Task list should still exist") { result.shouldNotBeNull() }
            result?.name shouldBe "Updated List Name"
            result?.values?.getAsLong(TaskLists.LIST_COLOR) shouldBe 0xff000000L
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testTaskListUrl() {
        // other apps can access the collection URL in the URL column
        val url = "https://example.com/caldav/tasks/"
        val taskList = createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "URL Test List",
                DmfsTaskListProvider.COLUMN_TASK_LIST_URL to url
            )
        )
        try {
            val row = dmfsTaskListProvider.getTaskListRow(taskList.id, arrayOf(DmfsTaskListProvider.COLUMN_TASK_LIST_URL))
            row?.getAsString(DmfsTaskListProvider.COLUMN_TASK_LIST_URL) shouldBe url
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testDeleteTaskList() {
        val id = dmfsTaskListProvider.createTaskList(
            contentValuesOf(
                TaskLists.LIST_NAME to "Delete Test List"
            )
        )

        try {
            // Verify task list exists
            val taskListBefore = dmfsTaskListProvider.getTaskList(id)
            withClue("Task list should exist before deletion") { taskListBefore.shouldNotBeNull() }

            // Delete it
            val deleted = dmfsTaskListProvider.deleteTaskList(id)
            withClue("Should successfully delete task list") { deleted shouldBe true }

            // Verify it's gone
            val taskListAfter = dmfsTaskListProvider.getTaskList(id)
            withClue("Task list should not exist after deletion") { taskListAfter.shouldBeNull() }

            // Test deleting non-existent ID (doesn't need cleanup)
            val notDeleted = dmfsTaskListProvider.deleteTaskList(99999)
            withClue("Should not delete non-existent task list") { notDeleted shouldBe false }
        } finally {
            dmfsTaskListProvider.deleteTaskList(id)
        }
    }

    private fun createTaskList(overwriteValues: ContentValues = ContentValues()): DmfsTaskList {
        val cv = contentValuesOf(
            TaskLists.ACCOUNT_NAME to testAccount.name,
            TaskLists.ACCOUNT_TYPE to testAccount.type,
            TaskLists.LIST_NAME to UUID.randomUUID().toString(),
            TaskLists.LIST_COLOR to 0xffff0000L,
            TaskLists.OWNER to "test@example.com",
            TaskLists.SYNC_ENABLED to 1,
            TaskLists.VISIBLE to 1
        )
        cv += overwriteValues

        val id = dmfsTaskListProvider.createTaskList(cv)
        return dmfsTaskListProvider.getTaskList(id)!!
    }

}