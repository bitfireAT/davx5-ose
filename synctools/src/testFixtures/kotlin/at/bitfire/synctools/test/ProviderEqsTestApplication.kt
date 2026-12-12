/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.test

import android.app.Application

/**
 * Test application for Robolectric (set in `robolectric.properties`) that registers the provider [io.kotest.assertions.eq.Eq]s.
 *
 * Registration has to happen here because Robolectric loads Kotest in its sandbox class loader.
 */
class ProviderEqsTestApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        registerProviderEqs()
    }

}
