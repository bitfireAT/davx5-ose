/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.content.ContentValues
import android.content.Entity
import at.bitfire.synctools.storage.MainItemAndExceptions
import io.kotest.assertions.eq.EqContext
import io.kotest.assertions.eq.EqResult
import io.kotest.assertions.eq.LayeredEqResolver
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult

/**
 * Matches [ContentValues] that contain the columns of [expected] with equal values; other columns are ignored.
 *
 * @param expected expected columns
 * @return matcher for `should` / `shouldNot`
 */
fun containColumnsOf(expected: ContentValues): Matcher<ContentValues> = ContainColumnsOfMatcher(expected)

/**
 * Matches an [Entity] whose values and sub-values contain the columns of [expected]; other columns are ignored.
 * The number of sub-values must still be equal.
 *
 * @param expected expected entity
 * @return matcher for `should` / `shouldNot`
 */
fun containColumnsOf(expected: Entity): Matcher<Entity> = ContainColumnsOfMatcher(expected)

/**
 * Matches [MainItemAndExceptions] whose rows contain the columns of [expected]; other columns are ignored.
 * The number of exceptions and sub-values must still be equal.
 *
 * @param expected expected main item and exceptions
 * @return matcher for `should` / `shouldNot`
 */
fun containColumnsOf(expected: MainItemAndExceptions): Matcher<MainItemAndExceptions> = ContainColumnsOfMatcher(expected)


/**
 * Compares with a resolver that overrides only the [ContentValues] [io.kotest.assertions.eq.Eq] with a partial one.
 *
 * [Entity] and [MainItemAndExceptions] are still compared by the globally registered [EntityEq] and
 * [MainItemAndExceptionsEq]. Because these resolve their rows via the given context, the partial comparison
 * applies to all rows at every level.
 *
 * @param expected expected value
 */
private class ContainColumnsOfMatcher<T : Any>(private val expected: T) : Matcher<T> {

    override fun test(value: T): MatcherResult {
        val context = EqContext(
            strictNumberEq = false,
            resolver = LayeredEqResolver(mapOf(ContentValues::class to ContentValuesEq(partial = true)))
        )
        val result = context.compareValues(value, expected)
        return MatcherResult(
            result is EqResult.Success,
            { (result as EqResult.Failure).error().message ?: "$value should contain columns of $expected" },
            { "$value should not contain columns of $expected" }
        )
    }

}
