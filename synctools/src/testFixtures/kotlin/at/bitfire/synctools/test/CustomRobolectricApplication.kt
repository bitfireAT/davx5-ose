/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.app.Application

/**
 * Application for Robolectric tests (set in `robolectric.properties`) that sets up global test configuration.
 *
 * Runs inside the Robolectric sandbox, so settings like Kotest [io.kotest.assertions.eq.Eq] registrations take effect there.
 */
class CustomRobolectricApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        registerProviderEqs()
    }

}
