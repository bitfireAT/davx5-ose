/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.backuptransfer.api

/**
 * Stores the (cleartext, serialized) key set that protects the stored credentials outside of the app, so that
 * it can be transferred to a new device together with a device backup / restore.
 *
 * Implementations must store the data in a place that is end-to-end encrypted and survives a device transfer.
 * Optional: when no implementation is provided (for instance in the OSE flavor), credentials are bound to the device.
 */
interface KeysetBackup {

    /**
     * Stores the key set, replacing a previously stored one.
     *
     * @param keyset    serialized key set (binary format)
     * @throws Exception if the key set couldn't be stored
     */
    suspend fun store(keyset: ByteArray)

    /**
     * @return the previously stored key set, or `null` if there is none
     * @throws Exception if the storage couldn't be read
     */
    suspend fun retrieve(): ByteArray?

}
