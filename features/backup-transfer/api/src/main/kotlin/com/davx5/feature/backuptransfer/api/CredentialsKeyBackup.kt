/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.backuptransfer.api

/**
 * Stores the key that protects the stored credentials (an opaque, versioned binary blob of a few dozen bytes)
 * outside of the app, so that it can be transferred to a new device together with a device backup / restore.
 *
 * The data is secret key material, so implementations must store it in a place that is end-to-end encrypted and
 * survives a device transfer, and must treat it as an opaque blob.
 * Optional: when no implementation is provided (for instance in the OSE flavor), the key is never exported and
 * credentials are bound to the device.
 */
interface CredentialsKeyBackup {

    /**
     * Stores the key, replacing a previously stored one.
     *
     * @param key   opaque binary blob
     * @throws Exception if the key couldn't be stored
     */
    suspend fun store(key: ByteArray)

    /**
     * @return the previously stored blob, or `null` if there is none
     * @throws Exception if the storage couldn't be read
     */
    suspend fun retrieve(): ByteArray?

}
