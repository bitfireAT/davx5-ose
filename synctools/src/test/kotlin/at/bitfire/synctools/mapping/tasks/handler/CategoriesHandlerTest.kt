/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.mapping.tasks.handler

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import androidx.core.content.contentValuesOf
import io.kotest.matchers.collections.shouldBeSingle
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import net.fortuna.ical4j.model.Property
import net.fortuna.ical4j.model.component.VToDo
import net.fortuna.ical4j.model.property.Categories
import org.dmfs.tasks.contract.TaskContract.Property.Category
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.jvm.optionals.getOrNull

@RunWith(RobolectricTestRunner::class)
class CategoriesHandlerTest {

    private val handler = CategoriesHandler()


    @Test
    fun `No category`() {
        val vToDo = VToDo()
        val input = Entity(ContentValues())
        handler.process(from = input, main = input, to = vToDo)

        val categories = vToDo.getProperty<Categories>(Property.CATEGORIES).getOrNull()
        categories.shouldBeNull()
    }

    @Test
    fun `Single category`() {
        val vToDo = VToDo()
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Category.MIMETYPE to Category.CONTENT_ITEM_TYPE,
                Category.CATEGORY_NAME to "Work"
            ))
        }
        handler.process(from = input, main = input, to = vToDo)

        // Collect all category texts from all Categories properties
        val allCategories = mutableListOf<String>()
        val catProps = vToDo.getProperties<Categories>(Property.CATEGORIES)
        for (catProp in catProps) {
            allCategories.addAll(catProp.categories.texts)
        }
        catProps shouldHaveSize 1
        allCategories.shouldBeSingle() shouldBe "Work"
    }

    @Test
    fun `Multiple categories accumulate`() {
        val vToDo = VToDo()
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Category.MIMETYPE to Category.CONTENT_ITEM_TYPE,
                Category.CATEGORY_NAME to "Work"
            ))
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Category.MIMETYPE to Category.CONTENT_ITEM_TYPE,
                Category.CATEGORY_NAME to "Personal"
            ))
        }
        handler.process(from = input, main = input, to = vToDo)

        // Collect all category texts from all Categories properties
        val allCategories = mutableListOf<String>()
        val catProps = vToDo.getProperties<Categories>(Property.CATEGORIES)
        for (catProp in catProps) {
            allCategories.addAll(catProp.categories.texts)
        }
        // With current implementation, each category is added as a separate Categories property
        // So we should have 2 properties, each with 1 category
        catProps shouldHaveSize 2
        allCategories shouldHaveSize 2
        allCategories.shouldContainAll("Work", "Personal")
    }

    @Test
    fun `Null category is skipped`() {
        val vToDo = VToDo()
        val input = Entity(ContentValues()).apply {
            addSubValue(Uri.parse("irrelevant:"), contentValuesOf(
                Category.MIMETYPE to Category.CONTENT_ITEM_TYPE,
                Category.CATEGORY_NAME to null
            ))
        }
        handler.process(from = input, main = input, to = vToDo)

        val categories = vToDo.getProperty<Categories>(Property.CATEGORIES).getOrNull()
        categories.shouldBeNull()
    }

}
