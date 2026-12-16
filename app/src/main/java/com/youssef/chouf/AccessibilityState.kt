package com.youssef.chouf

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Whether the share-sheet service is switched on, read from the system's own list.
 *
 * It is read from settings rather than from the running service, because the service only reports
 * itself while our process holds it: after a restart the honest answer is what the system says.
 */
object AccessibilityState {

    fun isEnabled(context: Context): Boolean {
        val expected = ComponentName(context, ChoufAccessibilityService::class.java)
        val flat = expected.flattenToString()
        val short = expected.flattenToShortString()
        val enabled = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()
        return enabled.split(':').any { it.equals(flat, true) || it.equals(short, true) }
    }

    /** The screen where he turns it on, which is the system's own. */
    fun openSettings(context: Context) {
        runCatching {
            context.startActivity(
                android.content.Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
