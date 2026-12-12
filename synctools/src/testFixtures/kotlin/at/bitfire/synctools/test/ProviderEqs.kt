/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.content.ContentValues
import android.content.Entity
import android.provider.CalendarContract.Events
import at.bitfire.synctools.storage.MainItemAndExceptions
import at.techbee.jtx.JtxContract.JtxICalObject
import io.kotest.assertions.eq.DefaultEqResolver
import io.kotest.assertions.eq.Eq
import io.kotest.assertions.eq.EqContext
import io.kotest.assertions.eq.EqResult
import org.dmfs.tasks.contract.TaskContract.Tasks

/**
 * Registers the provider row [Eq]s globally, so that plain `shouldBe` uses them.
 */
fun registerProviderEqs() {
    DefaultEqResolver.register(ContentValues::class, ContentValuesEq(partial = false))
    DefaultEqResolver.register(Entity::class, EntityEq)
    DefaultEqResolver.register(MainItemAndExceptions::class, MainItemAndExceptionsEq)
}

/**
 * Compares [ContentValues] by their values as strings, so that `1` (Int) equals `1L` (Long).
 *
 * @param partial whether to ignore columns of `actual` that are not in `expected`
 */
class ContentValuesEq(private val partial: Boolean) : Eq<ContentValues> {

    override fun equals(actual: ContentValues, expected: ContentValues, context: EqContext): EqResult {
        // keys with null values stay in the map, so null ≠ missing key
        val actualMap = actual.keySet()
            .filter { !partial || expected.containsKey(it) }
            .associateWith { actual.getAsString(it) }
            .toSortedMap()
        val expectedMap = expected.keySet()
            .associateWith { expected.getAsString(it) }
            .toSortedMap()
        return context.compareValues(actualMap, expectedMap)
    }

}

/**
 * Compares [Entity]s by their values and sub-values.
 *
 * Sub-values are grouped by URI; the order within one URI is significant.
 */
object EntityEq : Eq<Entity> {

    override fun equals(actual: Entity, expected: Entity, context: EqContext): EqResult {
        context.compareValues(actual.entityValues, expected.entityValues).let { result ->
            if (result is EqResult.Failure)
                return result.withPrefix("entityValues")
        }

        if (actual.subValues.size != expected.subValues.size)
            return countFailure("subValues", actual.subValues.size, expected.subValues.size)

        // stable sort: keeps order within one URI
        val actualSubValues = actual.subValues.sortedBy { it.uri.toString() }
        val expectedSubValues = expected.subValues.sortedBy { it.uri.toString() }
        for ((idx, pair) in actualSubValues.zip(expectedSubValues).withIndex()) {
            val (actualSubValue, expectedSubValue) = pair
            if (actualSubValue.uri != expectedSubValue.uri)
                return EqResult.Failure {
                    AssertionError("subValues[$idx]: expected URI ${expectedSubValue.uri} but was ${actualSubValue.uri}")
                }

            // compares every row (not only the first one of a URI)
            val result = context.compareValues(actualSubValue.values, expectedSubValue.values)
            if (result is EqResult.Failure)
                return result.withPrefix("subValues[$idx] (${expectedSubValue.uri})")
        }

        return EqResult.Success
    }

}

/**
 * Compares [MainItemAndExceptions] by their main item and exceptions.
 *
 * Exceptions are paired by their original instance time / RECURRENCE-ID.
 */
object MainItemAndExceptionsEq : Eq<MainItemAndExceptions> {

    private val exceptionKeys = listOf(
        Events.ORIGINAL_INSTANCE_TIME,
        Tasks.ORIGINAL_INSTANCE_TIME,
        JtxICalObject.RECURID
    )

    override fun equals(actual: MainItemAndExceptions, expected: MainItemAndExceptions, context: EqContext): EqResult {
        context.compareValues(actual.main, expected.main).let { result ->
            if (result is EqResult.Failure)
                return result.withPrefix("main")
        }

        if (actual.exceptions.size != expected.exceptions.size)
            return countFailure("exceptions", actual.exceptions.size, expected.exceptions.size)

        // exceptions without key sort first, in their original order
        val comparator = compareBy<Entity, String?>(nullsFirst()) { exceptionKey(it) }
        val actualExceptions = actual.exceptions.sortedWith(comparator)
        val expectedExceptions = expected.exceptions.sortedWith(comparator)
        for ((idx, pair) in actualExceptions.zip(expectedExceptions).withIndex()) {
            val result = context.compareValues(pair.first, pair.second)
            if (result is EqResult.Failure)
                return result.withPrefix("exceptions[$idx]")
        }

        return EqResult.Success
    }

    private fun exceptionKey(exception: Entity): String? =
        exceptionKeys.firstNotNullOfOrNull { exception.entityValues.getAsString(it) }

}


private fun countFailure(name: String, actualCount: Int, expectedCount: Int) =
    EqResult.Failure {
        AssertionError("$name: expected $expectedCount rows but was $actualCount")
    }

private fun EqResult.Failure.withPrefix(prefix: String) =
    EqResult.Failure {
        val cause = error()
        AssertionError("$prefix: ${cause.message}", cause)
    }

/**
 * Compares two values with the [Eq] that the context's resolver chooses.
 *
 * @param actual actual value
 * @param expected expected value
 * @return comparison result
 */
@Suppress("UNCHECKED_CAST")
internal fun EqContext.compareValues(actual: Any?, expected: Any?): EqResult =
    (resolver.resolve(actual, expected) as Eq<Any?>).equals(actual, expected, this)
