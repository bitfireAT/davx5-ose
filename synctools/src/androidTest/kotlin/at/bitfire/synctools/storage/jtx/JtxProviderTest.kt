/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.synctools.storage.jtx

import androidx.annotation.CallSuper
import androidx.test.platform.app.InstrumentationRegistry
import at.bitfire.synctools.storage.LocalStorageClient
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.test.GrantPermissionOrSkipRule
import at.techbee.jtx.JtxContract
import org.junit.After
import org.junit.Before
import org.junit.Rule

/**
 * Base class for tests against the jtx Board provider. Provides [client] and skips each test when jtx Board is not installed.
 */
abstract class JtxProviderTest {

    // per test (not @ClassRule) so that a missing jtx Board skips each test instead of the whole class
    @get:Rule
    val permissionRule = GrantPermissionOrSkipRule(TaskProvider.ProviderName.JtxBoard.permissions.toSet())

    lateinit var client: LocalStorageClient

    @Before
    @CallSuper
    open fun prepare() {
        val provider = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
            .acquireContentProviderClient(JtxContract.AUTHORITY)!!
        client = LocalStorageClient(provider)
    }

    @After
    @CallSuper
    open fun shutdown() {
        client.close()
    }

}
