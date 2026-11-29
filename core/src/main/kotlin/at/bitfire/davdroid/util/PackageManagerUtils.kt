/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * Returns whether there's an app that can handle this Intent.
 *
 * For just starting the Intent, prefer [Context.startActivity] and catching [android.content.ActivityNotFoundException];
 * this pre-check is only for cases like deciding whether to show UI affordances:
 * https://developer.android.com/training/package-visibility/use-cases
 *
 * **Subject to package-visibility filtering:** apps that aren't visible automatically [need
 * a matching `<queries>` declaration in the manifest](https://developer.android.com/training/package-visibility)
 * to be resolved.
 *
 * @param context provides the [PackageManager] used to resolve the Intent
 * @return whether there's an app that can handle this Intent
 */
fun Intent.hasHandler(context: Context) = resolveActivity(context.packageManager) != null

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
