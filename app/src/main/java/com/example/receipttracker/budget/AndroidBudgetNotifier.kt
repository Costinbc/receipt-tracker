package com.example.receipttracker.budget

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.receipttracker.MainActivity
import com.example.receipttracker.R
import com.example.receipttracker.domain.model.BudgetLevel
import com.example.receipttracker.domain.model.BudgetStatus
import kotlin.math.roundToInt

class AndroidBudgetNotifier(private val context: Context) : BudgetNotifier {

    override fun notify(status: BudgetStatus): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        // Creating a channel that exists is a no-op, so there is no "first run" step to forget.
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.notification_channel_budget_name))
                .setDescription(context.getString(R.string.notification_channel_budget_description))
                .build()
        )

        val title = when (status.level) {
            BudgetLevel.OVER -> context.getString(R.string.notification_budget_exceeded)
            else -> context.getString(R.string.notification_budget_used, (status.fraction * 100).roundToInt())
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_budget)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.notification_budget_text, status.spent.formatted(), status.limit.formatted()))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        return try {
            // One id: the "over" alert replaces the 80% one instead of stacking under it.
            manager.notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            // Permission revoked between the check and here.
            false
        }
    }

    private companion object {
        const val CHANNEL_ID = "budget"
        const val NOTIFICATION_ID = 1
    }
}
