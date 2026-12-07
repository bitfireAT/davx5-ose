/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.di

import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.time.TimeSource

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [TimeSourceModule::class]
)
@OptIn(ExperimentalCoroutinesApi::class)
object TestTimeSourceModule {

    /**
     * Virtual time of the shared [TestCoroutineScheduler], so it's in sync with the test dispatchers.
     * Only moves when that scheduler is advanced.
     */
    @Provides
    fun timeSource(testScheduler: TestCoroutineScheduler): TimeSource = testScheduler.timeSource

}
