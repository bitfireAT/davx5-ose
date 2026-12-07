/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlin.time.TimeSource

@Module
@InstallIn(SingletonComponent::class)
class TimeSourceModule {

    /** Monotonic clock for measuring elapsed time; injected so that tests can use virtual time. */
    @Provides
    fun timeSource(): TimeSource = TimeSource.Monotonic

}
