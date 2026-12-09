/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import com.davx5.feature.backuptransfer.api.CredentialsKeyBackup
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface BackupTransferApiModule {
    @BindsOptionalOf
    fun keyBackup(): CredentialsKeyBackup
}
