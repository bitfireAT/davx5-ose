/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.jetbrains.annotations.TestOnly

// will be used by AccountRepository
@Dao
interface DbAccountDao {
    @Query("SELECT * FROM account WHERE id = :id")
    fun getBlocking(id: String): DbAccount?

    @Query("SELECT * FROM account WHERE id = :id")
    suspend fun get(id: String): DbAccount?

    @Query("SELECT * FROM account WHERE id = :id")
    fun getFlow(id: String): Flow<DbAccount?>

    @Query("SELECT * FROM account WHERE name = :name")
    suspend fun getFromName(name: String): DbAccount?

    @Query("SELECT * FROM account")
    fun getAllFlow(): Flow<List<DbAccount>>

    @Query("SELECT * FROM account")
    fun getAllBlocking(): List<DbAccount>

    @Insert
    fun insertBlocking(dbAccount: DbAccount)

    @Insert
    suspend fun insert(dbAccount: DbAccount)

    @Update
    fun updateBlocking(dbAccount: DbAccount)

    @Query("DELETE FROM account WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE account SET name = :newName WHERE id = :id")
    suspend fun rename(id: String, newName: String)

    @TestOnly
    @Query("DELETE FROM account")
    fun deleteAllBlocking()
}
