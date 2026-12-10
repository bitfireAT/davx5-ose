/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.content.ContentValues
import android.content.Entity
import android.net.Uri
import android.provider.CalendarContract.Events
import at.bitfire.synctools.storage.MainItemAndExceptions
import at.bitfire.synctools.storage.calendar.EventAndExceptions
import at.bitfire.synctools.storage.jtx.JtxObjectAndExceptions
import at.techbee.jtx.JtxContract
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.Assert.assertEquals


// common assert helpers

fun Entity.withIntField(name: String, value: Long?) =
    Entity(ContentValues(this.entityValues)).also { newEntity ->
        newEntity.entityValues.put(name, value)
        newEntity.subValues.addAll(subValues)
    }

/** Compares values by their string representation, like content providers store them. */
infix fun ContentValues.shouldMatch(expected: ContentValues) = shouldMatch(expected, onlyFieldsInExpected = false)

fun ContentValues.shouldMatch(expected: ContentValues, onlyFieldsInExpected: Boolean) {
    toStringMap(if (onlyFieldsInExpected) expected.keySet() else null) shouldBe expected.toStringMap()
}

infix fun Entity.shouldMatch(expected: Entity) = shouldMatch(expected, onlyFieldsInExpected = false)

/** Sub-values are compared independent of their order. */
fun Entity.shouldMatch(expected: Entity, onlyFieldsInExpected: Boolean) {
    toComparable(if (onlyFieldsInExpected) FieldFilter(listOf(expected)) else null) shouldBe expected.toComparable()
}

infix fun MainItemAndExceptions.shouldMatch(expected: MainItemAndExceptions) = shouldMatch(expected, onlyFieldsInExpected = false)

/** Exceptions are compared independent of their order. */
fun MainItemAndExceptions.shouldMatch(expected: MainItemAndExceptions, onlyFieldsInExpected: Boolean) {
    val exceptionsFilter = if (onlyFieldsInExpected) FieldFilter(expected.exceptions) else null
    assertSoftly(this) {
        withClue("main") {
            main.shouldMatch(expected.main, onlyFieldsInExpected)
        }
        withClue("exceptions") {
            exceptions.map { it.toComparable(exceptionsFilter) } shouldContainExactlyInAnyOrder
                    expected.exceptions.map { it.toComparable() }
        }
    }
}

private fun ContentValues.toStringMap(onlyKeys: Set<String>? = null): Map<String, String?> =
    keySet().filter { onlyKeys == null || it in onlyKeys }.associateWith { getAsString(it) }

/** Fields that occur in the given (expected) entities. */
private class FieldFilter(entities: List<Entity>) {
    val entityKeys = entities.flatMap { it.entityValues.keySet() }.toSet()
    val subValueKeys = entities.flatMap { it.subValues }
        .groupBy({ it.uri }, { it.values.keySet() })
        .mapValues { it.value.flatten().toSet() }
}

/** [Entity] doesn't implement equals(), so compare this representation instead. */
private data class ComparableEntity(
    val values: Map<String, String?>,
    val subValues: List<Pair<Uri, Map<String, String?>>>
)

private fun Entity.toComparable(filter: FieldFilter? = null) = ComparableEntity(
    values = entityValues.toStringMap(filter?.entityKeys),
    subValues = subValues
        .map { it.uri to it.values.toStringMap(filter?.let { f -> f.subValueKeys[it.uri].orEmpty() }) }
        .sortedBy { it.toString() }
)

/**
 * Runs [block] and asserts it throws a [T], returning it. Unlike [org.junit.Assert.assertThrows],
 * accepts a suspending block.
 *
 * @throws AssertionError if [block] doesn't throw anything
 * @throws Throwable whatever [block] throws, if it isn't a [T]
 */
inline fun <reified T : Throwable> assertThrows(block: () -> Unit): T {
    try {
        block()
    } catch (e: Throwable) {
        if (e is T)
            return e
        throw e
    }
    throw AssertionError("Expected ${T::class.simpleName} to be thrown, but nothing was thrown")
}

/**
 * Like [assertThrows], but also asserts that the thrown exception's message matches [expected]'s message.
 */
inline fun <reified T : Throwable> assertThrows(expected: T, block: () -> Unit): T {
    val actual = assertThrows<T>(block)
    assertEquals(expected.message, actual.message)
    return actual
}


// provider-specific assert helpers

fun Entity.withEventId(eventId: Long) =
    this.withIntField(Events._ID, eventId)

fun EventAndExceptions.withEventId(mainEventId: Long) =
    EventAndExceptions(
        main = main.withEventId(mainEventId),
        exceptions = exceptions.map { exception ->
            exception.withIntField(Events.ORIGINAL_ID, mainEventId)
        }
    )


fun JtxObjectAndExceptions.withJtxId(mainId: Long) =
    JtxObjectAndExceptions(
        main = main.withIntField(JtxContract.JtxICalObject.ID, mainId),
        exceptions = exceptions
    )
