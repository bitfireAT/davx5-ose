/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import at.bitfire.davdroid.webdav.FolderRefreshTracker.Companion.REFRESH_COOLDOWN
import at.bitfire.davdroid.webdav.FolderRefreshTracker.State
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class FolderRefreshTrackerTest {

    private val timeSource = TestTimeSource()
    private val tracker = FolderRefreshTracker(timeSource)


    @Test
    fun `stateOrStartRefresh() without state returns null`() {
        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isNull()
    }

    @Test
    fun `stateOrStartRefresh() after starting refresh returns Running`() {
        tracker.stateOrStartRefresh(1)

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isEqualTo(State.Running)
    }

    @Test
    fun `stateOrStartRefresh() while refresh runs longer than cooldown returns Running`() {
        tracker.stateOrStartRefresh(1)
        timeSource += REFRESH_COOLDOWN + 1.milliseconds

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isEqualTo(State.Running)
    }

    @Test
    fun `stateOrStartRefresh() within cooldown returns Finished with error`() {
        tracker.stateOrStartRefresh(1)
        tracker.finishRefresh(1, "error")
        timeSource += REFRESH_COOLDOWN - 1.milliseconds

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isNotNull().isInstanceOf<State.Finished>().prop(State.Finished::error).isEqualTo("error")
    }

    @Test
    fun `stateOrStartRefresh() within cooldown after success returns Finished without error`() {
        tracker.stateOrStartRefresh(1)
        tracker.finishRefresh(1, null)

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isNotNull().isInstanceOf<State.Finished>().prop(State.Finished::error).isNull()
    }

    @Test
    fun `stateOrStartRefresh() after cooldown returns null`() {
        tracker.stateOrStartRefresh(1)
        tracker.finishRefresh(1, null)
        timeSource += REFRESH_COOLDOWN

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isNull()
    }

    @Test
    fun `stateOrStartRefresh() after cooldown marks folder as running`() {
        tracker.stateOrStartRefresh(1)
        tracker.finishRefresh(1, null)
        timeSource += REFRESH_COOLDOWN
        tracker.stateOrStartRefresh(1)

        val state = tracker.stateOrStartRefresh(1)

        assertThat(state).isEqualTo(State.Running)
    }

    @Test
    fun `stateOrStartRefresh() of other folder is independent`() {
        tracker.stateOrStartRefresh(1)

        val state = tracker.stateOrStartRefresh(2)

        assertThat(state).isNull()
    }

}
