/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.util

import android.content.pm.PackageManager

/**
 * Returns whether the content provider is available.
 *
 * **Subject to package-visibility filtering:** apps that aren't visible automatically [need
 * a matching `<queries>` declaration in the manifest](https://developer.android.com/training/package-visibility)
 * to be resolved.
 *
 * @param authority authority of the content provider
 * @return whether the content provider is available (also false when the provider app is disabled or not visible)
 */
fun PackageManager.hasProvider(authority: String) = resolveContentProvider(authority, 0) != null
