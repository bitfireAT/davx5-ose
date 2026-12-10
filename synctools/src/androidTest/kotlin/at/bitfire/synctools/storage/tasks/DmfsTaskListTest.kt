/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.tasks

import android.accounts.Account
import android.content.ContentUris
import android.content.ContentValues
import android.content.Entity
import android.database.DatabaseUtils
import androidx.core.content.contentValuesOf
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.test.shouldMatchIgnoringExtraFields
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.dmfs.tasks.contract.TaskContract
import org.dmfs.tasks.contract.TaskContract.Property
import org.dmfs.tasks.contract.TaskContract.TaskLists
import org.dmfs.tasks.contract.TaskContract.Tasks
import org.junit.Test

class DmfsTaskListTest(providerName: TaskProvider.ProviderName) :
    DmfsStyleProvidersTaskTest(providerName) {

    private val testAccount = Account(javaClass.name, TaskContract.LOCAL_ACCOUNT_TYPE)

    @Test
    fun testTouchRelations() {
        val taskList = createTaskList()
        try {
            // insert child before parent
            val (childId, parentId) = addChildAndParentWithRelation(taskList, "child", "parent")
            // OpenTasks should provide the correct relation
            taskList.provider.client.query(
                taskList.tasksPropertiesUri(), null,
                "${TaskContract.Properties.TASK_ID}=?", arrayOf(childId.toString()),
                null
            )!!.use { cursor ->
                cursor.count shouldBe 1
                cursor.moveToNext()
                val row = ContentValues()
                DatabaseUtils.cursorRowToContentValues(cursor, row)
                row shouldMatchIgnoringExtraFields contentValuesOf(
                    TaskContract.Properties.MIMETYPE to Property.Relation.CONTENT_ITEM_TYPE,
                    Property.Relation.RELATED_ID to parentId,
                    Property.Relation.RELATED_UID to "parent",
                    Property.Relation.RELATED_TYPE to Property.Relation.RELTYPE_PARENT
                )
            }

            // touch the relations to update parent_id values
            taskList.touchRelations()

            // now parent_id should bet set
            val child = taskList.getTaskRow(childId, arrayOf(Tasks.PARENT_ID))
            child.shouldNotBeNull()
            child.getAsLong(Tasks.PARENT_ID) shouldBe parentId
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testTouchRelations_DoesNotReDirtyTask() {
        // Reproduces https://github.com/bitfireAT/davx5-ose/issues/2668:
        // touching relations must not re-dirty a task that was just synced (clean).
        val taskList = createTaskList()
        try {
            // insert child before parent, so RELATED_ID gets backfilled by the provider
            // but PARENT_ID is not yet (see touchRelations()'s doc comment)
            val (childId, _) = addChildAndParentWithRelation(taskList, "dirty-test-child", "dirty-test-parent")
            // simulate the state right after a sync applied this task: not dirty
            taskList.updateTaskRow(childId, contentValuesOf(Tasks._DIRTY to 0))

            // touching relations updates the child's relation property row to set PARENT_ID
            taskList.touchRelations()

            val dirty = taskList.getTaskRow(childId, arrayOf(Tasks._DIRTY))?.getAsInteger(Tasks._DIRTY)
            dirty shouldBe 0
        } finally {
            taskList.delete()
        }
    }


    // test tasks CRUD

    @Test
    fun testAddTask() {
        val taskList = createTaskList()
        try {
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Test Task",
                    Tasks.DESCRIPTION to "Test Description"
                )
            )

            val id = taskList.addTask(entity)

            // verify that task has been inserted
            val result = taskList.getTask(id)!!
            result.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
                Tasks.TITLE to "Test Task",
                Tasks.DESCRIPTION to "Test Description"
            )
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testAddTask_toBatch() {
        val taskList = createTaskList()
        try {
            val batch = TasksBatchOperation(taskList.client)
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Batch Task"
                )
            )

            val backRefIdx = taskList.addTask(entity, batch)
            batch.commit()

            // Get the result URI and parse the ID
            val resultUri = batch.getResult(backRefIdx)?.uri
            val id = ContentUris.parseId(resultUri!!)
            // Verify task was inserted
            val result = taskList.getTask(id)
            result?.entityValues?.getAsString(Tasks.TITLE) shouldBe "Batch Task"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testCountTasks_empty() {
        val taskList = createTaskList()
        try {
            val count = taskList.countTasks(null, null)

            count shouldBe 0
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testCountTasks_withFilter() {
        val taskList = createTaskList()
        try {
            taskList.addTask(Entity(contentValuesOf(
                Tasks.LIST_ID to taskList.id,
                Tasks._SYNC_ID to "sync-id-1",
                Tasks._UID to "filter-uid-1",
                Tasks.TITLE to "Filter Test 1"
            )))
            taskList.addTask(Entity(contentValuesOf(
                Tasks.LIST_ID to taskList.id,
                Tasks._SYNC_ID to "sync-id-2",
                Tasks._UID to "filter-uid-2",
                Tasks.TITLE to "Filter Test 2"
            )))

            // Test counting with UID filter
            val filteredCount = taskList.countTasks("${Tasks._UID}=?", arrayOf("filter-uid-1"))

            filteredCount shouldBe 1
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testCountTasks_withoutFilter() {
        val taskList = createTaskList()
        try {
            taskList.addTask(Entity(contentValuesOf(
                Tasks.LIST_ID to taskList.id,
                Tasks._SYNC_ID to "sync-id-1",
                Tasks._UID to "task-1",
                Tasks.TITLE to "Test Task 1"
            )))
            taskList.addTask(Entity(contentValuesOf(
                Tasks.LIST_ID to taskList.id,
                Tasks._SYNC_ID to "sync-id-2",
                Tasks._UID to "task-2",
                Tasks.TITLE to "Test Task 2"
            )))

            val count = taskList.countTasks(null, null)

            count shouldBe 2
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testFindTaskRow() {
        val taskList = createTaskList()
        try {
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Find Test Task"
                )
            )
            taskList.addTask(entity)

            val result = taskList.findTaskRow(
                arrayOf(Tasks.TITLE),
                "${Tasks.TITLE}=?",
                arrayOf("Find Test Task")
            )

            result?.getAsString(Tasks.TITLE) shouldBe "Find Test Task"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testFindTask() {
        val taskList = createTaskList()
        try {
            // Add a task
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._SYNC_ID to "find-test-sync-id",
                        Tasks.TITLE to "Find Test Task"
                    )
                )
            )

            // Find by sync ID
            val result = taskList.findTask("${Tasks._SYNC_ID}=?", arrayOf("find-test-sync-id"))
            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Find Test Task"

            // Find non-existent
            val notFound = taskList.findTask("${Tasks._SYNC_ID}=?", arrayOf("non-existent"))
            notFound.shouldBeNull()
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testGetTask() {
        val taskList = createTaskList()
        try {
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Get Test Task"
                )
            ).apply {
                addSubValue(
                    taskList.tasksPropertiesUri(),
                    contentValuesOf(
                        TaskContract.Properties.MIMETYPE to Property.Comment.CONTENT_ITEM_TYPE,
                        Property.Comment.COMMENT to "Some Comment"
                    )
                )
            }

            val id = taskList.addTask(entity)

            val result = taskList.getTask(id)

            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Get Test Task"
            val subvalue = result.subValues.first()
            subvalue.uri shouldBe TaskContract.Properties.getContentUri(taskList.providerName.authority)
            subvalue.values?.getAsString(Property.Comment.COMMENT) shouldBe "Some Comment"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testGetTaskRow() {
        val taskList = createTaskList()
        try {
            val id = taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks.TITLE to "GetRow Test Task",
                        Tasks.DESCRIPTION to "Description"
                    )
                )
            )

            // Get specific row with projection
            val result = taskList.getTaskRow(id, arrayOf(Tasks.TITLE))
            result.shouldNotBeNull()
            result.getAsString(Tasks.TITLE) shouldBe "GetRow Test Task"

            // Get non-existent
            taskList.deleteTask(999)
            val notFound = taskList.getTaskRow(999)
            notFound.shouldBeNull()
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testIterateTaskRows() {
        val taskList = createTaskList()
        try {
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks.TITLE to "Iterate Task 1"
                    )
                )
            )
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks.TITLE to "Iterate Task 2"
                    )
                )
            )

            val result = mutableListOf<ContentValues>()
            taskList.iterateTaskRows(null, null, null) { row ->
                result += row
            }

            result shouldHaveSize 2
            val titles = result.map { it.getAsString(Tasks.TITLE) }.toSet()
            titles shouldBe setOf("Iterate Task 1", "Iterate Task 2")
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testIterateTasks() = runTest {
        val taskList = createTaskList()
        try {
            // Add tasks directly via Entity
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._UID to "iterate-task-1",
                        Tasks.TITLE to "Iterate Task 1",
                        Tasks.DESCRIPTION to "Description 1"
                    )
                ).apply {
                    addSubValue(
                        taskList.tasksPropertiesUri(),
                        contentValuesOf(
                            TaskContract.Properties.MIMETYPE to Property.Comment.CONTENT_ITEM_TYPE,
                            Property.Comment.COMMENT to "Task 1 Comment"
                        )
                    )
                }
            )
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._UID to "iterate-task-2",
                        Tasks.TITLE to "Iterate Task 2",
                        Tasks.DESCRIPTION to "Description 2"
                    )
                )
            )

            val result = taskList.queryTasks(null, null).toList()

            result shouldHaveSize 2
            val uids = result.mapNotNull { it.entityValues.getAsString(Tasks._UID) }.toSet()
            uids shouldBe setOf("iterate-task-1", "iterate-task-2")
            // Verify that entities contain properties (description)
            val task1Entity = result.find { it.entityValues.getAsString(Tasks._UID) == "iterate-task-1" }
            assertSoftly(task1Entity.shouldNotBeNull()) {
                entityValues?.getAsString(Tasks.DESCRIPTION) shouldBe "Description 1"
                subValues?.first()?.values?.getAsString(Property.Comment.COMMENT) shouldBe "Task 1 Comment"
            }
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTaskRow() {
        val taskList = createTaskList()
        try {
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Original Title"
                )
            )
            val id = taskList.addTask(entity)

            taskList.updateTaskRow(id, contentValuesOf(Tasks.TITLE to "Updated Title"))

            val result = taskList.getTask(id)
            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Updated Title"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTaskRow_WithBatch() {
        val taskList = createTaskList()
        try {
            val id = taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks.TITLE to "Batch Update Row Test"
                    )
                )
            )

            val batch = TasksBatchOperation(taskList.client)
            taskList.updateTaskRow(id, contentValuesOf(Tasks.TITLE to "Updated Via Batch"), batch)
            batch.commit()

            val result = taskList.getTask(id)
            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Updated Via Batch"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTask() {
        val taskList = createTaskList()
        try {
            val entity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Update Test Task"
                ),
                TaskContract.Properties.MIMETYPE to Property.Category.CONTENT_ITEM_TYPE,
                Property.Category.CATEGORY_NAME to "Work"
            )
            val id = taskList.addTask(entity)
            // Update with new entity
            val updatedEntity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.TITLE to "Updated Task Title"
                ),
                TaskContract.Properties.MIMETYPE to Property.Category.CONTENT_ITEM_TYPE,
                Property.Category.CATEGORY_NAME to "Work"
            )

            taskList.updateTask(id, updatedEntity)

            val result = taskList.getTask(id)
            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Updated Task Title"
            // Check property was updated
            val commentProperty = result.subValues.find {
                it.values.getAsString(TaskContract.Properties.MIMETYPE) == Property.Category.CONTENT_ITEM_TYPE
            }
            commentProperty.shouldNotBeNull()
            commentProperty.values?.getAsString(Property.Category.CATEGORY_NAME) shouldBe "Work"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTask_WithBatch() {
        val taskList = createTaskList()
        try {
            val entity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Batch Update Test"
                ),
                TaskContract.Properties.MIMETYPE to Property.Comment.CONTENT_ITEM_TYPE,
                Property.Comment.COMMENT to "Original Comment"
            )
            val id = taskList.addTask(entity)
            // Update via batch
            val updatedEntity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.TITLE to "Updated Title"
                ),
                TaskContract.Properties.MIMETYPE to Property.Comment.CONTENT_ITEM_TYPE,
                Property.Comment.COMMENT to "Updated Comment"
            )

            val batch = TasksBatchOperation(taskList.client)
            taskList.updateTask(id, updatedEntity, batch)
            batch.commit()

            val result = taskList.getTask(id)
            result.shouldNotBeNull()
            result.entityValues?.getAsString(Tasks.TITLE) shouldBe "Updated Title"
            val commentProperty = result.subValues.find {
                it.values.getAsString(TaskContract.Properties.MIMETYPE) == Property.Comment.CONTENT_ITEM_TYPE
            }
            commentProperty.shouldNotBeNull()
            commentProperty.values?.getAsString(Property.Comment.COMMENT) shouldBe "Updated Comment"
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTask_DoesNotReDirtyTaskWithProperties() {
        // Reproduces https://github.com/bitfireAT/davx5-ose/issues/2668:
        // a task with a property (e.g. a category) that is updated by the sync adapter
        // with _DIRTY=0 must not end up dirty again because of the property rows.
        val taskList = createTaskList()
        try {
            val entity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Dirty Regression Test"
                ),
                TaskContract.Properties.MIMETYPE to Property.Category.CONTENT_ITEM_TYPE,
                Property.Category.CATEGORY_NAME to "Work"
            )
            val id = taskList.addTask(entity)
            // simulate what the sync adapter does when applying a downloaded task:
            // update the main row (with _DIRTY=0) and its properties in one batch
            val updatedEntity = taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.TITLE to "Dirty Regression Test (updated)",
                    Tasks._DIRTY to 0
                ),
                TaskContract.Properties.MIMETYPE to Property.Category.CONTENT_ITEM_TYPE,
                Property.Category.CATEGORY_NAME to "Work"
            )

            taskList.updateTask(id, updatedEntity)

            val dirty = taskList.getTaskRow(id, arrayOf(Tasks._DIRTY))?.getAsInteger(Tasks._DIRTY)
            dirty shouldBe 0
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testUpdateTasks() = runTest {
        val taskList = createTaskList()
        try {
            // Add tasks
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._SYNC_ID to "update-test-1",
                        Tasks.TITLE to "Original Title 1",
                        Tasks.COMPLETED to 0
                    )
                )
            )
            taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._SYNC_ID to "update-test-2",
                        Tasks.TITLE to "Original Title 2",
                        Tasks.COMPLETED to 0
                    )
                )
            )

            // Bulk update to mark as completed
            val updatedCount = taskList.updateTasks(
                contentValuesOf(Tasks.COMPLETED to 1, Tasks.TITLE to "Updated Title"),
                "${Tasks._SYNC_ID} LIKE ?",
                arrayOf("update-test-%")
            )

            updatedCount shouldBe 2
            // Verify updates
            val tasks = taskList.queryTasks(null, null).toList()
            tasks shouldHaveSize 2
            for (task in tasks) {
                task.entityValues shouldMatchIgnoringExtraFields contentValuesOf(
                    Tasks.TITLE to "Updated Title",
                    Tasks.COMPLETED to 1L
                )
            }
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testDeleteTask() {
        val taskList = createTaskList()
        try {
            val entity = Entity(
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks.TITLE to "Delete Test Task"
                )
            )
            val id = taskList.addTask(entity)
            taskList.getTask(id).shouldNotBeNull()

            taskList.deleteTask(id)

            taskList.getTask(id).shouldBeNull()
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testDeleteTask_WithBatch() {
        val taskList = createTaskList()
        try {
            val id = taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks.TITLE to "Batch Delete Test"
                    )
                )
            )
            // Verify exists
            taskList.getTask(id).shouldNotBeNull()

            // Delete via batch
            val batch = TasksBatchOperation(taskList.client)
            taskList.deleteTask(id, batch)
            batch.commit()

            // Verify deleted
            taskList.getTask(id).shouldBeNull()
        } finally {
            taskList.delete()
        }
    }

    @Test
    fun testDeleteTasks() {
        val taskList = createTaskList()
        try {
            // Add multiple tasks
            val id1 = taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._SYNC_ID to "delete-test-1",
                        Tasks.TITLE to "Delete Test 1"
                    )
                )
            )
            val id2 = taskList.addTask(
                Entity(
                    contentValuesOf(
                        Tasks.LIST_ID to taskList.id,
                        Tasks._SYNC_ID to "delete-test-2",
                        Tasks.TITLE to "Delete Test 2"
                    )
                )
            )
            // Verify both exist
            taskList.getTask(id1).shouldNotBeNull()
            taskList.getTask(id2).shouldNotBeNull()

            // Delete all matching sync IDs
            val deletedCount = taskList.deleteTasks(
                "${Tasks._SYNC_ID} LIKE ?",
                arrayOf("delete-test-%")
            )

            deletedCount shouldBe 2
            // Verify both are gone
            taskList.getTask(id1).shouldBeNull()
            taskList.getTask(id2).shouldBeNull()
        } finally {
            taskList.delete()
        }
    }


    // helpers

    /** Inserts a child task with a Relation property pointing to [parentUid], then the parent task. */
    private fun addChildAndParentWithRelation(
        taskList: DmfsTaskList,
        childUid: String,
        parentUid: String
    ): Pair<Long, Long> {
        val childId = taskList.addTask(
            taskEntity(
                taskList,
                contentValuesOf(
                    Tasks.LIST_ID to taskList.id,
                    Tasks._UID to childUid,
                    Tasks.TITLE to "Child task",
                    Tasks.PARENT_ID to null
                ),
                TaskContract.Properties.MIMETYPE to Property.Relation.CONTENT_ITEM_TYPE,
                Property.Relation.RELATED_UID to parentUid,
                Property.Relation.RELATED_TYPE to Property.Relation.RELTYPE_PARENT
            )
        )
        val parentId = taskList.addTask(
            Entity(contentValuesOf(Tasks.LIST_ID to taskList.id, Tasks._UID to parentUid, Tasks.TITLE to "Parent task"))
        )
        return childId to parentId
    }

    private fun createTaskList(): DmfsTaskList {
        val info = ContentValues()
        info.put(TaskLists.LIST_NAME, "Test Task List")
        info.put(TaskLists.LIST_COLOR, 0xffff0000)
        info.put(TaskLists.OWNER, "test@example.com")
        info.put(TaskLists.SYNC_ENABLED, 1)
        info.put(TaskLists.VISIBLE, 1)

        val dmfsTaskListProvider = DmfsTaskListProvider(testAccount, client, providerName)
        return dmfsTaskListProvider.createAndGetTaskList(info)
    }

    /** Builds an [Entity] with [entityValues] as the main row and a single property sub-value. */
    private fun taskEntity(
        taskList: DmfsTaskList,
        entityValues: ContentValues,
        vararg propertyValues: Pair<String, Any?>
    ): Entity =
        Entity(entityValues).apply {
            addSubValue(taskList.tasksPropertiesUri(), contentValuesOf(*propertyValues))
        }

}
