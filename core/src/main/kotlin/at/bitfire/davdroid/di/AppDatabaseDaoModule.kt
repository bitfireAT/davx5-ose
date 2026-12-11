/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.db.DbAccountDao
import at.bitfire.davdroid.db.ServiceDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
class AppDatabaseDaoModule {

    @Provides
    fun getDbAccountDao(appDatabase: AppDatabase): DbAccountDao = appDatabase.dbAccountDao()

    @Provides
    fun getServiceDao(appDatabase: AppDatabase): ServiceDao = appDatabase.serviceDao()

}