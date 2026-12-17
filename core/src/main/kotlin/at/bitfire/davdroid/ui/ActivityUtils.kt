/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.TaskStackBuilder
import at.bitfire.davdroid.R
import java.util.logging.Level
import java.util.logging.Logger

object ActivityUtils {

    /**
     * Shows a toast that no app can perform the requested action.
     */
    fun showActivityNotFoundToast(context: Context) {
        Toast.makeText(context, R.string.activity_not_found, Toast.LENGTH_LONG).show()
    }

}

/**
 * Returns whether there's an app that can handle this Intent.
 *
 * For just starting the Intent, prefer [tryStartActivity];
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
 * Creates an immutable activity [PendingIntent] for this Intent.
 *
 * @param context          context to create the [PendingIntent] with
 * @param requestCode      distinguishes PendingIntents whose Intents differ only in extras (which
 * [PendingIntent.FLAG_UPDATE_CURRENT] would overwrite); for notifications use the one passed by
 * [NotificationRegistry.notifyIfPossible], `0` if only one variant can exist
 * @param withParentStack  whether to add the parent activities declared in the manifest; `false` if the Intent
 * doesn't open an own activity with a declared parent
 * @return the pending intent
 */
fun Intent.toPendingIntent(context: Context, requestCode: Int, withParentStack: Boolean = true): PendingIntent {
    val builder = TaskStackBuilder.create(context)
    if (withParentStack)
        builder.addNextIntentWithParentStack(this)
    else
        builder.addNextIntent(this)
    // only null with FLAG_NO_CREATE
    return checkNotNull(builder.getPendingIntent(requestCode, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
}

/**
 * Starts an activity and handles the case that no app can handle the Intent.
 *
 * @param intent the Intent to start
 * @param onError called when no app can handle [intent]; shows a toast by default
 */
fun Context.tryStartActivity(intent: Intent, onError: () -> Unit = { ActivityUtils.showActivityNotFoundToast(this) }) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Logger.getGlobal().log(Level.WARNING, "No activity found for $intent", e)
        onError()
    }
}

/**
 * Launches the launcher and handles the case that no app can handle the resulting Intent.
 *
 * @param input the input for [ActivityResultLauncher.launch]
 * @param onError called when no app can handle the resulting Intent (for a toast, use [ActivityUtils.showActivityNotFoundToast])
 */
fun <I> ActivityResultLauncher<I>.tryLaunch(input: I, onError: () -> Unit) {
    try {
        launch(input)
    } catch (e: ActivityNotFoundException) {
        Logger.getGlobal().log(Level.WARNING, "No activity found to launch $contract", e)
        onError()
    }
}
