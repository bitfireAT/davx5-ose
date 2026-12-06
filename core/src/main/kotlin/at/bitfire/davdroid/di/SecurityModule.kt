/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import android.content.Context
import at.bitfire.davdroid.security.CredentialCipher
import com.davx5.feature.backuptransfer.api.KeysetBackup
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.Optional
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class SecurityModule {

    @Provides
    @Singleton
    fun credentialCipherModule(
        @ApplicationContext context: Context,
        keysetBackup: Optional<KeysetBackup>
    ): CredentialCipher = CredentialCipher(context, keysetBackup.orElse(null))

}
