/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.resource.local

import at.bitfire.davdroid.db.DbAccount
import at.bitfire.davdroid.db.DbAccountDao
import kotlinx.coroutines.flow.Flow

class InMemoryDbAccountDao : DbAccountDao {
    private var nextId = 1L
    private val accounts = mutableMapOf<Long, DbAccount>()

    override fun getBlocking(id: Long): DbAccount? = accounts[id]

    override suspend fun get(id: Long): DbAccount? = getBlocking(id)

    override fun getFlow(id: Long): Flow<DbAccount?> {
        throw NotImplementedError()
    }

    override suspend fun getFromSystemAccountId(systemAccountId: String): DbAccount? {
        return getFromSystemAccountIdBlocking(systemAccountId)
    }

    override fun getFromSystemAccountIdBlocking(systemAccountId: String): DbAccount? {
        return accounts.values.firstOrNull { it.systemAccountId == systemAccountId }
    }

    override suspend fun getFromName(name: String): DbAccount? {
        throw NotImplementedError()
    }

    override fun getAllFlow(): Flow<List<DbAccount>> {
        throw NotImplementedError()
    }

    override fun getAllBlocking(): List<DbAccount> {
        throw NotImplementedError()
    }

    override fun insertBlocking(dbAccount: DbAccount): Long {
        val id = nextId
        accounts[id] = dbAccount.copy(id = id)
        nextId++

        return id
    }

    override suspend fun insert(dbAccount: DbAccount): Long {
        return insertBlocking(dbAccount)
    }

    override fun updateBlocking(dbAccount: DbAccount) {
        throw NotImplementedError()
    }

    override suspend fun delete(id: Long) {
        throw NotImplementedError()
    }

    override suspend fun rename(id: Long, newName: String) {
        throw NotImplementedError()
    }

    override fun deleteAllBlocking() {
        throw NotImplementedError()
    }
}
