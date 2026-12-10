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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.receipttracker.data.repository.PermissionHistory
import com.example.receipttracker.di.ServiceLocator
import kotlinx.coroutines.launch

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
fun rememberNotificationAccess(
    // Remembered: a new instance on each recomposition would restart collecting its flow.
    history: PermissionHistory = LocalContext.current.let { remember(it) { ServiceLocator.permissionHistory(it) } },
): NotificationAccessState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(notificationsEnabled(context)) }
    var rationale by remember { mutableStateOf(shouldShowRationale(context)) }
    // Stored, not kept in the screen: after a restart a permanent refusal must still read as one.
    val askedBefore by history.askedForNotifications.collectAsStateWithLifecycle(initialValue = false)

    LifecycleResumeEffect(Unit) {
        enabled = notificationsEnabled(context)
        rationale = shouldShowRationale(context)
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = notificationsEnabled(context)
        rationale = shouldShowRationale(context)
    }

    val access = when {
        enabled -> NotificationAccess.ALLOWED
        // No runtime permission to ask for: notifications were turned off in settings.
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> NotificationAccess.BLOCKED
        // Granted, but the app's notifications were switched off in settings.
        hasPermission(context) -> NotificationAccess.BLOCKED
        // Asked before and Android no longer wants a rationale: it was refused for good, and further
        // requests would return "denied" without showing anything. After one refusal the rationale
        // flag is true, so that case still counts as CAN_ASK.
        askedBefore && !rationale -> NotificationAccess.BLOCKED
        else -> NotificationAccess.CAN_ASK
    }
    return NotificationAccessState(
        access = access,
        ask = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                scope.launch { history.markAskedForNotifications() }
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
