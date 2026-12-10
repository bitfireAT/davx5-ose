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


// test data helpers

fun Entity.withIntField(name: String, value: Long?) =
    Entity(ContentValues(this.entityValues)).also { newEntity ->
        newEntity.entityValues.put(name, value)
        newEntity.subValues.addAll(subValues)
    }


// common assert helpers

/** Asserts equal values, compared as strings (like content providers store them). */
infix fun ContentValues.shouldMatch(expected: ContentValues) {
    toStringMap() shouldBe expected.toStringMap()
}

/** Like [shouldMatch], but ignores fields that aren't in [expected]. */
infix fun ContentValues.shouldMatchIgnoringExtraFields(expected: ContentValues) {
    toStringMap(onlyKeys = expected.keySet()) shouldBe expected.toStringMap()
}

/** Asserts equal values and sub-values (in any order). */
infix fun Entity.shouldMatch(expected: Entity) {
    toComparable() shouldBe expected.toComparable()
}

/** Like [shouldMatch], but ignores fields that aren't in [expected]. Extra sub-value rows still fail. */
infix fun Entity.shouldMatchIgnoringExtraFields(expected: Entity) {
    toComparable(keysFrom = listOf(expected)) shouldBe expected.toComparable()
}

/** Asserts equal main items and exceptions (in any order). */
infix fun MainItemAndExceptions.shouldMatch(expected: MainItemAndExceptions) =
    shouldMatch(expected, ignoreExtraFields = false)

/**
 * Like [shouldMatch], but ignores fields that aren't in [expected]. As exceptions are matched in any order,
 * an exception's fields are ignored only if they aren't in any expected exception.
 */
infix fun MainItemAndExceptions.shouldMatchIgnoringExtraFields(expected: MainItemAndExceptions) =
    shouldMatch(expected, ignoreExtraFields = true)

private fun MainItemAndExceptions.shouldMatch(expected: MainItemAndExceptions, ignoreExtraFields: Boolean) {
    val reference = if (ignoreExtraFields) expected else this
    assertSoftly(this) {
        withClue("main") {
            main.toComparable(keysFrom = listOf(reference.main)) shouldBe expected.main.toComparable()
        }
        withClue("exceptions") {
            exceptions.map { it.toComparable(keysFrom = reference.exceptions) } shouldContainExactlyInAnyOrder
                    expected.exceptions.map { it.toComparable() }
        }
    }
}

/** @param onlyKeys only these fields are kept (default: all) */
private fun ContentValues.toStringMap(onlyKeys: Set<String> = keySet()): Map<String, String?> =
    keySet().filter { it in onlyKeys }.associateWith { getAsString(it) }

/** [Entity] doesn't implement equals(), so compare this representation instead. */
private data class ComparableEntity(
    val values: Map<String, String?>,
    val subValues: List<Pair<Uri, Map<String, String?>>>
)

/** @param keysFrom only fields that occur in these entities are kept (default: all) */
private fun Entity.toComparable(keysFrom: List<Entity> = listOf(this)): ComparableEntity {
    val keys = keysFrom.flatMap { it.entityValues.keySet() }.toSet()
    val subValueKeys = keysFrom.flatMap { it.subValues }
        .groupBy({ it.uri }, { it.values.keySet() })
        .mapValues { (_, keySets) -> keySets.flatten().toSet() }
    return ComparableEntity(
        values = entityValues.toStringMap(keys),
        subValues = subValues
            .map { it.uri to it.values.toStringMap(subValueKeys[it.uri].orEmpty()) }
            .sortedBy { it.toString() }     // so that order doesn't matter
    )
}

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
    actual.message shouldBe expected.message
    return actual
}


// provider-specific test data helpers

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
