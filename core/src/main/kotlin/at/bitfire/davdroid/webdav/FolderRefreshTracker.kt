/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.webdav

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Refresh state per WebDAV folder, shared by all child document queries of the process.
 */
@Singleton
class FolderRefreshTracker @Inject constructor(
    private val timeSource: TimeSource
) {

    sealed interface State {
        object Running : State
        data class Finished(val at: TimeMark, val error: String?) : State
    }

    private val states = HashMap<Long, State>()

    /**
     * Returns the refresh state of a folder, or marks it as running if a new refresh is due.
     *
     * @param folderId  document ID of the folder
     * @return current state; `null` if the caller must start a refresh (folder is then marked as running)
     */
    @Synchronized
    fun stateOrStartRefresh(folderId: Long): State? =
        when (val state = states[folderId]) {
            is State.Running -> state

            // recently finished: return the result instead of starting a new refresh
            is State.Finished if state.at.elapsedNow() < REFRESH_COOLDOWN -> state

            // never refreshed or cooldown expired: mark as running, caller starts the refresh
            else -> {
                states[folderId] = State.Running
                null
            }
        }

    /**
     * Marks the refresh of a folder as finished.
     *
     * @param folderId  document ID of the folder
     * @param error     message of a failed refresh, shown by queries within the cooldown; `null` on success
     */
    @Synchronized
    fun finishRefresh(folderId: Long, error: String?) {
        evictExpiredStates()
        states[folderId] = State.Finished(timeSource.markNow(), error)
    }

    /** Drops expired states of other folders, which are equivalent to no state. */
    private fun evictExpiredStates() {
        states.values.removeIf { it is State.Finished && it.at.elapsedNow() >= REFRESH_COOLDOWN }
    }


    companion object {

        /**
         * Blocks the query wave caused by a refresh's own notifyChange. A query after the cooldown is assumed to be
         * a manual refresh, so it starts a new refresh.
         */
        val REFRESH_COOLDOWN = 3.seconds

    }

}
