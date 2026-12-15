/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import at.bitfire.davdroid.accounts.check.AccountStatusProvider
import at.bitfire.davdroid.accounts.check.DefaultAccountStatusProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface AccountModule {

    @Binds
    fun accountStatusProvider(impl: DefaultAccountStatusProvider): AccountStatusProvider
}
