/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools

import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import at.bitfire.synctools.test.registerProviderEqs
import java.util.logging.LogManager

/**
 * Test runner that sets up global test configuration (verbose logging to logcat, Kotest Eqs).
 */
@Suppress("unused")
class CustomAndroidTestRunner: AndroidJUnitRunner() {

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)

        // reset existing loggers and initialize from assets/logging.properties
        context.assets.open("logging.properties").use {
            val javaLogManager = LogManager.getLogManager()
            javaLogManager.readConfiguration(it)
        }

        // compare provider rows with plain shouldBe
        registerProviderEqs()
    }

}