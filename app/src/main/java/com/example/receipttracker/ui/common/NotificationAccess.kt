package com.example.receipttracker.ui.common

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Whether budget alerts can reach the user, and what the app can still do about it if not. */
enum class NotificationAccess {
    ALLOWED,

    /** Not granted yet, and Android will still show the permission dialog. */
    CAN_ASK,

    /**
     * Only the user can change it, in system settings: the permission was refused for good
     * (Android stops showing the dialog after the second "Don't allow"), or notifications were
     * switched off for the app, which is also the only way to lose them below Android 13.
     */
    BLOCKED,
}

class NotificationAccessState(
    val access: NotificationAccess,
    /** Shows the system dialog. Call it only after explaining why, and only when [access] is CAN_ASK. */
    val ask: () -> Unit,
    val openSettings: () -> Unit,
)

/**
 * POST_NOTIFICATIONS, a runtime permission on Android 13+ (API 33). Re-read on every resume,
 * because the user can change it in system settings while the app is in the background.
 */
@Composable
fun rememberNotificationAccess(): NotificationAccessState {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(notificationsEnabled(context)) }
    // Saved, so the state survives rotation and process death. After a full restart it is false
    // again; the first request then returns at once without a dialog and sets it back.
    var refusedForGood by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        enabled = notificationsEnabled(context)
        if (enabled) refusedForGood = false
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = notificationsEnabled(context)
        // After a refusal, Android says "show a rationale" only while it will still show the dialog.
        // A refusal with no rationale flag means further requests return false without asking.
        if (!granted) refusedForGood = !shouldShowRationale(context)
    }

    val access = when {
        enabled -> NotificationAccess.ALLOWED
        // No runtime permission to ask for: notifications were turned off in settings.
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> NotificationAccess.BLOCKED
        // Granted, but the app's notifications were switched off in settings.
        hasPermission(context) -> NotificationAccess.BLOCKED
        refusedForGood -> NotificationAccess.BLOCKED
        else -> NotificationAccess.CAN_ASK
    }
    return NotificationAccessState(
        access = access,
        ask = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        openSettings = { context.startActivity(appNotificationSettings(context)) },
    )
}

private fun notificationsEnabled(context: Context) =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun hasPermission(context: Context) =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun shouldShowRationale(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val activity = context.findActivity() ?: return false
    return ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
}

private fun appNotificationSettings(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
