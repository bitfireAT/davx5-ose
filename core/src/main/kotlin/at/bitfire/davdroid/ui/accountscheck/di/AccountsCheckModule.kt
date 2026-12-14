/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.accountscheck.di

import at.bitfire.davdroid.ui.accountscheck.AccountsCheckContract.UseCase
import at.bitfire.davdroid.ui.accountscheck.DeleteAndroidAccountUseCase
import at.bitfire.davdroid.ui.accountscheck.GetAccountStatusesUseCase
import at.bitfire.davdroid.ui.accountscheck.MigrateLegacyAccountUseCase
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

@Module
@InstallIn(ViewModelComponent::class)
interface AccountsCheckModule {

    @Binds
    fun getAccountStatusesUseCase(implementation: GetAccountStatusesUseCase): UseCase.GetAccountStatuses

    @Binds
    fun deleteAndroidAccountUseCase(implementation: DeleteAndroidAccountUseCase): UseCase.DeleteAndroidAccount

    @Binds
    fun migrateLegacyAccountUseCase(implementation: MigrateLegacyAccountUseCase): UseCase.MigrateLegacyAccount
}
