/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.network

import androidx.annotation.VisibleForTesting
import org.conscrypt.Conscrypt
import java.security.Security
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLContext

/**
 * Integration with the Conscrypt library that provides recent TLS versions and ciphers,
 * regardless of the device Android version.
 */
@Singleton
class ConscryptIntegration @Inject constructor(
    private val logger: Logger,
) {

    /** whether Conscrypt is already initialized */
    private var initialized = false

    /**
     * Loads and initializes Conscrypt (if not already done). Safe to be called multiple times.
     */
    fun initialize() {
        synchronized(this) {
            if (initialized)
                return

            if (Conscrypt.isAvailable() && !conscryptInstalled()) {
                // install Conscrypt as most preferred provider
                Security.insertProviderAt(Conscrypt.newProvider(), 1)

                val version = Conscrypt.version()
                logger.info("Using Conscrypt/${version.major()}.${version.minor()}.${version.patch()} for TLS")
                logger.info("Conscrypt PQC-enabled = ${org.conscrypt.Platform.isPqcDefaultEnabled()}")

                val engine = SSLContext.getDefault().createSSLEngine()
                logger.info("Enabled protocols: ${engine.enabledProtocols.joinToString(", ")}")
                logger.info("Enabled ciphers: ${engine.enabledCipherSuites.joinToString(", ")}")
            }

            initialized = true
        }
    }

    @VisibleForTesting
    internal fun conscryptInstalled() =
        Security.getProviders().any { Conscrypt.isConscrypt(it) }

}
