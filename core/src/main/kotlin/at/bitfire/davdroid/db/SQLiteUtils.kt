/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

/**
 * Like [androidx.sqlite.execSQL], but with bind arguments — the equivalent of the previous
 * `execSQL(sql, bindArgs)` overload.
 *
 * Room 3 has no such function either, so this stays valid after #3155.
 *
 * @throws IllegalArgumentException for a bind argument of an unsupported type
 */
fun SQLiteConnection.execSQL(sql: String, vararg bindArgs: Any?) {
    prepare(sql).use { stmt ->
        for ([index, arg] in bindArgs.withIndex())
            stmt.bindValue(index + 1, arg)      // bind indexes are 1-based
        stmt.step()
    }
}

private fun SQLiteStatement.bindValue(index: Int, value: Any?) {
    when (value) {
        null -> bindNull(index)
        is Boolean -> bindBoolean(index, value)
        is Byte -> bindLong(index, value.toLong())
        is Short -> bindLong(index, value.toLong())
        is Int -> bindInt(index, value)
        is Long -> bindLong(index, value)
        is Float -> bindFloat(index, value)
        is Double -> bindDouble(index, value)
        is String -> bindText(index, value)
        is ByteArray -> bindBlob(index, value)
        else -> throw IllegalArgumentException("Unsupported bind argument type: ${value::class}")
    }
}

/** [SQLiteStatement.getText], but `null` for SQL `NULL` instead of throwing. */
fun SQLiteStatement.getTextOrNull(index: Int): String? =
    if (isNull(index)) null else getText(index)
